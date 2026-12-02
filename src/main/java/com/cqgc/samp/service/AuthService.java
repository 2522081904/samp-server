package com.cqgc.samp.service;

import com.cqgc.samp.dto.LoginRequest;
import com.cqgc.samp.dto.LoginResponse;
import com.cqgc.samp.dto.ProfileVO;

/**
 * 认证服务（API-01、API-02）。
 */
public interface AuthService {

    LoginResponse login(LoginRequest request, String clientIp);

    ProfileVO profile(Long userId);
}
