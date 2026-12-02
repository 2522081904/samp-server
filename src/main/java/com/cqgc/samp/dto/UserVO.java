package com.cqgc.samp.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户列表项（API-25 GET），不含密码。
 */
@Data
public class UserVO {

    private Long userId;
    private String username;
    private String realName;
    private String phone;
    private String email;
    private String roleCode;
    private String roleName;
    private Integer status;
    private LocalDateTime lastLoginAt;
    private LocalDateTime createTime;
}
