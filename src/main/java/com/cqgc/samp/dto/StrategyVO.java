package com.cqgc.samp.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 策略创建结果（API-08）。
 */
@Data
public class StrategyVO {

    private Long strategyId;
    private String strategyName;
    private Long deviceId;
    private String metricCode;
    private String operator;
    private BigDecimal threshold;
    private String action;
    private Boolean enabled;
}
