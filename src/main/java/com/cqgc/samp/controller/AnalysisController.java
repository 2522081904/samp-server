package com.cqgc.samp.controller;

import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.DiagnoseRequest;
import com.cqgc.samp.dto.DiagnoseVO;
import com.cqgc.samp.dto.ReportVO;
import com.cqgc.samp.service.AnalysisService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 数据分析控制器：API-21 AI 病虫害识别、API-22 报表导出。
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AnalysisController {

    private final AnalysisService analysisService;

    /** API-21 POST /api/v1/ai/diagnose */
    @PostMapping("/ai/diagnose")
    public Result<DiagnoseVO> diagnose(@Valid @RequestBody DiagnoseRequest request) {
        return Result.ok("识别完成", analysisService.diagnose(request));
    }

    /**
     * API-22 GET /api/v1/reports/export
     * format 缺省 json：返回统一响应体（columns + rows）；format=csv：以 text/csv 流式下载。
     */
    @GetMapping("/reports/export")
    public void export(@RequestParam(value = "reportType", required = false) String reportType,
                       @RequestParam(value = "startDate", required = false) String startDate,
                       @RequestParam(value = "endDate", required = false) String endDate,
                       @RequestParam(value = "format", required = false, defaultValue = "json") String format,
                       HttpServletResponse response) throws IOException {
        ReportVO report = analysisService.export(reportType, startDate, endDate);
        if (!"csv".equalsIgnoreCase(format)) {
            response.setContentType("application/json;charset=UTF-8");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(toJson(report));
            return;
        }
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + report.getReportType() + "-report.csv\"");
        PrintWriter writer = response.getWriter();
        writer.write('\ufeff');
        writer.println(String.join(",", report.getColumns()));
        for (List<String> row : report.getRows()) {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) {
                    line.append(',');
                }
                line.append(csvCell(row.get(i)));
            }
            writer.println(line);
        }
        writer.flush();
    }

    private String csvCell(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private String toJson(ReportVO report) {
        StringBuilder sb = new StringBuilder(256 + report.getRows().size() * 64);
        sb.append("{\"code\":200,\"message\":\"导出成功\",\"data\":{");
        sb.append("\"reportType\":\"").append(escape(report.getReportType())).append("\",");
        sb.append("\"generatedAt\":\"").append(report.getGeneratedAt()
                .format(com.cqgc.samp.config.JacksonConfig.DATE_TIME)).append("\",");
        sb.append("\"total\":").append(report.getTotal()).append(',');
        sb.append("\"columns\":[");
        List<String> columns = report.getColumns();
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(escape(columns.get(i))).append('"');
        }
        sb.append("],\"rows\":[");
        for (int i = 0; i < report.getRows().size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('[');
            List<String> row = report.getRows().get(i);
            for (int j = 0; j < row.size(); j++) {
                if (j > 0) {
                    sb.append(',');
                }
                sb.append('"').append(escape(row.get(j))).append('"');
            }
            sb.append(']');
        }
        sb.append("]}}");
        return sb.toString();
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
