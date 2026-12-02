package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 遥测数据（表 iot_telemetry）
 */
@Data
public class IotTelemetry {

    private Long id;
    private Long deviceId;
    private Long plotId;
    private String metricCode;
    private BigDecimal metricValue;
    private String unit;
    private LocalDateTime collectTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
