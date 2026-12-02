package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 检测报告（表 trc_inspect）
 */
@Data
public class TrcInspect {

    private Long id;
    private String reportNo;
    private Long batchId;
    private String item;
    private String result;
    private String valueText;
    private String standard;
    private String agency;
    private LocalDate inspectDate;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
