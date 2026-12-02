package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 新增农事计划请求（API-11）。
 */
@Data
public class FarmPlanCreateRequest {

    @NotBlank(message = "计划名称不能为空")
    @Size(max = 100, message = "计划名称不能超过 100 字")
    private String planName;

    @NotNull(message = "地块不能为空")
    private Long plotId;

    @Size(max = 50, message = "作物名称不能超过 50 字")
    private String crop;

    @NotBlank(message = "作业类型不能为空")
    @Pattern(regexp = "^(PRUNE|FERTILIZE|HARVEST|IRRIGATE|SPRAY|PLANT|WEED)$",
            message = "作业类型只能是 PRUNE、FERTILIZE、HARVEST、IRRIGATE、SPRAY、PLANT、WEED")
    private String workType;

    @NotNull(message = "计划开始日期不能为空")
    private LocalDate planStart;

    private LocalDate planEnd;

    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;
}
