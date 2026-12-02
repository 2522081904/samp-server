package com.cqgc.samp.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录用户上下文（由 AuthInterceptor 从 JWT 解析后放入 ThreadLocal）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {
    private Long userId;
    private String username;
    private String roleCode;
}
