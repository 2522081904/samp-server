package com.cqgc.samp.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 指令下发响应（API-04）：{commandId, status, sentAt}。
 */
@Data
public class CommandResultVO {

    private String commandId;
    private String status;
    private LocalDateTime sentAt;

    public CommandResultVO() {
    }

    public CommandResultVO(String commandId, String status, LocalDateTime sentAt) {
        this.commandId = commandId;
        this.status = status;
        this.sentAt = sentAt;
    }
}
