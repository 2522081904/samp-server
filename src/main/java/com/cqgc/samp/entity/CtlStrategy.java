package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 联动策略（表 ctl_strategy）
 */
@Data
public class CtlStrategy {

    private Long id;
    private String strategyName;
    private Long plotId;
    private Long deviceId;
    private String metricCode;
    private String operator;
    private BigDecimal threshold;
    private String action;
    private String actionParams;
    private Integer enabled;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
