package com.cqgc.samp.service;

import com.cqgc.samp.dto.DiagnoseRequest;
import com.cqgc.samp.dto.DiagnoseVO;
import com.cqgc.samp.dto.ReportVO;

/**
 * 数据分析服务（API-21 AI 病虫害识别、API-22 报表导出）。
 */
public interface AnalysisService {

    DiagnoseVO diagnose(DiagnoseRequest request);

    ReportVO export(String reportType, String startDate, String endDate);
}
