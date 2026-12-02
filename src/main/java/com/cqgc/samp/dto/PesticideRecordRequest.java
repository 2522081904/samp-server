package com.cqgc.samp.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 农药使用登记请求（API-14）。
 */
@Data
public class PesticideRecordRequest {

    @NotNull(message = "地块不能为空")
    private Long plotId;

    private Long batchId;

    private Long itemId;

    @NotBlank(message = "农药名称不能为空")
    @Size(max = 100, message = "农药名称不能超过 100 字")
    private String pesticideName;

    @NotBlank(message = "用药量不能为空")
    @Size(max = 50, message = "用药量不能超过 50 字")
    private String dosage;

    @Size(max = 50, message = "稀释倍数不能超过 50 字")
    private String dilution;

    @NotNull(message = "安全间隔期不能为空")
    @Min(value = 0, message = "安全间隔期不能为负数")
    private Integer safetyDays;

    @NotNull(message = "施药日期不能为空")
    private LocalDate sprayDate;
}
