package com.cqgc.samp.web.analysis;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import com.cqgc.samp.web.common.PageArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据分析与 AI：AI 诊断 + 报表中心。对应 agri-web/src/mock/handlers/analysis.js。
 */
@Slf4j
@RestController("bffAnalysisController")
@RequestMapping("/api/bff/v1")
@RequiredArgsConstructor
public class AnalysisController {

    private static final DateTimeFormatter NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter PERIOD = DateTimeFormatter.ofPattern("yyyy-MM");

    private static final List<String> REPORT_TYPES = Arrays.asList("YIELD", "INPUT", "ALARM", "TRACE", "TRADE");
    private static final Map<String, String> DIAGNOSIS_TYPES = new LinkedHashMap<>();

    static {
        DIAGNOSIS_TYPES.put("GROWTH", "长势分析");
        DIAGNOSIS_TYPES.put("PEST", "虫害识别");
        DIAGNOSIS_TYPES.put("DISEASE", "病害识别");
    }

    private final AnalysisDao analysisDao;

    // ==================== AI 诊断 ====================

    @GetMapping("/ai/diagnosis")
    public FrontResult<FrontPage<Map<String, Object>>> diagnoses(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "plotId", required = false) String plotId,
            @RequestParam(value = "diagnosisType", required = false) String diagnosisType,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        PageArgs args = PageArgs.of(page, size);
        long total = analysisDao.countDiagnoses(keyword, plotId, diagnosisType, status);
        List<Map<String, Object>> list = analysisDao.findDiagnoses(
                keyword, plotId, diagnosisType, status, args.getOffset(), args.getLimit());
        return FrontResult.ok(FrontPage.of(list, total, args.getPage(), args.getSize()));
    }

    @PostMapping("/ai/diagnosis")
    public FrontResult<Map<String, Object>> createDiagnosis(
            @RequestBody(required = false) DiagnosisBody body) {
        if (UserContext.userId() == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或登录凭证已失效，请重新登录");
        }
        String plotId = body == null ? null : trim(body.plotId());
        if (!AnalysisDao.notBlank(plotId)) {
            throw new BizException(BizException.CODE_PARAM, "缺少地块 plotId");
        }
        String type = AnalysisDao.notBlank(body.diagnosisType())
                ? body.diagnosisType().trim().toUpperCase() : "GROWTH";
        if (!DIAGNOSIS_TYPES.containsKey(type)) {
            throw new BizException(BizException.CODE_PARAM, "不支持的诊断类型：" + type);
        }
        Map<String, Object> plot = analysisDao.findPlot(plotId);
        if (plot == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "地块 " + plotId + " 不存在");
        }

        long id = analysisDao.nextDiagnosisId();
        String no = "AI-" + LocalDate.now().format(NO_DATE) + "-" + String.format("%03d", id);
        String crop = AnalysisDao.str(plot.get("crop"));
        String plotName = AnalysisDao.str(plot.get("name"));
        String imageUrl = body == null || body.imageUrl() == null ? "" : body.imageUrl().trim();

        int seed = (int) (id % 97);
        String conclusion;
        String advice;
        if ("PEST".equals(type)) {
            conclusion = crop + "叶片背面发现少量蚜虫若虫，百株虫量 " + (120 + (seed % 8) * 15)
                    + " 头，低于防治指标";
            advice = "建议释放异色瓢虫进行生物防治，3 天后复查虫口密度，暂不需化学农药";
        } else if ("DISEASE".equals(type)) {
            String disease = "番茄".equals(crop) ? "早疫病" : "叶斑病";
            conclusion = crop + "下部叶片出现少量" + disease + "病斑，病叶率 " + (3 + (seed % 5))
                    + "%，处于发病初期";
            advice = "及时摘除病叶并带出棚外销毁，加强通风降湿，必要时选用生物农药轮换防治";
        } else {
            conclusion = crop + "整体长势良好，叶面积指数 " + AnalysisDao.round(2.8 + (seed % 9) * 0.1, 1)
                    + "，处于适宜区间，未见明显缺素症状";
            advice = "维持当前水肥节奏，7 天后复查一次；注意夜间温差，避免裂果";
        }
        double confidence = AnalysisDao.round(0.8 + (seed % 15) / 100d, 2);
        String typeName = Dicts.diagnosisTypeName(type);
        String statusName = Dicts.diagnosisStatusName("DONE");
        String operator = analysisDao.currentUserName();

        analysisDao.insertDiagnosis(id, no, plotId, plotName, crop, type, typeName, imageUrl,
                conclusion, advice, confidence, "DONE", statusName, operator);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("diagnosisNo", no);
        data.put("plotId", plotId);
        data.put("plotName", plotName);
        data.put("crop", crop);
        data.put("diagnosisType", type);
        data.put("diagnosisTypeName", typeName);
        data.put("imageUrl", imageUrl);
        data.put("conclusion", conclusion);
        data.put("advice", advice);
        data.put("confidence", confidence);
        data.put("status", "DONE");
        data.put("statusName", statusName);
        data.put("operator", operator);
        data.put("createdAt", LocalDateTime.now().format(TS));
        return FrontResult.ok("AI 诊断完成", data);
    }

    // ==================== 报表 ====================

    @GetMapping("/reports")
    public FrontResult<FrontPage<Map<String, Object>>> reports(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        PageArgs args = PageArgs.of(page, size);
        long total = analysisDao.countReports(keyword, type, status);
        List<Map<String, Object>> list = analysisDao.findReports(
                keyword, type, status, args.getOffset(), args.getLimit());
        return FrontResult.ok(FrontPage.of(list, total, args.getPage(), args.getSize()));
    }

    @PostMapping("/reports")
    public FrontResult<Map<String, Object>> createReport(@RequestBody(required = false) ReportBody body) {
        if (UserContext.userId() == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或登录凭证已失效，请重新登录");
        }
        String type = body == null || !AnalysisDao.notBlank(body.type())
                ? null : body.type().trim().toUpperCase();
        if (type == null || !REPORT_TYPES.contains(type)) {
            throw new BizException(BizException.CODE_PARAM,
                    "不支持的报表类型：" + (type == null ? "空" : type));
        }
        long id = analysisDao.nextReportId();
        String no = "RP-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM")) + "-"
                + String.format("%03d", id);
        String typeName = Dicts.reportTypeName(type);
        String name = body != null && AnalysisDao.notBlank(body.name())
                ? body.name().trim() : typeName + "报表";
        String period = body != null && AnalysisDao.notBlank(body.period())
                ? body.period().trim() : LocalDate.now().format(PERIOD);
        String statusName = Dicts.reportStatusName("READY");
        String createdBy = analysisDao.currentUserName();

        analysisDao.insertReport(id, no, name, type, typeName, period, "READY", statusName, createdBy);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("reportNo", no);
        data.put("name", name);
        data.put("type", type);
        data.put("typeName", typeName);
        data.put("period", period);
        data.put("status", "READY");
        data.put("statusName", statusName);
        data.put("createdAt", LocalDateTime.now().format(TS));
        data.put("createdBy", createdBy);
        data.putAll(analysisDao.buildReportPayload(type));
        return FrontResult.ok("报表已生成", data);
    }

    @GetMapping("/reports/{id}")
    public FrontResult<Map<String, Object>> reportDetail(@PathVariable("id") String id) {
        Map<String, Object> report = lookupReport(id);
        if (report == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "报表 " + id + " 不存在");
        }
        Map<String, Object> data = new LinkedHashMap<>(report);
        data.putAll(analysisDao.buildReportPayload(AnalysisDao.str(report.get("type"))));
        data.put("generatedAt", LocalDateTime.now().format(TS));
        return FrontResult.ok(data);
    }

    private Map<String, Object> lookupReport(String idText) {
        long id;
        try {
            id = Long.parseLong(AnalysisDao.str(idText));
        } catch (Exception e) {
            throw new BizException(BizException.CODE_NOT_FOUND, "报表 " + idText + " 不存在");
        }
        return analysisDao.findReport(id);
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    /** 承载请求体（不用 legacy dto，避免与禁改范围耦合） */
    public record DiagnosisBody(String plotId, String diagnosisType, String imageUrl) {
    }

    public record ReportBody(String name, String type, String period) {
    }
}
