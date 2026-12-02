package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 农事计划（表 farm_plan）
 */
@Data
public class FarmPlan {

    private Long id;
    private String planNo;
    private String planName;
    private Long plotId;
    private String crop;
    private String workType;
    private LocalDate planStart;
    private LocalDate planEnd;
    private Long ownerId;
    private String status;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
