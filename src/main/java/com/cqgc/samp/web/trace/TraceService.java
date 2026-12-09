package com.cqgc.samp.web.trace;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.PageArgs;
import com.cqgc.samp.web.supply.FrontRows;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 质量安全溯源业务编排：溯源码、检测报告、公开溯源档案。
 *
 * <p>输出字段名与前端 mock（agri-web/src/mock/handlers/trace.js）逐字对齐。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TraceService {

    /** 溯源码有效期（默认 180 天，可用请求里的 expireDays 覆盖）。 */
    private static final int DEFAULT_VALID_DAYS = 180;
    /** 单次批量生成上限。 */
    private static final int MAX_BATCH_COUNT = 100;

    /** 公开档案里的生产企业信息（示范数据，库中无对应配置表）。 */
    private static final Map<String, Object> COMPANY = company();

    private static final ObjectMapper JSON = new ObjectMapper();

    private final TraceDao traceDao;

    // ============================================================ 溯源码

    public Map<String, Object> codePage(Integer page, Integer size, String keyword, String status,
                                        String batchId, String batchNo, String printed) {
        PageArgs args = PageArgs.of(page, size);
        long total = traceDao.countCodes(keyword, status, batchId, batchNo, printed);
        List<Map<String, Object>> rows = total == 0
                ? new ArrayList<>()
                : traceDao.listCodes(keyword, status, batchId, batchNo, printed, args.getOffset(), args.getLimit());
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            list.add(codeRow(row));
        }
        return pageResult(list, total, args);
    }

    /** 批量生成溯源码。码规则：AG + yyyyMMdd(8) + 7 位流水 = AG 后 15 位数字。 */
    public Map<String, Object> generateCodes(Map<String, Object> body) {
        String batchKey = firstString(body, "batchId", "batchNo");
        if (batchKey.isEmpty()) {
            throw BizException.param("缺少采收批次 batchId 或 batchNo");
        }
        Map<String, Object> batch = traceDao.findBatch(batchKey);
        if (batch == null) {
            throw BizException.notFound("采收批次 " + batchKey);
        }
        long batchId = num(Rows(batch, "id"), 0L);
        String batchNo = FrontRows.text(Rows(batch, "batch_no"));
        int count = intOrDefault(body.get("count"), 1);
        if (count < 1 || count > MAX_BATCH_COUNT) {
            throw BizException.param("单次生成数量需在 1~100 之间");
        }
        int expireDays = intOrDefault(body.get("expireDays"), DEFAULT_VALID_DAYS);
        if (expireDays <= 0) {
            expireDays = DEFAULT_VALID_DAYS;
        }
        LocalDate harvestDate = FrontRows.parseDateTime(FrontRows.text(Rows(batch, "harvest_date")))
                == null ? LocalDate.now()
                : FrontRows.parseDateTime(FrontRows.text(Rows(batch, "harvest_date"))).toLocalDate();
        String crop = FrontRows.text(Rows(batch, "crop"));
        String plotName = FrontRows.text(Rows(batch, "plot_name"));
        String dayPart = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String createdAt = LocalDateTime.now().format(FrontRows.DATETIME_FMT);
        String expireAt = harvestDate.plusDays(expireDays).atStartOfDay().format(FrontRows.DATETIME_FMT);

        long base = traceDao.nextCodeBizId();
        List<Map<String, Object>> codes = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            long bizId = base + i;
            String code = "AG" + dayPart + String.format("%07d", bizId);
            traceDao.insertCode(bizId, code, batchId, batchNo, crop, plotName, createdAt, expireAt);
            Map<String, Object> saved = traceDao.findCode(code);
            codes.add(codeRow(saved == null ? emptyCode(bizId, code, batchId, batchNo, crop, plotName,
                    createdAt, expireAt) : saved));
        }
        traceDao.addTraceCodeCount(batchId, count);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("batchNo", batchNo);
        data.put("count", count);
        data.put("codes", codes);
        return data;
    }

    /** 按批次号取该批次全部溯源码。 */
    public Map<String, Object> codesOfBatch(String batchNo) {
        Map<String, Object> batch = traceDao.findBatchByNo(batchNo);
        if (batch == null) {
            throw BizException.notFound("采收批次 " + batchNo);
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : traceDao.listCodesByBatchNo(batchNo)) {
            list.add(codeRow(row));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("batchNo", batchNo);
        data.put("total", list.size());
        data.put("list", list);
        return data;
    }

    private Map<String, Object> codeRow(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", FrontRows.idOf(Rows(row, "biz_id")));
        out.put("code", FrontRows.text(Rows(row, "code")));
        out.put("batchId", numOrNull(Rows(row, "batch_id")));
        out.put("batchNo", FrontRows.text(Rows(row, "batch_no")));
        out.put("crop", FrontRows.text(Rows(row, "crop")));
        out.put("plotName", FrontRows.text(Rows(row, "plot_name")));
        out.put("status", FrontRows.text(Rows(row, "status")));
        out.put("statusName", FrontRows.text(Rows(row, "status_name")));
        out.put("scanCount", numOrZero(Rows(row, "scan_count")));
        out.put("printed", FrontRows.bool(Rows(row, "printed")));
        out.put("createdAt", FrontRows.dateTime(Rows(row, "created_at")));
        out.put("expireAt", FrontRows.dateTime(Rows(row, "expire_at")));
        return out;
    }

    private Map<String, Object> emptyCode(long bizId, String code, long batchId, String batchNo,
                                         String crop, String plotName, String createdAt, String expireAt) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", bizId);
        out.put("code", code);
        out.put("batchId", batchId);
        out.put("batchNo", batchNo);
        out.put("crop", crop);
        out.put("plotName", plotName);
        out.put("status", "ACTIVE");
        out.put("statusName", "有效");
        out.put("scanCount", 0);
        out.put("printed", Boolean.FALSE);
        out.put("createdAt", createdAt);
        out.put("expireAt", expireAt);
        return out;
    }

    // ============================================================ 公开溯源档案

    /** 扫码公开查询：不校验登录，命中即累加一次扫码。 */
    public Map<String, Object> publicTrace(String code) {
        String key = code == null ? "" : code.trim();
        Map<String, Object> row = traceDao.findCode(key);
        if (row == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "溯源码不存在，请核对包装上的 12 位编码");
        }
        String status = FrontRows.text(Rows(row, "status"));
        if ("VOID".equalsIgnoreCase(status)) {
            throw new BizException(40901, "该溯源码已作废，如有疑问请联系生产企业");
        }
        long id = num(Rows(row, "id"), 0L);
        traceDao.increaseScanCount(id);
        Map<String, Object> fresh = traceDao.findCode(key);
        if (fresh != null) {
            row = fresh;
        }
        Map<String, Object> batch = numOrNull(Rows(row, "batch_id")) == null
                ? traceDao.findBatchByNo(FrontRows.text(Rows(row, "batch_no")))
                : traceDao.findBatch(String.valueOf(num(Rows(row, "batch_id"), 0L)));
        if (batch == null) {
            batch = traceDao.findBatchByNo(FrontRows.text(Rows(row, "batch_no")));
        }
        String plotId = batch == null ? "" : FrontRows.text(Rows(batch, "plot_id"));
        Map<String, Object> plot = plotId.isEmpty() ? null : traceDao.findPlotByPlotId(plotId);
        String batchNo = FrontRows.text(Rows(row, "batch_no"));
        List<Map<String, Object>> inspectionRows = traceDao.listInspectionsByBatchNo(batchNo);
        List<Map<String, Object>> pesticides = plot == null
                ? new ArrayList<>()
                : traceDao.listRecentPesticides(plotId, 3);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("traceCode", FrontRows.text(Rows(row, "code")));
        data.put("status", status);
        data.put("statusName", FrontRows.text(Rows(row, "status_name")));
        data.put("scanCount", numOrZero(Rows(row, "scan_count")));
        data.put("createdAt", FrontRows.dateTime(Rows(row, "created_at")));
        data.put("expireAt", FrontRows.dateTime(Rows(row, "expire_at")));
        data.put("company", COMPANY);
        data.put("batch", batch == null ? null : batchBrief(batch));
        data.put("plot", plot == null ? null : plotBrief(plot));
        List<Map<String, Object>> inspections = new ArrayList<>();
        for (Map<String, Object> item : inspectionRows) {
            inspections.add(inspectionRow(item));
        }
        data.put("inspections", inspections);
        List<Map<String, Object>> pesticideRows = new ArrayList<>();
        for (Map<String, Object> item : pesticides) {
            pesticideRows.add(pesticideBrief(item));
        }
        data.put("pesticides", pesticideRows);
        data.put("timeline", timeline(row, batch, plot, inspections, pesticideRows));
        return data;
    }

    private Map<String, Object> batchBrief(Map<String, Object> batch) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("batchNo", FrontRows.text(Rows(batch, "batch_no")));
        out.put("crop", FrontRows.text(Rows(batch, "crop")));
        out.put("variety", FrontRows.text(Rows(batch, "variety")));
        out.put("harvestDate", FrontRows.date(Rows(batch, "harvest_date")));
        out.put("quantityKg", FrontRows.dec(Rows(batch, "quantity_kg")));
        out.put("grade", FrontRows.text(Rows(batch, "grade")));
        out.put("operator", FrontRows.text(Rows(batch, "operator")));
        return out;
    }

    private Map<String, Object> plotBrief(Map<String, Object> plot) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("plotId", FrontRows.idOf(Rows(plot, "biz_id")));
        out.put("plotName", FrontRows.text(Rows(plot, "name")));
        out.put("areaMu", FrontRows.dec(Rows(plot, "area_mu")));
        out.put("address", FrontRows.text(Rows(plot, "address")));
        out.put("soil", FrontRows.text(Rows(plot, "soil")));
        out.put("irrigation", FrontRows.text(Rows(plot, "irrigation")));
        out.put("manager", FrontRows.text(Rows(plot, "manager")));
        return out;
    }

    private Map<String, Object> pesticideBrief(Map<String, Object> log) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pesticideName", FrontRows.text(Rows(log, "pesticide_name")));
        out.put("dilution", FrontRows.text(Rows(log, "dilution")));
        out.put("safeIntervalDays", FrontRows.intOrNull(Rows(log, "safe_interval_days")));
        out.put("appliedAt", FrontRows.dateTime(Rows(log, "applied_at")));
        out.put("operator", FrontRows.text(Rows(log, "operator")));
        return out;
    }

    private List<Map<String, Object>> timeline(Map<String, Object> trace, Map<String, Object> batch,
                                               Map<String, Object> plot,
                                               List<Map<String, Object>> inspections,
                                               List<Map<String, Object>> pesticides) {
        List<Map<String, Object>> steps = new ArrayList<>();
        if (plot != null) {
            steps.add(step(FrontRows.dateTime(Rows(plot, "updated_at")), "地块建档",
                    FrontRows.text(Rows(plot, "name")) + "（" + FrontRows.dec(Rows(plot, "area_mu"))
                            + " 亩）完成数字化建档，种植" + FrontRows.text(Rows(plot, "crop"))
                            + FrontRows.text(Rows(plot, "variety"))));
        }
        for (int i = pesticides.size() - 1; i >= 0; i--) {
            Map<String, Object> item = pesticides.get(i);
            steps.add(step(FrontRows.text(item.get("appliedAt")), "规范用药",
                    FrontRows.text(item.get("pesticideName")) + " " + FrontRows.text(item.get("dilution"))
                            + "，安全间隔期 " + FrontRows.text(item.get("safeIntervalDays")) + " 天"));
        }
        for (Map<String, Object> item : inspections) {
            Object items = item.get("inspectItems");
            int size = items instanceof List ? ((List<?>) items).size() : 0;
            steps.add(step(FrontRows.text(item.get("inspectedAt")), "农残检测",
                    FrontRows.text(item.get("lab")) + " 抽检 " + size + " 项，结论："
                            + FrontRows.text(item.get("conclusionName"))));
        }
        if (batch != null) {
            steps.add(step(FrontRows.date(Rows(batch, "harvest_date")) + " 06:30:00", "采收分拣",
                    "采收 " + FrontRows.dec(Rows(batch, "quantity_kg")) + " 公斤，等级 "
                            + FrontRows.text(Rows(batch, "grade")) + "，全程冷链预冷"));
        }
        steps.add(step(FrontRows.dateTime(Rows(trace, "created_at")), "赋码上市",
                "生成溯源码 " + FrontRows.text(Rows(trace, "code")) + "，一物一码可查"));
        return steps;
    }

    private Map<String, Object> step(String time, String title, String description) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("time", time);
        out.put("title", title);
        out.put("description", description);
        return out;
    }

    // ============================================================ 检测报告

    public Map<String, Object> inspectionPage(Integer page, Integer size, String keyword, String conclusion,
                                              String batchId, String batchNo, String from, String to) {
        PageArgs args = PageArgs.of(page, size);
        long total = traceDao.countInspections(keyword, conclusion, batchId, batchNo, from, to);
        List<Map<String, Object>> rows = total == 0
                ? new ArrayList<>()
                : traceDao.listInspections(keyword, conclusion, batchId, batchNo, from, to,
                        args.getOffset(), args.getLimit());
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            list.add(inspectionRow(row));
        }
        return pageResult(list, total, args);
    }

    /** 登记检测报告：按明细逐项判定，全合格 PASS，否则 FAIL，并回写批次状态。 */
    public Map<String, Object> createInspection(Map<String, Object> body) {
        String batchKey = firstString(body, "batchId", "batchNo");
        if (batchKey.isEmpty()) {
            throw BizException.param("缺少采收批次 batchId 或 batchNo");
        }
        Map<String, Object> batch = traceDao.findBatch(batchKey);
        if (batch == null) {
            throw BizException.notFound("采收批次 " + batchKey);
        }
        Object raw = body.get("inspectItems");
        if (!(raw instanceof List) || ((List<?>) raw).isEmpty()) {
            throw BizException.param("检测项目不能为空");
        }
        List<Map<String, Object>> items = new ArrayList<>();
        boolean allPassed = true;
        for (Object element : (List<?>) raw) {
            if (!(element instanceof Map)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> source = (Map<String, Object>) element;
            String name = source.get("name") == null ? "未命名项目" : String.valueOf(source.get("name"));
            double value = doubleOf(source.get("value"), 0D);
            double limit = doubleOf(source.get("limit"), 0D);
            String unit = source.get("unit") == null ? "mg/kg" : String.valueOf(source.get("unit"));
            String result = value <= limit ? "合格" : "不合格";
            if (!"合格".equals(result)) {
                allPassed = false;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", name);
            item.put("value", value);
            item.put("limit", limit);
            item.put("unit", unit);
            item.put("result", result);
            items.add(item);
        }
        if (items.isEmpty()) {
            throw BizException.param("检测项目不能为空");
        }

        long batchId = num(Rows(batch, "id"), 0L);
        String batchNo = FrontRows.text(Rows(batch, "batch_no"));
        String crop = FrontRows.text(Rows(batch, "crop"));
        String conclusion = allPassed ? "PASS" : "FAIL";
        String conclusionName = allPassed ? "合格" : "不合格";
        long bizId = traceDao.nextInspectionBizId();
        String reportNo = "JC-2026-" + String.format("%03d", bizId);
        String sampleName = body.get("sampleName") == null || String.valueOf(body.get("sampleName")).trim().isEmpty()
                ? crop + "（" + batchNo + "）" : String.valueOf(body.get("sampleName")).trim();
        String sampleSource = body.get("sampleSource") == null || String.valueOf(body.get("sampleSource")).trim().isEmpty()
                ? FrontRows.text(Rows(batch, "plot_name")) : String.valueOf(body.get("sampleSource")).trim();
        String inspector = body.get("inspector") == null || String.valueOf(body.get("inspector")).trim().isEmpty()
                ? defaultUser() : String.valueOf(body.get("inspector")).trim();
        String lab = body.get("lab") == null || String.valueOf(body.get("lab")).trim().isEmpty()
                ? "南京市农产品质量检测中心" : String.valueOf(body.get("lab")).trim();
        String inspectedAt = body.get("inspectedAt") == null || String.valueOf(body.get("inspectedAt")).trim().isEmpty()
                ? LocalDateTime.now().format(FrontRows.DATETIME_FMT) : String.valueOf(body.get("inspectedAt")).trim();
        String reportUrl = body.get("reportUrl") == null ? "" : String.valueOf(body.get("reportUrl")).trim();

        String itemsJson;
        try {
            itemsJson = JSON.writeValueAsString(items);
        } catch (Exception e) {
            throw new BizException(BizException.CODE_SERVER, "检测项目序列化失败");
        }
        traceDao.insertInspection(bizId, reportNo, batchId, batchNo, sampleName, sampleSource, itemsJson,
                conclusion, conclusionName, inspector, lab, inspectedAt, reportUrl);
        traceDao.updateBatchStatus(batchId, allPassed ? "QUALIFIED" : "REJECTED",
                allPassed ? "检测合格" : "检测不合格");

        Map<String, Object> saved = traceDao.findInspection(String.valueOf(bizId));
        return inspectionRow(saved == null ? emptyInspection(bizId, reportNo, batchId, batchNo, sampleName,
                sampleSource, items, conclusion, conclusionName, inspector, lab, inspectedAt, reportUrl) : saved);
    }

    /** 检测报告详情（含 inspectItems 数组）。 */
    public Map<String, Object> inspectionDetail(String id) {
        Map<String, Object> row = traceDao.findInspection(id);
        if (row == null) {
            throw BizException.notFound("检测报告 " + id);
        }
        return inspectionRow(row);
    }

    private Map<String, Object> inspectionRow(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", FrontRows.idOf(Rows(row, "biz_id")));
        out.put("reportNo", FrontRows.text(Rows(row, "report_no")));
        out.put("batchId", numOrNull(Rows(row, "batch_id")));
        out.put("batchNo", FrontRows.text(Rows(row, "batch_no")));
        out.put("sampleName", FrontRows.text(Rows(row, "sample_name")));
        out.put("sampleSource", FrontRows.text(Rows(row, "sample_source")));
        out.put("inspectItems", itemsOf(row));
        out.put("conclusion", FrontRows.text(Rows(row, "conclusion")));
        out.put("conclusionName", FrontRows.text(Rows(row, "conclusion_name")));
        out.put("inspector", FrontRows.text(Rows(row, "inspector")));
        out.put("lab", FrontRows.text(Rows(row, "lab")));
        out.put("inspectedAt", FrontRows.dateTime(Rows(row, "inspected_at")));
        out.put("reportUrl", FrontRows.text(Rows(row, "report_url")));
        out.put("createdAt", FrontRows.dateTime(Rows(row, "created_at")));
        return out;
    }

    /** inspect_items_json 由 Rows.toFront 解析成 inspectItems；这里再兜一层，保证一定是数组。 */
    private List<Object> itemsOf(Map<String, Object> row) {
        Object value = Rows(row, "inspect_items_json");
        if (value instanceof List) {
            return new ArrayList<>((List<?>) value);
        }
        if (value instanceof String && !((String) value).trim().isEmpty()) {
            try {
                Object parsed = JSON.readValue((String) value, Object.class);
                if (parsed instanceof List) {
                    return new ArrayList<>((List<?>) parsed);
                }
            } catch (Exception e) {
                log.warn("inspect_items_json 解析失败：{}", e.getMessage());
            }
        }
        return new ArrayList<>();
    }

    private Map<String, Object> emptyInspection(long bizId, String reportNo, long batchId, String batchNo,
                                                String sampleName, String sampleSource,
                                                List<Map<String, Object>> items, String conclusion,
                                                String conclusionName, String inspector, String lab,
                                                String inspectedAt, String reportUrl) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", bizId);
        out.put("reportNo", reportNo);
        out.put("batchId", batchId);
        out.put("batchNo", batchNo);
        out.put("sampleName", sampleName);
        out.put("sampleSource", sampleSource);
        out.put("inspectItems", items);
        out.put("conclusion", conclusion);
        out.put("conclusionName", conclusionName);
        out.put("inspector", inspector);
        out.put("lab", lab);
        out.put("inspectedAt", FrontRows.dateTime(inspectedAt));
        out.put("reportUrl", reportUrl);
        out.put("createdAt", LocalDateTime.now().format(FrontRows.DATETIME_FMT));
        return out;
    }

    // ============================================================ 内部工具

    private Map<String, Object> pageResult(List<Map<String, Object>> list, long total, PageArgs args) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("page", args.getPage());
        data.put("size", args.getSize());
        data.put("total", total);
        data.put("list", list);
        return data;
    }

    /** 行取值（兼容 Rows 大小写不敏感）。 */
    private static Object Rows(Map<String, Object> row, String column) {
        return com.cqgc.samp.web.common.Rows.get(row, column);
    }

    private static String firstString(Map<String, Object> body, String... keys) {
        for (String key : keys) {
            Object value = body.get(key);
            if (value != null && !String.valueOf(value).trim().isEmpty()
                    && !"null".equals(String.valueOf(value).trim())) {
                return String.valueOf(value).trim();
            }
        }
        return "";
    }

    private static long num(Object value, long fallback) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value == null) {
            return fallback;
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static Object numOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static long numOrZero(Object value) {
        return num(value, 0L);
    }

    private static int intOrDefault(Object value, int fallback) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double doubleOf(Object value, double fallback) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String defaultUser() {
        String name = UserContext.username();
        return name == null || name.isEmpty() ? "管理员" : name;
    }

    private static Map<String, Object> company() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("name", "江苏绿谷现代农业发展有限公司");
        out.put("creditCode", "91320115MA1X8K2R3T");
        out.put("contact", "400-025-6688");
        out.put("address", "江苏省南京市江宁区谷里街道现代农业示范园");
        out.put("certification", "绿色食品认证 · 编号 GF320115260011");
        return out;
    }
}
