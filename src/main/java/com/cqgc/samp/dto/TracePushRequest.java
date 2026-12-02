package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 开放接口追溯上报请求（API-26）。body 直接为 {batchNo, inspections[], events[]}。
 */
@Data
public class TracePushRequest {

    @NotBlank(message = "batchNo 不能为空")
    private String batchNo;

    private String crop;

    private String plotName;

    @NotEmpty(message = "事件数组不能为空")
    private List<Event> events;

    private List<Map<String, String>> inspections;

    @Data
    public static class Event {

        @NotBlank(message = "事件日期不能为空")
        private String date;

        @NotBlank(message = "事件动作不能为空")
        private String action;
    }
}
