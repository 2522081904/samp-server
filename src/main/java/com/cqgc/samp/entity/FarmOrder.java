package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 农事工单（表 farm_order）
 */
@Data
public class FarmOrder {

    private Long id;
    private String orderNo;
    private Long planId;
    private Long plotId;
    private String workType;
    private Long workerId;
    private String status;
    private LocalDateTime checkinAt;
    private BigDecimal checkinLng;
    private BigDecimal checkinLat;
    private String checkinPhoto;
    private LocalDateTime finishAt;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
