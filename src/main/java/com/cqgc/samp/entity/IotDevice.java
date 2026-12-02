package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备台账（表 iot_device）
 */
@Data
public class IotDevice {

    private Long id;
    private String deviceCode;
    private String deviceName;
    private String deviceType;
    private Long plotId;
    private String model;
    private Integer online;
    private String status;
    private LocalDateTime lastOnlineAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
