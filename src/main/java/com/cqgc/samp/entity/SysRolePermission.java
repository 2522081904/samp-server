package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色权限关联（表 sys_role_permission）
 */
@Data
public class SysRolePermission {

    private Long id;
    private Long roleId;
    private Long permId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
