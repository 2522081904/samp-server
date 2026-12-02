package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 农资台账（表 sup_item）
 */
@Data
public class SupItem {

    private Long id;
    private String itemCode;
    private String itemName;
    private String category;
    private String spec;
    private String unit;
    private BigDecimal stockQty;
    private BigDecimal warnQty;
    private Integer priceFen;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
