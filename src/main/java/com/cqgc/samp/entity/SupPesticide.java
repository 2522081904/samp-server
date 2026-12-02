package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 农药使用记录（表 sup_pesticide）
 */
@Data
public class SupPesticide {

    private Long id;
    private String recordNo;
    private Long plotId;
    private Long batchId;
    private Long itemId;
    private String pesticideName;
    private String dosage;
    private String dilution;
    private Integer safetyDays;
    private LocalDate sprayDate;
    private Long operatorId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
