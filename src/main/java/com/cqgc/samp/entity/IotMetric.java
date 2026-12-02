package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 指标字典（表 iot_metric）
 */
@Data
public class IotMetric {

    private Long id;
    private String metricCode;
    private String metricName;
    private String unit;
    private BigDecimal valueMin;
    private BigDecimal valueMax;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
