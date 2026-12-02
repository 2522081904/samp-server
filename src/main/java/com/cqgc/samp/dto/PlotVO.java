package com.cqgc.samp.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 地块列表项（API-10），含边界与当前作物。
 */
@Data
public class PlotVO {

    private Long plotId;
    private String plotCode;
    private String plotName;
    private BigDecimal areaMu;
    private String crop;
    private String soilType;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String boundary;
    private Long managerId;
    private String managerName;
    private Integer deviceCount;
    private Integer status;
}
