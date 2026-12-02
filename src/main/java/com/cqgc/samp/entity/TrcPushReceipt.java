package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 开放接口上报回执（表 trc_push_receipt）
 */
@Data
public class TrcPushReceipt {

    private Long id;
    private String receiptNo;
    private String appKey;
    private String batchNo;
    private Integer receivedCount;
    private String bodyHash;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
