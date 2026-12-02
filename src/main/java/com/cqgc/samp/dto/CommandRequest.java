package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.Map;

/**
 * 设备控制请求（API-04）。
 */
@Data
public class CommandRequest {

    @NotBlank(message = "指令动作不能为空")
    @Pattern(regexp = "^(START|STOP|SET)$", message = "指令动作只能是 START、STOP、SET")
    private String action;

    private Map<String, Object> params;
}
