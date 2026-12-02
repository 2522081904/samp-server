package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 登录请求（API-01）。
 */
@Data
public class LoginRequest {

    @NotBlank(message = "登录账号不能为空")
    @Size(min = 4, max = 50, message = "登录账号长度需在 4-50 之间")
    private String username;

    @NotBlank(message = "登录密码不能为空")
    @Size(min = 6, max = 50, message = "登录密码长度需在 6-50 之间")
    private String password;

    @NotBlank(message = "租户编码不能为空")
    @Pattern(regexp = "^T\\d{4}$", message = "租户编码格式应为 T 加 4 位数字")
    private String tenantCode;
}
