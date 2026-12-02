package com.cqgc.samp.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 遥测上报结果（API-05）。
 */
@Data
public class TelemetryBatchVO {

    private Long deviceId;
    private String deviceCode;
    private Integer received;

    public TelemetryBatchVO() {
    }

    public TelemetryBatchVO(Long deviceId, String deviceCode, Integer received) {
        this.deviceId = deviceId;
        this.deviceCode = deviceCode;
        this.received = received;
    }
}
