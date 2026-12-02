package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 订单发货请求（API-23）。
 */
@Data
public class ShipRequest {

    @NotBlank(message = "快递单号不能为空")
    @Size(min = 6, max = 64, message = "快递单号长度需在 6-64 之间")
    private String expressNo;
}
