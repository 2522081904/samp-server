package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 租户（表 sys_tenant）
 */
@Data
public class SysTenant {

    private Long id;
    private String tenantCode;
    private String tenantName;
    private String contactName;
    private String contactPhone;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
