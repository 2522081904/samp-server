package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 识别记录（表 anl_diagnosis）
 */
@Data
public class AnlDiagnosis {

    private Long id;
    private String diagnosisNo;
    private Long plotId;
    private String crop;
    private String imageUrl;
    private String symptom;
    private String diseaseCode;
    private String diseaseName;
    private BigDecimal confidence;
    private String suggestion;
    private Long operatorId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
