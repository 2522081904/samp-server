package com.cqgc.samp.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 登录响应（API-01）：{token, expiresIn, userInfo{userId,username,roleCode}}。
 */
@Data
public class LoginResponse {

    private String token;
    private Long expiresIn;
    private UserInfo userInfo;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserInfo {
        private Long userId;
        private String username;
        private String roleCode;
    }
}
