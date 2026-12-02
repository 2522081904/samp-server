package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色（表 sys_role）
 */
@Data
public class SysRole {

    private Long id;
    private String roleCode;
    private String roleName;
    private String dataScope;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
