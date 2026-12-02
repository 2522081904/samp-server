package com.cqgc.samp.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 历史遥测记录（API-07）。
 */
@Data
public class TelemetryHistoryVO {

    private Long deviceId;
    private String deviceCode;
    private String deviceName;
    private Long plotId;
    private String plotName;
    private String metricCode;
    private BigDecimal metricValue;
    private String unit;
    private LocalDateTime collectTime;
}
