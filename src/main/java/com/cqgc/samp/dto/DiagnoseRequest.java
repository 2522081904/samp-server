package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AI 病虫害识别请求（API-21）。
 */
@Data
public class DiagnoseRequest {

    private Long plotId;

    @Size(max = 50, message = "作物名称不能超过 50 字")
    private String crop;

    @NotBlank(message = "症状描述不能为空")
    @Size(min = 4, max = 500, message = "症状描述长度需在 4-500 之间")
    private String symptom;

    @Size(max = 300, message = "图片地址不能超过 300 字")
    private String imageUrl;
}
