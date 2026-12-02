package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 安全锁（表 ctl_safety_lock）
 */
@Data
public class CtlSafetyLock {

    private Long id;
    private Long deviceId;
    private String lockType;
    private String lockReason;
    private Long operatorId;
    private LocalDateTime lockTime;
    private LocalDateTime releaseTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
