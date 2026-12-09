package com.cqgc.samp.web.open;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import com.cqgc.samp.web.common.PageArgs;
import com.cqgc.samp.web.support.FrontPerms;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 开放平台应用管理与令牌换取。对应 agri-web/src/mock/handlers/open.js。
 */
@Slf4j
@RestController("bffOpenController")
@RequestMapping("/api/bff/v1/open")
@RequiredArgsConstructor
public class OpenController {

    private static final int TOKEN_EXPIRES_IN = 7200;
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String DEFAULT_SCOPE = "trace:read";

    private final OpenDao openDao;

    @GetMapping("/apps")
    public FrontResult<FrontPage<Map<String, Object>>> apps(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        requireAdmin();
        PageArgs args = PageArgs.of(page, size);
        long total = openDao.countApps(keyword, status);
        List<Map<String, Object>> rows = openDao.findApps(keyword, status, args.getOffset(), args.getLimit());
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            list.add(toFrontApp(row, true));
        }
        return FrontResult.ok(FrontPage.of(list, total, args.getPage(), args.getSize()));
    }

    @PostMapping("/apps")
    public FrontResult<Map<String, Object>> createApp(@RequestBody(required = false) AppBody body) {
        requireAdmin();
        String appName = body == null || body.appName() == null ? "" : body.appName().trim();
        if (appName.isEmpty()) {
            throw new BizException(BizException.CODE_PARAM, "应用名称不能为空");
        }
        long id = openDao.nextAppId();
        String appId = "APP-2026-" + String.format("%04d", id);
        String appSecret = "sec_agri_" + String.format("%02x", id) + "c" + String.format("%04d", id * 7);
        List<String> scopes = new ArrayList<>();
        if (body != null && body.scopes() != null && !body.scopes().isEmpty()) {
            for (String s : body.scopes()) {
                if (s != null && !s.trim().isEmpty()) {
                    scopes.add(s.trim());
                }
            }
        }
        if (scopes.isEmpty()) {
            scopes.add(DEFAULT_SCOPE);
        }
        String scopesJson;
        try {
            scopesJson = MAPPER.writeValueAsString(scopes);
        } catch (Exception e) {
            throw new BizException(BizException.CODE_SERVER, "应用创建失败");
        }
        openDao.insertApp(id, appId, appName, appSecret, scopesJson, "ENABLED", "已启用");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("appId", appId);
        data.put("appName", appName);
        data.put("appSecret", appSecret);
        data.put("status", "ENABLED");
        data.put("statusName", "已启用");
        data.put("scopes", scopes);
        data.put("createdAt", LocalDateTime.now().format(TS));
        data.put("lastAccessAt", "");
        return FrontResult.ok("应用已创建，请妥善保存 appSecret", data);
    }

    /**
     * 用 appId + appSecret 换访问令牌。
     * 注意：当前 AuthInterceptor 覆盖 /api/**，本端点实际也会被要求携带 Bearer，
     * 与 mock「第三方直连、不需要登录态」不一致；拦截器不在可改范围，已记入交付报告遗留问题。
     */
    @PostMapping("/token")
    public FrontResult<Map<String, Object>> token(@RequestBody(required = false) TokenBody body) {
        String appId = body == null || body.appId() == null ? "" : body.appId().trim();
        String appSecret = body == null || body.appSecret() == null ? "" : body.appSecret().trim();
        if (appId.isEmpty() || appSecret.isEmpty()) {
            throw new BizException(BizException.CODE_PARAM, "appId 与 appSecret 不能为空");
        }
        Map<String, Object> row = openDao.findAppByAppId(appId);
        String stored = row == null ? "" : str(row.get("app_secret"));
        if (row == null || !stored.equals(appSecret)) {
            throw new BizException(BizException.CODE_LOGIN_FAILED, "应用凭证不正确");
        }
        if ("DISABLED".equals(str(row.get("status")))) {
            throw new BizException(42301, "该应用已被停用，请联系平台管理员");
        }
        LocalDateTime now = LocalDateTime.now();
        String issuedAt = now.format(TS);
        openDao.touchLastAccess(appId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accessToken", "oat_" + appId.substring(Math.max(0, appId.length() - 4)) + "_"
                + Long.toString(System.currentTimeMillis(), 36));
        data.put("tokenType", "Bearer");
        data.put("expiresIn", TOKEN_EXPIRES_IN);
        data.put("appId", appId);
        data.put("appName", str(row.get("app_name")));
        data.put("scopes", parseScopes(str(row.get("scopes_json"))));
        data.put("issuedAt", issuedAt);
        return FrontResult.ok("令牌换取成功", data);
    }

    // ==================== 工具 ====================

    /** mock 的 requireAdmin：未登录 40101，非管理员 40301 */
    private void requireAdmin() {
        if (UserContext.userId() == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或登录凭证已失效，请重新登录");
        }
        String roleCode = UserContext.roleCode();
        if (FrontPerms.isAdmin(roleCode) || FrontPerms.has(FrontPerms.permsOf(roleCode), FrontPerms.WILDCARD)) {
            return;
        }
        throw new BizException(BizException.CODE_FORBIDDEN, "该操作仅限管理员");
    }

    private Map<String, Object> toFrontApp(Map<String, Object> row, boolean mask) {
        String secret = str(row.get("app_secret"));
        Map<String, Object> app = new LinkedHashMap<>();
        app.put("id", row.get("id") == null ? 0L : ((Number) row.get("id")).longValue());
        app.put("appId", str(row.get("app_id")));
        app.put("appName", str(row.get("app_name")));
        app.put("appSecret", mask ? maskSecret(secret) : secret);
        app.put("status", str(row.get("status")));
        app.put("statusName", str(row.get("status_name")));
        app.put("scopes", parseScopes(str(row.get("scopes_json"))));
        app.put("createdAt", str(row.get("created_at")));
        app.put("lastAccessAt", str(row.get("last_access_at")));
        return app;
    }

    /** 与 mock 的 maskApp 一致：保留前 8 位 + **** */
    private static String maskSecret(String secret) {
        if (secret == null || secret.isEmpty()) {
            return "****";
        }
        String head = secret.length() > 8 ? secret.substring(0, 8) : secret;
        return head + "****";
    }

    private static List<String> parseScopes(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return MAPPER.readValue(json, MAPPER.getTypeFactory()
                    .constructCollectionType(List.class, String.class));
        } catch (Exception e) {
            log.warn("scopes_json 解析失败，降级为单元素列表: {}", json);
            return new ArrayList<>(Arrays.asList(json));
        }
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    public record AppBody(String appName, List<String> scopes) {
    }

    public record TokenBody(String appId, String appSecret) {
    }
}
