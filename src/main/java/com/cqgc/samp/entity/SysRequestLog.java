package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 幂等请求记录（表 sys_request_log）
 */
@Data
public class SysRequestLog {

    private Long id;
    private String requestId;
    private String requestUri;
    private String bizResult;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
