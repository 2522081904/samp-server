package com.cqgc.samp.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 新增联动策略请求（API-08）。
 */
@Data
public class StrategyCreateRequest {

    @NotBlank(message = "策略名称不能为空")
    @Size(max = 100, message = "策略名称不能超过 100 字")
    private String strategyName;

    private Long plotId;

    @NotNull(message = "执行设备不能为空")
    private Long deviceId;

    @NotBlank(message = "触发指标不能为空")
    @Pattern(regexp = "^(TEMP|HUMI|SOIL_TEMP|SOIL_MOIST|LIGHT|CO2)$",
            message = "触发指标只能是 TEMP、HUMI、SOIL_TEMP、SOIL_MOIST、LIGHT、CO2")
    private String metricCode;

    @NotBlank(message = "比较符不能为空")
    @Pattern(regexp = "^(GT|LT|GTE|LTE)$", message = "比较符只能是 GT、LT、GTE、LTE")
    private String operator;

    @NotNull(message = "阈值不能为空")
    @DecimalMin(value = "-99999", message = "阈值超出范围")
    private BigDecimal threshold;

    @NotBlank(message = "联动动作不能为空")
    @Pattern(regexp = "^(START|STOP|SET)$", message = "联动动作只能是 START、STOP、SET")
    private String action;

    @Size(max = 200, message = "动作参数不能超过 200 字")
    private String actionParams;

    private Boolean enabled = Boolean.TRUE;
}
