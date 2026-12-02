package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 检测报告录入请求（API-18）。
 */
@Data
public class InspectReportRequest {

    @NotNull(message = "批次 ID 不能为空")
    private Long batchId;

    @NotBlank(message = "检测项目不能为空")
    @Size(max = 64, message = "检测项目不能超过 64 字")
    private String item;

    @NotBlank(message = "检测结论不能为空")
    @Size(max = 32, message = "检测结论不能超过 32 字")
    private String result;

    @Size(max = 64, message = "检测值不能超过 64 字")
    private String valueText;

    @Size(max = 64, message = "标准限值不能超过 64 字")
    private String standard;

    @Size(max = 100, message = "检测机构不能超过 100 字")
    private String agency;

    @NotNull(message = "检测日期不能为空")
    private LocalDate inspectDate;
}
