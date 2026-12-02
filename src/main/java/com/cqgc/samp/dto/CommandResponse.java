package com.cqgc.samp.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备控制响应（API-04）：{commandId, status, sentAt}。
 */
@Data
public class CommandResponse {

    private String commandId;
    private String status;
    private LocalDateTime sentAt;
}
