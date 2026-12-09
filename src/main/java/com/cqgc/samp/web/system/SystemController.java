package com.cqgc.samp.web.system;

import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import com.cqgc.samp.common.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 系统管理 BFF 端点（6 条）。
 *
 * <p>bean 名显式指定为 {@code bffSystemController}，与 legacy {@code UserController} 隔离。
 * 路径挂在 {@code /api/bff/v1/system}。
 */
@Slf4j
@RestController("bffSystemController")
@RequestMapping("/api/bff/v1/system")
@RequiredArgsConstructor
public class SystemController {

    private final SystemService systemService;

    // ---------------------------------------------------------------- 用户

    /** GET /system/users?keyword=&roleCode=&status=&page=&size= */
    @GetMapping("/users")
    public FrontResult<FrontPage<Map<String, Object>>> listUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String roleCode,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        requireLogin();
        return FrontResult.ok(systemService.listUsers(keyword, roleCode, status, page, size));
    }

    /** POST /system/users：初始口令 Agri@2026，同时写 bff_user 与 sys_user */
    @PostMapping("/users")
    public FrontResult<Map<String, Object>> createUser(@RequestBody(required = false) UserBody body) {
        requireLogin();
        UserBody safe = body == null
                ? new UserBody(null, null, null, null, null, null, null) : body;
        Map<String, Object> user = systemService.createUser(safe.username(), safe.name(),
                safe.roleCode(), safe.phone(), safe.email(), safe.status(), safe.plotIds());
        return FrontResult.ok("用户已创建", user);
    }

    /** PUT /system/users/{id}：改资料 / 角色 / 状态 / 绑定地块 */
    @PutMapping("/users/{id}")
    public FrontResult<Map<String, Object>> updateUser(@PathVariable String id,
                                                       @RequestBody(required = false) Map<String, Object> body) {
        requireLogin();
        return FrontResult.ok("用户已更新", systemService.updateUser(id, body));
    }

    /** POST /system/users/{id}/reset-password：重置为初始口令，data 为 null */
    @PostMapping("/users/{id}/reset-password")
    public FrontResult<Void> resetPassword(@PathVariable String id) {
        requireLogin();
        String message = systemService.resetPassword(id);
        return FrontResult.ok(message, null);
    }

    // ---------------------------------------------------------------- 角色

    /** GET /system/roles?keyword=&page=&size= */
    @GetMapping("/roles")
    public FrontResult<FrontPage<Map<String, Object>>> listRoles(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        requireLogin();
        return FrontResult.ok(systemService.listRoles(keyword, page, size));
    }

    /** POST /system/roles：body 带 id 为修改，不带为新建 */
    @PostMapping("/roles")
    public FrontResult<Map<String, Object>> saveRole(@RequestBody(required = false) RoleBody body) {
        requireLogin();
        RoleBody safe = body == null ? new RoleBody(null, null, null, null, null, null) : body;
        boolean hasId = safe.id() != null && !String.valueOf(safe.id()).trim().isEmpty();
        Map<String, Object> role = systemService.saveRole(safe.id(), safe.code(), safe.name(),
                safe.description(), safe.dataScope(), safe.perms());
        return FrontResult.ok(hasId ? "角色已更新" : "角色已创建", role);
    }

    // ---------------------------------------------------------------- 工具

    private void requireLogin() {
        if (UserContext.userId() == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或令牌已过期");
        }
    }

    /** POST /system/users 请求体 */
    public record UserBody(String username, String name, String roleCode, String phone, String email,
                           String status, List<String> plotIds) {
    }

    /** POST /system/roles 请求体（id 有值即修改） */
    public record RoleBody(Object id, String code, String name, String description,
                           String dataScope, List<String> perms) {
    }
}
