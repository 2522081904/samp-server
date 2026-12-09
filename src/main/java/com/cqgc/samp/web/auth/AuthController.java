package com.cqgc.samp.web.auth;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.FrontResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * BFF 认证端点（前缀 {@code /api/bff/v1}）。
 *
 * <p>与 legacy {@code /api/v1/auth/*} 并存、互不影响：legacy 保留 {@code Result(code=200)}
 * 与真实 4xx 语义，这里统一返回 {@code FrontResult(code=0)} 且错误也是 HTTP 200
 * （前端 {@code request.js} 只认 body.code）。
 *
 * <p>登录不要求 token（已加入 {@code AuthInterceptor} 白名单）；
 * {@code /me} 与 {@code /password} 依赖拦截器写入的 {@link UserContext}。
 */
@Slf4j
@RestController("bffAuthController")
@RequestMapping("/api/bff/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final FrontAuthService frontAuthService;

    /**
     * 账号密码登录。前端不传 {@code tenantCode}，内部固定 {@code T0001}。
     */
    @PostMapping("/login")
    public FrontResult<Map<String, Object>> login(@RequestBody(required = false) LoginBody body,
                                                 HttpServletRequest request) {
        if (body == null) {
            throw new BizException(BizException.CODE_PARAM, "账号和密码不能为空");
        }
        Map<String, Object> data = frontAuthService.login(
                body.username(), body.password(), body.tenantCode(), clientIp(request));
        return FrontResult.ok("登录成功", data);
    }

    /**
     * 当前登录用户：{@code {user, menus, roles, permissions}}。
     */
    @GetMapping("/me")
    public FrontResult<Map<String, Object>> me() {
        Long userId = UserContext.userId();
        if (userId == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或令牌已过期");
        }
        return FrontResult.ok(frontAuthService.profile(userId));
    }

    /**
     * 自助修改密码。成功 {@code data=null}。
     */
    @PutMapping("/password")
    public FrontResult<Void> changePassword(@RequestBody(required = false) PasswordBody body) {
        Long userId = UserContext.userId();
        if (userId == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或令牌已过期");
        }
        if (body == null) {
            throw new BizException(BizException.CODE_PARAM, "原密码和新密码不能为空");
        }
        frontAuthService.changePassword(userId, body.oldPassword(), body.newPassword());
        return FrontResult.ok("密码已修改", null);
    }

    /** 取真实客户端地址（兼容反代头），仅用于登录日志。 */
    private static String clientIp(HttpServletRequest request) {
        if (request == null) {
            return "";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) {
            return real.trim();
        }
        return request.getRemoteAddr();
    }

    /** 登录请求体。{@code tenantCode} 可选，前端不传。 */
    public record LoginBody(String username, String password, String tenantCode) {
    }

    /** 改密请求体。 */
    public record PasswordBody(String oldPassword, String newPassword) {
    }
}
