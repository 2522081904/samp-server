package com.cqgc.samp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 告警处置请求（API-20）。
 */
@Data
public class AlarmHandleRequest {

    @NotBlank(message = "处置说明不能为空")
    @Size(max = 500, message = "处置说明不能超过 500 字")
    private String handleNote;
}
