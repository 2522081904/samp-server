package com.cqgc.samp.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 生成溯源码请求（API-16）。
 */
@Data
public class TraceCodeCreateRequest {

    @NotNull(message = "批次 ID 不能为空")
    private Long batchId;

    @NotNull(message = "生成数量不能为空")
    @Min(value = 1, message = "生成数量至少为 1")
    private Integer count;

    /** 有效期天数，为空默认 365 天 */
    private Integer expireDays;
}
