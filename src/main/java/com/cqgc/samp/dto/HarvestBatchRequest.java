package com.cqgc.samp.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 采收批次登记请求（API-15）。
 */
@Data
public class HarvestBatchRequest {

    @NotNull(message = "地块不能为空")
    private Long plotId;

    @NotBlank(message = "作物名称不能为空")
    @Size(max = 50, message = "作物名称不能超过 50 字")
    private String crop;

    @NotNull(message = "采收日期不能为空")
    private LocalDate harvestDate;

    @NotNull(message = "采收数量不能为空")
    @DecimalMin(value = "0.01", message = "采收数量必须大于 0")
    private BigDecimal qtyKg;

    @NotBlank(message = "质量等级不能为空")
    @Pattern(regexp = "^(A|B|C)$", message = "质量等级只能是 A、B、C")
    private String qualityGrade;
}
