package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.NoUtil;
import com.cqgc.samp.common.PermissionChecker;
import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.dto.DiagnoseRequest;
import com.cqgc.samp.dto.DiagnoseVO;
import com.cqgc.samp.dto.ReportVO;
import com.cqgc.samp.entity.AnlDiagnosis;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.TrcBatch;
import com.cqgc.samp.mapper.AlarmOrderMapper;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.mapper.SupMapper;
import com.cqgc.samp.mapper.TraceMapper;
import com.cqgc.samp.service.AnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 数据分析服务实现。
 * 注意：API-21 的「AI 识别」为关键词规则匹配 + 置信度打分，不调用任何视觉模型；
 * API-22 的导出为服务端实时查询组装的表格数据（format=csv 时另出 CSV 文本）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisServiceImpl implements AnalysisService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DAY_CODE = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 病名 → 关键词、等级、处置建议。规则表仅覆盖课程演示常见病虫害。 */
    private static final List<Rule> RULES = Arrays.asList(
            new Rule("BLIGHT", "晚疫病", "HIGH",
                    Arrays.asList("叶斑", "褐斑", "水渍状", "边缘发黑", "枯萎", "发霉", "腐烂"),
                    "立即清除病株并带出棚外销毁；使用代森锰锌或烯酰吗啉交替喷雾，间隔 7 天；"
                            + "降低棚内湿度至 85% 以下，避免叶面长时间结露。"),
            new Rule("POWDERY", "白粉病", "MEDIUM",
                    Arrays.asList("白粉", "白色粉状", "叶面发白", "粉层", "卷叶"),
                    "喷施醚菌酯或粉锈宁，7-10 天一次连喷 2 次；加强通风，适当增施磷钾肥。"),
            new Rule("APHID", "蚜虫", "MEDIUM",
                    Arrays.asList("蚜虫", "小虫", "蜜露", "粘手", "聚集", "嫩梢卷曲"),
                    "悬挂黄色粘虫板诱杀；喷施吡虫啉或啶虫脒，注意安全间隔期不少于 7 天。"),
            new Rule("SPIDER", "红蜘蛛", "HIGH",
                    Arrays.asList("红蜘蛛", "螨", "蛛网", "叶背发黄", "失绿", "细小斑点"),
                    "喷施阿维菌素或哒螨灵，重点喷叶背；清除棚边杂草，保持适度湿度抑制螨类繁殖。"),
            new Rule("DEFICIENCY", "缺素症", "LOW",
                    Arrays.asList("黄化", "叶脉绿", "叶片发黄", "生长缓慢", "缺镁", "缺铁"),
                    "叶面喷施含镁/铁微量元素水溶肥 2-3 次，同时检测土壤 pH 与 EC，调整施肥配方。")
    );

    private static final Rule FALLBACK = new Rule("UNKNOWN", "未识别", "LOW", new ArrayList<>(),
            "症状描述未命中已知病害特征，建议补充清晰叶部照片或联系农技员现场诊断；"
                    + "期间加强通风、控制浇水，避免病情扩散。");

    private final AlarmOrderMapper alarmOrderMapper;
    private final FarmPlotMapper plotMapper;
    private final TraceMapper traceMapper;
    private final SupMapper supMapper;
    private final PermissionChecker permissionChecker;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DiagnoseVO diagnose(DiagnoseRequest request) {
        permissionChecker.require("btn:analysis:diagnose");
        if (request.getPlotId() != null) {
            FarmPlot plot = plotMapper.findById(request.getPlotId());
            if (plot == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "地块不存在：" + request.getPlotId());
            }
        }
        Match match = match(request.getSymptom(), request.getCrop());

        AnlDiagnosis entity = new AnlDiagnosis();
        entity.setDiagnosisNo(nextDiagnosisNo());
        entity.setPlotId(request.getPlotId());
        entity.setCrop(request.getCrop());
        entity.setImageUrl(request.getImageUrl());
        entity.setSymptom(request.getSymptom());
        entity.setDiseaseCode(match.rule.code);
        entity.setDiseaseName(match.rule.name);
        entity.setConfidence(match.confidence);
        entity.setSuggestion(match.rule.suggestion);
        entity.setOperatorId(UserContext.userId());
        alarmOrderMapper.insertDiagnosis(entity);

        DiagnoseVO vo = new DiagnoseVO();
        vo.setDiagnosisNo(entity.getDiagnosisNo());
        vo.setDiseaseCode(match.rule.code);
        vo.setDiseaseName(match.rule.name);
        vo.setConfidence(match.confidence);
        vo.setSuggestion(match.rule.suggestion);
        vo.setLevel(match.rule.level);
        vo.setCreatedAt(LocalDateTime.now());
        return vo;
    }

    @Override
    public ReportVO export(String reportType, String startDate, String endDate) {
        permissionChecker.require("btn:analysis:report");
        String type = reportType == null || reportType.trim().isEmpty() ? "harvest" : reportType.trim();
        ReportVO vo = new ReportVO();
        vo.setReportType(type);
        vo.setGeneratedAt(LocalDateTime.now());
        switch (type) {
            case "harvest":
                vo.setColumns(Arrays.asList("批次号", "地块", "作物", "采收日期", "采收量(kg)", "等级", "状态"));
                vo.setRows(harvestRows(startDate, endDate));
                break;
            case "alarm":
                vo.setColumns(Arrays.asList("告警编号", "对象类型", "对象ID", "告警类型", "等级", "状态", "发生时间"));
                vo.setRows(alarmRows(startDate, endDate));
                break;
            case "supply":
                vo.setColumns(Arrays.asList("农资编号", "农资名称", "类别", "规格", "库存", "预警值", "单价(分)"));
                vo.setRows(supplyRows());
                break;
            case "inspect":
                vo.setColumns(Arrays.asList("报告号", "批次ID", "检测项目", "结论", "检测值", "标准", "检测日期"));
                vo.setRows(inspectRows(startDate, endDate));
                break;
            default:
                throw new BusinessException(ErrorCode.PARAM_INVALID,
                        "参数校验失败：reportType: 仅支持 harvest、alarm、supply、inspect");
        }
        vo.setTotal(vo.getRows().size());
        return vo;
    }

    private List<List<String>> harvestRows(String startDate, String endDate) {
        List<List<String>> rows = new ArrayList<>();
        Map<Long, String> plotNames = new LinkedHashMap<>();
        for (FarmPlot plot : plotMapper.listAll(null, null)) {
            plotNames.put(plot.getId(), plot.getPlotName());
        }
        for (TrcBatch batch : traceMapper.listAllBatches()) {
            if (!inRange(batch.getHarvestDate() == null ? null : batch.getHarvestDate().format(DATE), startDate, endDate)) {
                continue;
            }
            rows.add(Arrays.asList(batch.getBatchNo(), plotNames.get(batch.getPlotId()), batch.getCrop(),
                    batch.getHarvestDate() == null ? "" : batch.getHarvestDate().format(DATE),
                    batch.getQtyKg() == null ? "" : batch.getQtyKg().toPlainString(),
                    batch.getQualityGrade(), batch.getStatus()));
        }
        return rows;
    }

    private List<List<String>> alarmRows(String startDate, String endDate) {
        List<List<String>> rows = new ArrayList<>();
        alarmOrderMapper.listAlarmPage(null, null, null, 0, 100000).forEach(a -> {
            if (!inRange(a.getAlarmTime() == null ? null : a.getAlarmTime().format(DATE), startDate, endDate)) {
                return;
            }
            rows.add(Arrays.asList(a.getAlarmNo(), a.getTargetType(), String.valueOf(a.getTargetId()),
                    a.getAlarmType(), a.getLevel(), a.getStatus(),
                    a.getAlarmTime() == null ? "" : a.getAlarmTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
        });
        return rows;
    }

    private List<List<String>> supplyRows() {
        List<List<String>> rows = new ArrayList<>();
        supMapper.listItems().forEach(i -> rows.add(Arrays.asList(i.getItemCode(), i.getItemName(), i.getCategory(),
                i.getSpec() == null ? "" : i.getSpec(), i.getStockQty() == null ? "" : i.getStockQty().toPlainString(),
                i.getWarnQty() == null ? "" : i.getWarnQty().toPlainString(),
                i.getPriceFen() == null ? "" : String.valueOf(i.getPriceFen()))));
        return rows;
    }

    private List<List<String>> inspectRows(String startDate, String endDate) {
        List<List<String>> rows = new ArrayList<>();
        traceMapper.listAllInspects().forEach(i -> {
            if (!inRange(i.getInspectDate() == null ? null : i.getInspectDate().format(DATE), startDate, endDate)) {
                return;
            }
            rows.add(Arrays.asList(i.getReportNo(), String.valueOf(i.getBatchId()), i.getItem(), i.getResult(),
                    i.getValueText() == null ? "" : i.getValueText(), i.getStandard() == null ? "" : i.getStandard(),
                    i.getInspectDate() == null ? "" : i.getInspectDate().format(DATE)));
        });
        return rows;
    }

    private boolean inRange(String day, String startDate, String endDate) {
        if (day == null) {
            return startDate == null && endDate == null;
        }
        if (startDate != null && !startDate.trim().isEmpty() && day.compareTo(startDate.trim()) < 0) {
            return false;
        }
        if (endDate != null && !endDate.trim().isEmpty() && day.compareTo(endDate.trim()) > 0) {
            return false;
        }
        return true;
    }

    private String nextDiagnosisNo() {
        String day = LocalDateTime.now().format(DAY_CODE);
        for (int i = 1; i <= 9999; i++) {
            String no = "DG" + day + String.format("%03d", i);
            if (alarmOrderMapper.countDiagnosisByNo(no) == 0) {
                return no;
            }
        }
        throw new BusinessException(ErrorCode.SERVER_ERROR, "识别单号生成失败，当日序号已用尽");
    }

    private Match match(String symptom, String crop) {
        String text = symptom == null ? "" : symptom.toLowerCase(Locale.ROOT);
        Rule best = FALLBACK;
        int bestHits = 0;
        for (Rule rule : RULES) {
            int hits = 0;
            for (String keyword : rule.keywords) {
                if (text.contains(keyword.toLowerCase(Locale.ROOT))) {
                    hits++;
                }
            }
            if (hits > bestHits) {
                bestHits = hits;
                best = rule;
            }
        }
        if (bestHits == 0) {
            return new Match(FALLBACK, new BigDecimal("0.30"));
        }
        // 置信度 = 0.55 + 0.12*命中数，上限 0.92；命中越多越可信（规则打分，非模型输出）
        BigDecimal confidence = BigDecimal.valueOf(Math.min(0.92, 0.55 + 0.12 * bestHits))
                .setScale(2, RoundingMode.HALF_UP);
        return new Match(best, confidence);
    }

    private static final class Match {
        private final Rule rule;
        private final BigDecimal confidence;

        private Match(Rule rule, BigDecimal confidence) {
            this.rule = rule;
            this.confidence = confidence;
        }
    }

    private static final class Rule {
        private final String code;
        private final String name;
        private final String level;
        private final List<String> keywords;
        private final String suggestion;

        private Rule(String code, String name, String level, List<String> keywords, String suggestion) {
            this.code = code;
            this.name = name;
            this.level = level;
            this.keywords = keywords;
            this.suggestion = suggestion;
        }
    }
}
