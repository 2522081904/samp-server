package com.cqgc.samp.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备列表项（API-03）。
 */
@Data
public class DeviceVO {

    private Long deviceId;
    private String deviceCode;
    private String deviceName;
    private String deviceType;
    private Long plotId;
    private String plotName;
    private String model;
    private Integer online;
    private String status;
    private LocalDateTime lastOnlineAt;
    private Integer safetyLocked;
    private String lockReason;
}
