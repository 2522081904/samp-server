package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 农资出入库记录（表 sup_record）
 */
@Data
public class SupRecord {

    private Long id;
    private String recordNo;
    private Long itemId;
    private String bizType;
    private BigDecimal qty;
    private Long plotId;
    private Long operatorId;
    private String remark;
    private LocalDateTime recordTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
