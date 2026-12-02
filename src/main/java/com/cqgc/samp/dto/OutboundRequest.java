package com.cqgc.samp.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 农资出库请求（API-13）。
 */
@Data
public class OutboundRequest {

    @NotNull(message = "农资 ID 不能为空")
    private Long itemId;

    @NotNull(message = "出库数量不能为空")
    @DecimalMin(value = "0.01", message = "出库数量必须大于 0")
    private BigDecimal qty;

    @NotNull(message = "地块不能为空")
    private Long plotId;

    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;
}
