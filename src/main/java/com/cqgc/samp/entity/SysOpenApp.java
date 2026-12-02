package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 开放接口应用（表 sys_open_app）
 */
@Data
public class SysOpenApp {

    private Long id;
    private String appKey;
    private String appSecret;
    private String appName;
    private String scope;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
