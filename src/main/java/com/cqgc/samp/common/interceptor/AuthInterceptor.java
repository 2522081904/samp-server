package com.cqgc.samp.common.interceptor;

import com.cqgc.samp.common.JwtUtil;
import com.cqgc.samp.common.LoginUser;
import com.cqgc.samp.common.Result;
import com.cqgc.samp.common.UserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * 认证拦截器：校验 Authorization: Bearer &lt;token&gt;，失败返回 40101。
 * 白名单：/api/v1/auth/login、GET /api/v1/trace/**、/openapi/**。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String uri = request.getRequestURI();
        if (isWhiteList(uri, request.getMethod())) {
            return true;
        }
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return reject(response, "未登录或令牌已过期");
        }
        String token = auth.substring(7).trim();
        try {
            LoginUser user = jwtUtil.parse(token);
            UserContext.set(user);
            return true;
        } catch (Exception e) {
            log.warn("令牌校验失败 uri={} err={}", uri, e.getMessage());
            return reject(response, "未登录或令牌已过期");
        }
    }

    private boolean isWhiteList(String uri, String method) {
        if (uri.equals("/api/v1/auth/login")) {
            return true;
        }
        if (uri.startsWith("/openapi/")) {
            return true;
        }
        // BFF 契约层白名单：登录接口本身不能要求 token；
        // 公开溯源页需要匿名访问（前端扫码页不带 token）。
        if ("POST".equalsIgnoreCase(method) && uri.equals("/api/bff/v1/auth/login")) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method) && uri.startsWith("/api/bff/v1/trace/public/")) {
            return true;
        }
        // 第三方用 appId/appSecret 换 token 的开放入口，本身不能要求登录态。
        if ("POST".equalsIgnoreCase(method) && uri.equals("/api/bff/v1/open/token")) {
            return true;
        }
        return "GET".equalsIgnoreCase(method) && uri.startsWith("/api/v1/trace/");
    }

    private boolean reject(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Result<Void> body = Result.fail(40101, message);
        response.getWriter().write(objectMapper.writeValueAsString(body));
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        UserContext.clear();
    }
}
