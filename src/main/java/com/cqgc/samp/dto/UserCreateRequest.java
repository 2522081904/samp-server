package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增用户请求（API-25 POST）。
 */
@Data
public class UserCreateRequest {

    @NotBlank(message = "登录账号不能为空")
    @Size(min = 4, max = 50, message = "登录账号长度需在 4-50 之间")
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{3,49}$", message = "登录账号需以字母开头，仅含字母数字下划线")
    private String username;

    @NotBlank(message = "登录密码不能为空")
    @Size(min = 8, max = 50, message = "登录密码长度需在 8-50 之间")
    private String password;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名不能超过 50 字")
    private String realName;

    @NotBlank(message = "角色编码不能为空")
    @Pattern(regexp = "^(ADMIN|OPS|FARMER|SUPERVISOR)$", message = "角色编码只能是 ADMIN、OPS、FARMER、SUPERVISOR")
    private String roleCode;

    private String phone;

    private String email;

    private String tenantCode = "T0001";
}
