package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 控制指令（表 ctl_command）
 */
@Data
public class CtlCommand {

    private Long id;
    private String commandNo;
    private Long deviceId;
    private Long plotId;
    private String action;
    private String params;
    private String status;
    private String commandSource;
    private String requestId;
    private Long operatorId;
    private LocalDateTime sentAt;
    private LocalDateTime ackAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
