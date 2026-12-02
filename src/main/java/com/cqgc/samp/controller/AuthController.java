package com.cqgc.samp.controller;

import com.cqgc.samp.common.Result;
import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.dto.LoginRequest;
import com.cqgc.samp.dto.LoginResponse;
import com.cqgc.samp.dto.ProfileVO;
import com.cqgc.samp.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证控制器：API-01 登录、API-02 当前用户。
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** API-01 POST /api/v1/auth/login */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String ip = http.getRemoteAddr();
        return Result.ok("登录成功", authService.login(request, ip));
    }

    /** API-02 GET /api/v1/auth/profile */
    @GetMapping("/profile")
    public Result<ProfileVO> profile() {
        return Result.ok(authService.profile(UserContext.userId()));
    }
}
