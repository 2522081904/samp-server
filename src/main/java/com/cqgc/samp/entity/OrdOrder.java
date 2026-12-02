package com.cqgc.samp.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单（表 ord_order）
 */
@Data
public class OrdOrder {

    private Long id;
    private String orderNo;
    private Long batchId;
    private String customer;
    private String contactPhone;
    private BigDecimal qtyKg;
    private Integer amountFen;
    private String status;
    private LocalDateTime shipAt;
    private String expressNo;
    private String requestId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
