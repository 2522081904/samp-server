package com.cqgc.samp.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 控制日志项（API-09）。
 */
@Data
public class ControlLogVO {

    private Long logId;
    private Long commandId;
    private String commandNo;
    private Long deviceId;
    private String deviceCode;
    private String deviceName;
    private Long plotId;
    private String plotName;
    private String action;
    private String result;
    private String detail;
    private String commandSource;
    private String operatorName;
    private LocalDateTime logTime;
}
