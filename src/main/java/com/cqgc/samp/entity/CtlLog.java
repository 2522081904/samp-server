package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 控制日志（表 ctl_log）
 */
@Data
public class CtlLog {

    private Long id;
    private Long commandId;
    private Long deviceId;
    private String action;
    private String result;
    private String detail;
    private Long operatorId;
    private LocalDateTime logTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
