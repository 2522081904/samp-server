package com.cqgc.samp.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 告警列表项（API-19），带关联对象名称与处置人。
 */
@Data
public class AlarmVO {

    private Long alarmId;
    private String alarmNo;
    private String targetType;
    private Long targetId;
    private String targetName;
    private String alarmType;
    private String level;
    private String content;
    private String status;
    private String handleByName;
    private LocalDateTime handleAt;
    private String handleNote;
    private LocalDateTime alarmTime;
}
