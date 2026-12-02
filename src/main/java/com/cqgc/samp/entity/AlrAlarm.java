package com.cqgc.samp.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 告警（表 alr_alarm）
 */
@Data
public class AlrAlarm {

    private Long id;
    private String alarmNo;
    private String targetType;
    private Long targetId;
    private String alarmType;
    private String level;
    private String content;
    private String status;
    private Long handleBy;
    private LocalDateTime handleAt;
    private String handleNote;
    private LocalDateTime alarmTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
