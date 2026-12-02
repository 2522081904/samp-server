package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 地块（表 farm_plot）
 */
@Data
public class FarmPlot {

    private Long id;
    private String plotCode;
    private String plotName;
    private BigDecimal areaMu;
    private String crop;
    private String soilType;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String boundary;
    private Long managerId;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
