package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采收批次（表 trc_batch）
 */
@Data
public class TrcBatch {

    private Long id;
    private String batchNo;
    private Long plotId;
    private String crop;
    private LocalDate harvestDate;
    private BigDecimal qtyKg;
    private String qualityGrade;
    private String status;
    private Long operatorId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
