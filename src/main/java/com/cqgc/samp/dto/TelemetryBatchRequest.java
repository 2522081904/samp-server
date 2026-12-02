package com.cqgc.samp.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 遥测批量上报请求（API-05）。按 CHG-02 采用 items[].ts 作为采集时间。
 */
@Data
public class TelemetryBatchRequest {

    @NotNull(message = "设备 ID 不能为空")
    private Long deviceId;

    @NotEmpty(message = "上报数据项不能为空")
    @Valid
    private List<Item> items;

    @Data
    public static class Item {

        @NotBlank(message = "指标编码不能为空")
        private String metricCode;

        @NotNull(message = "指标值不能为空")
        private BigDecimal value;

        /** 采集时间，格式 yyyy-MM-dd HH:mm:ss；为空时取服务器当前时间 */
        private LocalDateTime ts;
    }
}
