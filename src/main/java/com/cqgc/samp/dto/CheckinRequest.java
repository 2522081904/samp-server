package com.cqgc.samp.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 工单打卡请求（API-12）。
 */
@Data
public class CheckinRequest {

    @NotNull(message = "经度不能为空")
    @DecimalMin(value = "-180.0", message = "经度范围应为 -180 ~ 180")
    @DecimalMax(value = "180.0", message = "经度范围应为 -180 ~ 180")
    private BigDecimal longitude;

    @NotNull(message = "纬度不能为空")
    @DecimalMin(value = "-90.0", message = "纬度范围应为 -90 ~ 90")
    @DecimalMax(value = "90.0", message = "纬度范围应为 -90 ~ 90")
    private BigDecimal latitude;

    private String photoUrl;
}
