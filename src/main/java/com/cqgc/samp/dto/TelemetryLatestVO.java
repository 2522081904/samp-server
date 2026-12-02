package com.cqgc.samp.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 最新环境数据（API-06）。
 */
@Data
public class TelemetryLatestVO {

    private Long deviceId;
    private String deviceCode;
    private String deviceName;
    private Long plotId;
    private String plotName;
    private String metricCode;
    private java.math.BigDecimal metricValue;
    private String unit;
    private LocalDateTime collectTime;
}
