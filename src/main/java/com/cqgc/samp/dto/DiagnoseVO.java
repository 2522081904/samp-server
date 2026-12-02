package com.cqgc.samp.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 病虫害识别结果（API-21）。规则匹配实现，非模型推理。
 */
@Data
public class DiagnoseVO {

    private String diagnosisNo;
    private String diseaseCode;
    private String diseaseName;
    private BigDecimal confidence;
    private String suggestion;
    private String level;
    private LocalDateTime createdAt;
}
