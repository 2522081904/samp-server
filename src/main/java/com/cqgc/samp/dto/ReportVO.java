package com.cqgc.samp.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 报表导出结果（API-22）。默认返回 JSON 表格结构，format=csv 时返回 CSV 文本流。
 */
@Data
public class ReportVO {

    private String reportType;
    private LocalDateTime generatedAt;
    private Integer total;
    private List<String> columns;
    private List<List<String>> rows;
}
