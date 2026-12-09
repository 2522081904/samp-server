package com.cqgc.samp.web.system;

import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.PageArgs;
import com.cqgc.samp.web.common.Rows;
import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.support.FrontPerms;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统管理业务服务（用户 / 角色）。
 *
 * <p>用户对象严格照 {@code web/auth/FrontAuthService#buildUserInfo} 的 15 键口径输出，
 * 保证「/system/users 列表里的某一行」和「/auth/me 返回的 user」字段、顺序、派生规则一致。
 *
 * <p>双写约定：{@code bff_user} 负责界面数据，{@code sys_user + sys_user_role} 负责真实认证
 * （登录只校验 {@code sys_user.password} 的 BCrypt）。新建用户/重置口令两边都写。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_YMD = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final ObjectMapper JSON = new ObjectMapper();

    /** mock db.js 的初始口令口径 */
    private static final String SEED_PASSWORD = "Agri@2026";
    private static final String ADMIN_SEED_PASSWORD = "admin123";

    private final SystemDao systemDao;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    // ================================================================ 用户

    public FrontPage<Map<String, Object>> listUsers(String keyword, String roleCode, String status,
                                                    Integer page, Integer size) {
        requireLogin();
        PageArgs args = PageArgs.of(page, size);
        long total = systemDao.countUsers(keyword, roleCode, status);
        List<Map<String, Object>> rows = total == 0
                ? new ArrayList<>()
                : systemDao.listUsers(keyword, roleCode, status, args.getOffset(), args.getSize());
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(toUserView(row));
        }
        return FrontPage.of(list, total, args.getPage(), args.getSize());
    }

    /** POST /system/users：同时写 bff_user 与 sys_user(+sys_user_role)，保证新账号能立刻登录 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createUser(String username, String name, String roleCode, String phone,
                                          String email, String status, List<String> plotIds) {
        requireAdmin();
        if (isBlank(username) || isBlank(name) || isBlank(roleCode)) {
            throw new BizException(BizException.CODE_PARAM, "账号、姓名与角色不能为空");
        }
        String account = username.trim();
        if (systemDao.findUserByUsername(account) != null
                || systemDao.findSysUserByUsername(account) != null) {
            throw new BizException(40901, "账号 " + account + " 已存在");
        }
        Map<String, Object> role = systemDao.findRoleByCode(roleCode.trim());
        if (role == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "角色 " + roleCode.trim() + " 不存在");
        }

        String roleCodeValue = Rows.getString(role, "code");
        String roleName = nullToEmpty(Rows.getString(role, "name"));
        Object permsRaw = Rows.toFront(role).get("perms");
        String permsJson = toJson(permsRaw instanceof List ? permsRaw : new ArrayList<>());
        String plotIdsJson = toJson(plotIds == null ? new ArrayList<>() : plotIds);
        String statusCode = isBlank(status) ? "ENABLED" : status.trim();
        String statusLabel = userStatusName(statusCode);

        long newId = systemDao.insertUser("", account, name.trim(), nullToEmpty(phone), nullToEmpty(email),
                roleCodeValue, roleName, permsJson, plotIdsJson,
                hashJson(SEED_PASSWORD), statusCode, statusLabel);
        // biz_id 与主键一致（db-bff.md 第 0 节：biz_id 存前端原 id，唯一）——用主键回填，不能用 max+1 预算
        systemDao.updateUserBizId(newId, String.valueOf(newId));
        systemDao.updateUserProfile(newId, name.trim(), nullToEmpty(phone), nullToEmpty(email),
                statusCode, statusLabel);

        // 真实认证侧
        Long tenantId = systemDao.defaultTenantId();
        long sysUserId = systemDao.insertSysUser(tenantId == null ? 1L : tenantId, account,
                passwordEncoder.encode(SEED_PASSWORD), name.trim(), nullToEmpty(phone),
                nullToEmpty(email), "DISABLED".equalsIgnoreCase(statusCode) ? 0 : 1);
        Long roleId = systemDao.findRoleIdByCode(roleCodeValue);
        if (roleId != null) {
            systemDao.upsertSysUserRole(sysUserId, roleId);
        } else {
            log.warn("新建用户 {}：sys_role 里没有 {}，仅写入 bff 侧角色", account, roleCodeValue);
        }
        return toUserView(systemDao.findUserById(newId));
    }

    /** PUT /system/users/{id}：按 mock 语义做部分更新（字段缺失即跳过，显式传空串才算覆盖） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateUser(String id, Map<String, Object> body) {
        requireAdmin();
        long pk = parseId(id, "用户");
        Map<String, Object> target = systemDao.findUserById(pk);
        if (target == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "用户 " + id + " 不存在");
        }
        Map<String, Object> payload = body == null ? Map.of() : body;

        String name = str(target.get("name"));
        String phone = nullToEmpty(str(target.get("phone")));
        String email = nullToEmpty(str(target.get("email")));
        String status = isBlank(str(target.get("status"))) ? "ENABLED" : str(target.get("status"));
        String roleCode = str(target.get("role_code"));
        String roleName = nullToEmpty(str(target.get("role_name")));
        String permsJson = null;

        if (payload.containsKey("roleCode")) {
            String requested = payload.get("roleCode") == null ? "" : String.valueOf(payload.get("roleCode"));
            Map<String, Object> role = systemDao.findRoleByCode(requested.trim());
            if (role == null) {
                throw new BizException(BizException.CODE_NOT_FOUND, "角色 " + requested.trim() + " 不存在");
            }
            roleCode = Rows.getString(role, "code");
            roleName = nullToEmpty(Rows.getString(role, "name"));
            Object permsRaw = Rows.toFront(role).get("perms");
            permsJson = toJson(permsRaw instanceof List ? permsRaw : new ArrayList<>());
        }
        if (payload.containsKey("name") && payload.get("name") != null) {
            name = String.valueOf(payload.get("name"));
        }
        if (payload.containsKey("phone") && payload.get("phone") != null) {
            phone = String.valueOf(payload.get("phone"));
        }
        if (payload.containsKey("email") && payload.get("email") != null) {
            email = String.valueOf(payload.get("email"));
        }
        if (payload.containsKey("status") && payload.get("status") != null) {
            status = String.valueOf(payload.get("status"));
        }

        systemDao.updateUserProfile(pk, name, phone, email, status, userStatusName(status));
        if (permsJson != null) {
            systemDao.updateUserRole(pk, roleCode, roleName, roleName, permsJson);
        }
        if (payload.containsKey("plotIds")) {
            Object raw = payload.get("plotIds");
            List<String> plots = new ArrayList<>();
            if (raw instanceof List<?> list) {
                for (Object item : list) {
                    if (item != null) {
                        plots.add(String.valueOf(item));
                    }
                }
            }
            systemDao.updateUserPlotIds(pk, toJson(plots));
        }
        // 启停要同步到认证表，否则停用账号仍能登录
        Map<String, Object> sysUser = systemDao.findSysUserByUsername(str(target.get("username")));
        if (sysUser != null) {
            systemDao.updateSysUserStatus(Rows.getLong(sysUser, "id"),
                    "DISABLED".equalsIgnoreCase(status) ? 0 : 1);
        }
        return toUserView(systemDao.findUserById(pk));
    }

    /** POST /system/users/{id}/reset-password：重置为 mock 的初始口令，并写回 BCrypt */
    @Transactional(rollbackFor = Exception.class)
    public String resetPassword(String id) {
        requireAdmin();
        long pk = parseId(id, "用户");
        Map<String, Object> target = systemDao.findUserById(pk);
        if (target == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "用户 " + id + " 不存在");
        }
        String username = nullToEmpty(str(target.get("username")));
        String initial = seedPassword(username);
        systemDao.updateUserPasswordHashJson(pk, hashJson(initial));
        Map<String, Object> sysUser = systemDao.findSysUserByUsername(username);
        if (sysUser == null) {
            // 历史种子用户可能在 sys_user 里没有对应账号，补一条，保证重置后一定能登录
            Long tenantId = systemDao.defaultTenantId();
            long created = systemDao.insertSysUser(tenantId == null ? 1L : tenantId, username,
                    passwordEncoder.encode(initial), nullToEmpty(str(target.get("name"))),
                    nullToEmpty(str(target.get("phone"))), nullToEmpty(str(target.get("email"))),
                    "DISABLED".equalsIgnoreCase(str(target.get("status"))) ? 0 : 1);
            Long roleId = systemDao.findRoleIdByCode(nullToEmpty(str(target.get("role_code"))));
            if (roleId != null) {
                systemDao.upsertSysUserRole(created, roleId);
            }
        } else {
            systemDao.updateSysUserPassword(Rows.getLong(sysUser, "id"), passwordEncoder.encode(initial));
        }
        return "密码已重置为 " + initial;
    }

    // ================================================================ 角色

    public FrontPage<Map<String, Object>> listRoles(String keyword, Integer page, Integer size) {
        requireLogin();
        PageArgs args = PageArgs.of(page, size);
        long total = systemDao.countRoles(keyword);
        List<Map<String, Object>> rows = total == 0
                ? new ArrayList<>()
                : systemDao.listRoles(keyword, args.getOffset(), args.getSize());
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(toRoleView(row));
        }
        return FrontPage.of(list, total, args.getPage(), args.getSize());
    }

    /** POST /system/roles：带 id 是改，不带是新建（mock 同一个入口） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveRole(Object idValue, String code, String name, String description,
                                        String dataScope, List<String> perms) {
        requireAdmin();
        boolean hasId = idValue != null && !String.valueOf(idValue).trim().isEmpty();
        if (hasId) {
            long pk = parseId(String.valueOf(idValue), "角色");
            Map<String, Object> role = systemDao.findRoleById(pk);
            if (role == null) {
                throw new BizException(BizException.CODE_NOT_FOUND, "角色 " + idValue + " 不存在");
            }
            String newName = name == null ? nullToEmpty(str(role.get("name"))) : name.trim();
            String newDescription = description == null
                    ? nullToEmpty(str(role.get("description"))) : description;
            String newScope = isBlank(dataScope)
                    ? nullToEmpty(str(role.get("data_scope"))) : dataScope.trim();
            if (newScope.isEmpty()) {
                newScope = "SELF";
            }
            String permsJson = null;
            if (perms != null) {
                permsJson = toJson(perms);
            } else {
                Object existing = Rows.toFront(role).get("perms");
                permsJson = toJson(existing instanceof List ? existing : new ArrayList<>());
            }
            systemDao.updateRole(pk, newName, newDescription, newScope, permsJson);
            if (perms != null) {
                // 与 mock 一致：角色权限变更同步到该角色下所有用户的 perms / roleName
                systemDao.syncUsersOfRole(nullToEmpty(str(role.get("code"))), newName, permsJson);
            }
            return toRoleView(systemDao.findRoleById(pk));
        }

        String codeValue = code == null ? "" : code.trim().toUpperCase();
        String nameValue = name == null ? "" : name.trim();
        if (codeValue.isEmpty() || nameValue.isEmpty()) {
            throw new BizException(BizException.CODE_PARAM, "角色编码与角色名称不能为空");
        }
        if (systemDao.findRoleByCode(codeValue) != null) {
            throw new BizException(40901, "角色编码 " + codeValue + " 已存在");
        }
        String descriptionValue = description == null ? "" : description;
        String scopeValue = isBlank(dataScope) ? "SELF" : dataScope.trim();
        String permsJson = toJson(perms == null ? new ArrayList<>() : perms);
        long newId = systemDao.insertRole("", codeValue, nameValue, descriptionValue, permsJson, scopeValue);
        systemDao.updateRoleBizId(newId, String.valueOf(newId));
        return toRoleView(systemDao.findRoleById(newId));
    }

    // ================================================================ 视图转换

    /** 与 {@code FrontAuthService#buildUserInfo} 完全一致的 15 键用户对象 */
    private Map<String, Object> toUserView(Map<String, Object> row) {
        Map<String, Object> front = Rows.toFront(row);
        String username = nullToEmpty(str(front.get("username")));
        String roleCode = nullToEmpty(str(front.get("roleCode")));

        List<String> perms = new ArrayList<>();
        Object permsRaw = front.get("perms");
        if (permsRaw instanceof List<?> list && !list.isEmpty()) {
            for (Object item : list) {
                if (item != null) {
                    perms.add(String.valueOf(item));
                }
            }
        } else {
            perms = new ArrayList<>(FrontPerms.permsOf(roleCode));
        }

        List<String> plotIds = new ArrayList<>();
        Object plotsRaw = front.get("plotIds");
        if (plotsRaw instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    plotIds.add(String.valueOf(item));
                }
            }
        }

        String status = nullToEmpty(str(front.get("status"))).toUpperCase();
        if (!"ENABLED".equals(status) && !"DISABLED".equals(status)) {
            status = "1".equals(status) || status.isEmpty() ? "ENABLED" : "DISABLED";
        }
        String roleName = nullToEmpty(str(front.get("roleName")));
        if (roleName.isEmpty()) {
            roleName = nullToEmpty(Dicts.roleCodeName(roleCode));
        }

        Map<String, Object> out = new LinkedHashMap<>(20);
        out.put("id", front.get("id"));
        out.put("username", username);
        out.put("name", nullToEmpty(str(front.get("name"))));
        out.put("phone", nullToEmpty(str(front.get("phone"))));
        out.put("email", nullToEmpty(str(front.get("email"))));
        out.put("avatar", "");
        out.put("role", roleCode);
        out.put("roleCode", roleCode);
        out.put("roleName", roleName);
        out.put("perms", perms);
        out.put("permissions", new ArrayList<>(perms));
        out.put("plotIds", plotIds);
        out.put("status", status);
        out.put("lastLoginAt", dateTimeText(front.get("lastLoginAt")));
        out.put("createdAt", dateTimeText(front.get("createdAt")));
        return out;
    }

    private Map<String, Object> toRoleView(Map<String, Object> row) {
        Map<String, Object> front = Rows.toFront(row);
        List<String> perms = new ArrayList<>();
        Object raw = front.get("perms");
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item != null) {
                    perms.add(String.valueOf(item));
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>(12);
        out.put("id", front.get("id"));
        out.put("code", nullToEmpty(str(front.get("code"))));
        out.put("name", nullToEmpty(str(front.get("name"))));
        out.put("description", nullToEmpty(str(front.get("description"))));
        out.put("perms", perms);
        out.put("dataScope", nullToEmpty(str(front.get("dataScope"))));
        out.put("userCount", front.get("userCount"));
        out.put("createdAt", dateTimeText(front.get("createdAt")));
        return out;
    }

    // ================================================================ 工具

    private String seedPassword(String username) {
        return "admin".equals(username) ? ADMIN_SEED_PASSWORD : SEED_PASSWORD;
    }

    /** bff_user.password_hash_json 存 BCrypt 摘要（前端不校验该列，仅作展示/审计口径） */
    private String hashJson(String rawPassword) {
        Map<String, Object> payload = new LinkedHashMap<>(4);
        payload.put("algo", "BCrypt");
        payload.put("hash", passwordEncoder.encode(rawPassword));
        return toJson(payload);
    }

    private static String userStatusName(String status) {
        return "ENABLED".equalsIgnoreCase(status) ? "正常" : "停用";
    }

    private void requireLogin() {
        if (UserContext.userId() == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或令牌已过期");
        }
    }

    private void requireAdmin() {
        requireLogin();
        String roleCode = UserContext.roleCode();
        boolean admin = FrontPerms.ROLE_ADMIN.equalsIgnoreCase(roleCode)
                || FrontPerms.permsOf(roleCode).contains(FrontPerms.WILDCARD);
        if (!admin) {
            throw new BizException(BizException.CODE_FORBIDDEN, "该操作仅限管理员");
        }
    }

    private static long parseId(String raw, String what) {
        if (isBlank(raw)) {
            throw new BizException(BizException.CODE_NOT_FOUND, what + " " + raw + " 不存在");
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw new BizException(BizException.CODE_NOT_FOUND, what + " " + raw + " 不存在");
        }
    }

    static String dateTimeText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATE_TIME);
        }
        if (value instanceof LocalDate date) {
            return date.format(DATE_YMD);
        }
        String text = value.toString();
        return text.indexOf('T') >= 0 ? text.replace('T', ' ') : text;
    }

    private static String toJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new BizException(BizException.CODE_SERVER, "JSON 序列化失败");
        }
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
