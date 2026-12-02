package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 溯源码（表 trc_code）
 */
@Data
public class TrcCode {

    private Long id;
    private String traceCode;
    private Long batchId;
    private String qrUrl;
    private String status;
    private Integer scanCount;
    private LocalDate expireDate;
    private String requestId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
