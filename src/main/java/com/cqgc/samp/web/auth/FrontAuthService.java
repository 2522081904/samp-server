package com.cqgc.samp.web.auth;

import com.cqgc.samp.common.JwtUtil;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.support.FrontMenus;
import com.cqgc.samp.web.support.FrontPerms;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BFF 认证服务：登录、当前用户、自助改密。
 *
 * <p>与 legacy {@code com.cqgc.samp.service.AuthService} 的区别：
 * <ul>
 *   <li>返回前端契约形状（{@code tokenType/expiresIn/userInfo} 十五个字段），不是 legacy 的三字段版本；</li>
 *   <li>失败一律抛 {@link BizException}（由 web 包的 advice 转成 HTTP 200 + code），
 *       不走 legacy {@code BusinessException}（它会被转成真实 4xx，前端只看 body.code）；</li>
 *   <li>权限码来自 {@link FrontPerms} 的角色硬映射，不读 {@code sys_permission}
 *       （那是 {@code menu:iot} 的另一套口径，与前端 29 个码不交集）。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FrontAuthService {

    /** 前端不传租户码，内部固定落到演示租户 */
    public static final String DEFAULT_TENANT = "T0001";

    private static final String STATUS_ENABLED = "ENABLED";
    private static final String STATUS_DISABLED = "DISABLED";

    private static final int CODE_PARAM = BizException.CODE_PARAM;
    private static final int CODE_LOGIN_FAILED = BizException.CODE_LOGIN_FAILED;
    private static final int CODE_ACCOUNT_LOCKED = 42301;

    private static final String MSG_LOGIN_FAILED = "账号或密码错误";
    private static final String MSG_ACCOUNT_LOCKED = "账号已被锁定，请联系管理员";
    private static final String MSG_OLD_PASSWORD_WRONG = "原密码不正确";

    private final AuthDao authDao;
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    // ------------------------------------------------------------------ 登录

    /**
     * 账号密码登录。返回 {@code {token, tokenType, expiresIn, userInfo}}。
     */
    public Map<String, Object> login(String username, String password, String tenantCode, String clientIp) {
        String account = trim(username);
        String secret = password == null ? "" : password;
        if (account.isEmpty() || secret.isEmpty()) {
            throw new BizException(CODE_PARAM, "账号和密码不能为空");
        }
        String tenant = trim(tenantCode).isEmpty() ? DEFAULT_TENANT : trim(tenantCode);

        Map<String, Object> user = authDao.findUser(account, tenant);
        if (user == null) {
            log.warn("BFF 登录失败，账号不存在 username={} tenant={} ip={}", account, tenant, clientIp);
            throw new BizException(CODE_LOGIN_FAILED, MSG_LOGIN_FAILED);
        }
        Long userId = asLong(user.get("id"));
        String stored = asString(user.get("password"));

        // 顺序与 mock 一致：停用 → 锁定 → 密码错。停用继承两处口径：
        // sys_user.status=0（legacy 口径）或 bff_user.status='DISABLED'（前端种子口径）。
        if (isDisabled(user, account)) {
            log.warn("BFF 登录失败，账号已停用 username={}", account);
            throw new BizException(CODE_ACCOUNT_LOCKED, MSG_ACCOUNT_LOCKED);
        }
        if (isLocked(user)) {
            log.warn("BFF 登录失败，账号锁定中 username={} until={}", account, user.get("lock_until"));
            throw new BizException(CODE_ACCOUNT_LOCKED, MSG_ACCOUNT_LOCKED);
        }
        if (userId == null || stored == null || !passwordEncoder.matches(secret, stored)) {
            if (userId != null) {
                try {
                    authDao.increaseFailCount(userId);
                } catch (Exception e) {
                    log.debug("失败计数写入忽略: {}", e.getMessage());
                }
            }
            log.warn("BFF 登录失败，密码不正确 username={} ip={}", account, clientIp);
            throw new BizException(CODE_LOGIN_FAILED, MSG_LOGIN_FAILED);
        }

        authDao.markLoginSuccess(userId);
        Map<String, Object> fresh = authDao.findById(userId);
        Map<String, Object> row = fresh == null ? user : fresh;

        String roleCode = roleCodeOf(userId);
        String token = jwtUtil.issue(userId, account, roleCode);
        log.info("BFF 登录成功 userId={} username={} role={} ip={}", userId, account, roleCode, clientIp);

        Map<String, Object> data = new LinkedHashMap<>(8);
        data.put("token", token);
        data.put("tokenType", "Bearer");
        data.put("expiresIn", jwtUtil.getExpireSeconds());
        data.put("userInfo", buildUserInfo(row, roleCode, account));
        return data;
    }

    // -------------------------------------------------------------- 当前用户

    /**
     * {@code GET /auth/me}：{@code {user, menus, roles, permissions}}。
     */
    public Map<String, Object> profile(Long userId) {
        Map<String, Object> row = userId == null ? null : authDao.findById(userId);
        if (row == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "用户不存在或已注销，请重新登录");
        }
        String username = asString(row.get("username"));
        String roleCode = roleCodeOf(userId);
        List<String> perms = FrontPerms.permsOf(roleCode);

        Map<String, Object> data = new LinkedHashMap<>(4);
        data.put("user", buildUserInfo(row, roleCode, username));
        data.put("menus", FrontMenus.filter(perms));
        data.put("roles", List.of(roleCode));
        data.put("permissions", new ArrayList<>(perms));
        return data;
    }

    // -------------------------------------------------------------- 修改密码

    /**
     * {@code PUT /auth/password}：自助改密。成功返回 null。
     */
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        String oldSecret = oldPassword == null ? "" : oldPassword;
        String newSecret = newPassword == null ? "" : newPassword;
        if (oldSecret.trim().isEmpty() || newSecret.trim().isEmpty()) {
            throw new BizException(CODE_PARAM, "原密码和新密码不能为空");
        }
        // 强度规则与前端 mock 一致：8–32 位，至少含字母与数字
        if (newSecret.length() < 8 || newSecret.length() > 32) {
            throw new BizException(CODE_PARAM, "密码长度需为 8–32 位");
        }
        if (!newSecret.matches(".*[A-Za-z].*")) {
            throw new BizException(CODE_PARAM, "密码必须包含字母");
        }
        if (!newSecret.matches(".*[0-9].*")) {
            throw new BizException(CODE_PARAM, "密码必须包含数字");
        }

        Map<String, Object> row = userId == null ? null : authDao.findById(userId);
        if (row == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "用户不存在或已注销，请重新登录");
        }
        String stored = asString(row.get("password"));
        if (stored == null || !passwordEncoder.matches(oldSecret, stored)) {
            throw new BizException(CODE_LOGIN_FAILED, MSG_OLD_PASSWORD_WRONG);
        }
        if (oldSecret.equals(newSecret)) {
            throw new BizException(CODE_PARAM, "新密码不能与原密码相同");
        }
        authDao.updatePassword(userId, passwordEncoder.encode(newSecret));
        log.info("BFF 用户自助改密成功 userId={}", userId);
    }

    // ------------------------------------------------------------------ 内部

    /**
     * 组装前端 userInfo（十五个字段，键序与 mock 的 userPublic 一致）。
     * {@code id}=userId、{@code name}=realName、{@code role}=roleCode、
     * {@code perms} 与 {@code permissions} 同值。
     */
    private Map<String, Object> buildUserInfo(Map<String, Object> row, String roleCode, String username) {
        Map<String, Object> front = authDao.findFrontProfile(username);
        List<String> perms = FrontPerms.permsOf(roleCode);

        Map<String, Object> info = new LinkedHashMap<>(20);
        info.put("id", asLong(row.get("id")));
        info.put("username", username);
        info.put("name", firstNonNull(asString(row.get("real_name")), front == null ? null : asString(front.get("name"))));
        info.put("phone", nullToEmpty(firstNonNull(asString(row.get("phone")), front == null ? null : asString(front.get("phone")))));
        info.put("email", nullToEmpty(firstNonNull(asString(row.get("email")), front == null ? null : asString(front.get("email")))));
        info.put("avatar", "");
        info.put("role", roleCode);
        info.put("roleCode", roleCode);
        info.put("roleName", roleNameOf(roleCode, front));
        info.put("perms", new ArrayList<>(perms));
        info.put("permissions", new ArrayList<>(perms));
        info.put("plotIds", plotIdsOf(front));
        info.put("status", statusOf(row, front));
        info.put("lastLoginAt", dateTimeText(row.get("last_login_at")));
        info.put("createdAt", dateTimeText(row.get("create_time")));
        return info;
    }

    /** 角色码：优先取 sys_user_role 关联，取不到按 FARMER（与 legacy 一致）。 */
    private String roleCodeOf(Long userId) {
        if (userId == null) {
            return FrontPerms.ROLE_FARMER;
        }
        List<Map<String, Object>> rows = authDao.findRolesOfUser(userId);
        if (rows == null || rows.isEmpty()) {
            return FrontPerms.ROLE_FARMER;
        }
        Object code = rows.get(0).get("role_code");
        return code == null ? FrontPerms.ROLE_FARMER : code.toString();
    }

    private String roleNameOf(String roleCode, Map<String, Object> front) {
        if (front != null) {
            String name = asString(front.get("role_name"));
            if (name != null && !name.isEmpty()) {
                return name;
            }
        }
        return Dicts.roleCodeName(roleCode);
    }

    @SuppressWarnings("unchecked")
    private List<String> plotIdsOf(Map<String, Object> front) {
        if (front == null) {
            return new ArrayList<>();
        }
        Object raw = front.get("plot_ids_json");
        if (raw == null) {
            return new ArrayList<>();
        }
        if (raw instanceof List<?> list) {
            List<String> out = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item != null) {
                    out.add(item.toString());
                }
            }
            return out;
        }
        String text = raw.toString().trim();
        if (text.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            List<String> parsed = objectMapper.readValue(text, new TypeReference<List<String>>() {
            });
            return parsed == null ? new ArrayList<>() : parsed;
        } catch (Exception e) {
            log.warn("bff_user.plot_ids_json 解析失败，按空数组返回: {}", text);
            return new ArrayList<>();
        }
    }

    /** 停用判定：legacy 的 sys_user.status=0 与前端种子的 bff_user.status='DISABLED' 任一命中即停用。 */
    private boolean isDisabled(Map<String, Object> user, String username) {
        Long status = asLong(user.get("status"));
        if (status != null && status == 0L) {
            return true;
        }
        Map<String, Object> front = authDao.findFrontProfile(username);
        return front != null && STATUS_DISABLED.equalsIgnoreCase(asString(front.get("status")));
    }

    private boolean isLocked(Map<String, Object> user) {
        Object raw = user.get("lock_until");
        if (!(raw instanceof LocalDateTime until)) {
            return false;
        }
        return until.isAfter(LocalDateTime.now());
    }

    private String statusOf(Map<String, Object> user, Map<String, Object> front) {
        if (front != null) {
            String frontStatus = asString(front.get("status"));
            if (STATUS_ENABLED.equalsIgnoreCase(frontStatus) || STATUS_DISABLED.equalsIgnoreCase(frontStatus)) {
                return frontStatus.toUpperCase();
            }
        }
        Long status = asLong(user.get("status"));
        return status != null && status == 0L ? STATUS_DISABLED : STATUS_ENABLED;
    }

    /**
     * 时间列 → {@code yyyy-MM-dd HH:mm:ss}（与 mock 的 {@code formatDateTime} 一致）。
     * JdbcTemplate 把 DATETIME 读成 {@link LocalDateTime}，直接 toString 会带 'T'，前端表格会显示错。
     */
    private static String dateTimeText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        if (value instanceof java.time.LocalDate date) {
            return date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        }
        String text = value.toString();
        return text.isEmpty() ? "" : text.replace('T', ' ');
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String asString(Object value) {
        return value == null ? null : value.toString();
    }

    private static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        // MySQL Connector/J 把 tinyint(1) 映射成 java.lang.Boolean，必须先于 Number 处理，
        // 否则 Boolean 会掉到 Long.parseLong("true") 抛 NumberFormatException 而静默返回 null。
        if (value instanceof Boolean flag) {
            return flag ? 1L : 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String firstNonNull(String first, String second) {
        return first != null ? first : second;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
