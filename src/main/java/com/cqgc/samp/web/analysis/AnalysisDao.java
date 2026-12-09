package com.cqgc.samp.web.analysis;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.Rows;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据分析与 AI 模块的数据访问层。
 * 只读 bff_* 业务表，不碰 legacy 的 mapper。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AnalysisDao {

    private static final DateTimeFormatter MM_DD = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 诊断列表列：biz_id 即前端 id；时间统一在 SQL 里格式化成字符串（Rows 不做日期转换） */
    private static final String DIAG_COLS =
            "CAST(biz_id AS UNSIGNED) AS id, diagnosis_no, plot_id, plot_name, crop, diagnosis_type, "
          + "diagnosis_type_name, image_url, conclusion, advice, ROUND(confidence, 2) AS confidence, "
          + "status, status_name, operator, DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at";

    private static final String REPORT_COLS =
            "CAST(biz_id AS UNSIGNED) AS id, report_no, name, type, type_name, period, status, status_name, "
          + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at, created_by";

    private final JdbcTemplate jdbcTemplate;

    // ==================== AI 诊断 ====================

    public List<Map<String, Object>> findDiagnoses(String keyword, String plotId, String diagnosisType,
                                                   String status, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = diagWhere(keyword, plotId, diagnosisType, status, args);
        String sql = "SELECT " + DIAG_COLS + " FROM bff_ai_diagnosis" + where
                + " ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return Rows.toFrontList(jdbcTemplate.queryForList(sql, args.toArray()));
    }

    public long countDiagnoses(String keyword, String plotId, String diagnosisType, String status) {
        List<Object> args = new ArrayList<>();
        String where = diagWhere(keyword, plotId, diagnosisType, status, args);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COUNT(*) AS c FROM bff_ai_diagnosis" + where, args.toArray());
        return rows.isEmpty() ? 0L : (long) num(rows.get(0).get("c"));
    }

    private String diagWhere(String keyword, String plotId, String diagnosisType, String status,
                             List<Object> args) {
        StringBuilder sb = new StringBuilder();
        if (notBlank(keyword)) {
            sb.append(" WHERE (diagnosis_no LIKE ? OR plot_name LIKE ? OR crop LIKE ? OR conclusion LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        } else {
            sb.append(" WHERE 1=1");
        }
        if (notBlank(plotId)) {
            sb.append(" AND plot_id = ?");
            args.add(plotId.trim());
        }
        if (notBlank(diagnosisType)) {
            sb.append(" AND diagnosis_type = ?");
            args.add(diagnosisType.trim().toUpperCase());
        }
        if (notBlank(status)) {
            sb.append(" AND status = ?");
            args.add(status.trim().toUpperCase());
        }
        return sb.toString();
    }

    public Map<String, Object> findDiagnosis(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + DIAG_COLS + " FROM bff_ai_diagnosis WHERE biz_id = ? OR id = ? ORDER BY id LIMIT 1",
                String.valueOf(id), id);
        if (rows.isEmpty()) {
            return null;
        }
        return Rows.toFront(rows.get(0));
    }

    public long nextDiagnosisId() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COALESCE(MAX(id), 0) + 1 AS n FROM bff_ai_diagnosis");
        return rows.isEmpty() ? 1L : (long) num(rows.get(0).get("n"));
    }

    /** 取地块真实信息（不存在返回 null） */
    public Map<String, Object> findPlot(String plotCode) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT code, name, crop FROM bff_plot WHERE code = ? ORDER BY id LIMIT 1", plotCode);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertDiagnosis(long id, String no, String plotId, String plotName, String crop,
                                String type, String typeName, String imageUrl, String conclusion,
                                String advice, double confidence, String status, String statusName,
                                String operator) {
        jdbcTemplate.update(
                "INSERT INTO bff_ai_diagnosis (id, biz_id, diagnosis_no, plot_id, plot_name, crop, "
              + "diagnosis_type, diagnosis_type_name, image_url, conclusion, advice, confidence, "
              + "status, status_name, operator, created_at, create_time, update_time) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), NOW(), NOW())",
                id, String.valueOf(id), no, plotId, plotName, crop, type, typeName, imageUrl,
                conclusion, advice, BigDecimal.valueOf(confidence), status, statusName, operator);
    }

    // ==================== 报表 ====================

    public List<Map<String, Object>> findReports(String keyword, String type, String status,
                                                 int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = reportWhere(keyword, type, status, args);
        String sql = "SELECT " + REPORT_COLS + " FROM bff_report" + where
                + " ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return Rows.toFrontList(jdbcTemplate.queryForList(sql, args.toArray()));
    }

    public long countReports(String keyword, String type, String status) {
        List<Object> args = new ArrayList<>();
        String where = reportWhere(keyword, type, status, args);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COUNT(*) AS c FROM bff_report" + where, args.toArray());
        return rows.isEmpty() ? 0L : (long) num(rows.get(0).get("c"));
    }

    private String reportWhere(String keyword, String type, String status, List<Object> args) {
        StringBuilder sb = new StringBuilder();
        if (notBlank(keyword)) {
            sb.append(" WHERE (report_no LIKE ? OR name LIKE ? OR type_name LIKE ? OR created_by LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        } else {
            sb.append(" WHERE 1=1");
        }
        if (notBlank(type)) {
            sb.append(" AND type = ?");
            args.add(type.trim().toUpperCase());
        }
        if (notBlank(status)) {
            sb.append(" AND status = ?");
            args.add(status.trim().toUpperCase());
        }
        return sb.toString();
    }

    public Map<String, Object> findReport(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + REPORT_COLS + " FROM bff_report WHERE biz_id = ? OR id = ? ORDER BY id LIMIT 1",
                String.valueOf(id), id);
        return rows.isEmpty() ? null : Rows.toFront(rows.get(0));
    }

    public long nextReportId() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT COALESCE(MAX(id), 0) + 1 AS n FROM bff_report");
        return rows.isEmpty() ? 1L : (long) num(rows.get(0).get("n"));
    }

    public void insertReport(long id, String no, String name, String type, String typeName,
                             String period, String status, String statusName, String createdBy) {
        jdbcTemplate.update(
                "INSERT INTO bff_report (id, biz_id, report_no, name, type, type_name, period, status, "
              + "status_name, created_at, created_by, create_time, update_time) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), ?, NOW(), NOW())",
                id, String.valueOf(id), no, name, type, typeName, period, status, statusName, createdBy);
    }

    // ==================== 报表聚合（charts 三件套） ====================

    /**
     * 按报表 type 聚合出 {summary, charts:{trend, distribution, ranking}}。
     * 口径对齐 agri-web/src/mock/handlers/analysis.js 的 buildReportPayload，
     * 时间窗口锚定该口径下源表的最新业务日期（种子数据截至 2026-11-16，若强行锚定 NOW()
     * 会得到一条全 0 曲线，无法证伪聚合是否正确）。
     */
    public Map<String, Object> buildReportPayload(String type) {
        String t = type == null ? "" : type.trim().toUpperCase();
        if ("INPUT".equals(t)) {
            return inputPayload();
        }
        if ("ALARM".equals(t)) {
            return alarmPayload();
        }
        if ("TRACE".equals(t)) {
            return tracePayload();
        }
        if ("TRADE".equals(t)) {
            return tradePayload();
        }
        return yieldPayload();
    }

    /** YIELD 产量分析 */
    private Map<String, Object> yieldPayload() {
        Map<String, Object> row = one("SELECT COUNT(*) AS c, COALESCE(SUM(quantity_kg), 0) AS qty, "
                + "COALESCE(SUM(CASE WHEN status = 'QUALIFIED' THEN 1 ELSE 0 END), 0) AS ok, "
                + "COALESCE(AVG(unit_price), 0) AS price FROM bff_harvest_batch");
        double c = num(row.get("c"));
        double ok = num(row.get("ok"));

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalYieldKg", round(num(row.get("qty")), 1));
        summary.put("batchCount", (long) c);
        summary.put("qualifiedRate", c <= 0 ? 0d : round(ok / c * 100d, 1));
        summary.put("avgUnitPrice", round(num(row.get("price")), 2));

        List<Map<String, Object>> trend = buildTrend(query(
                "SELECT DATE_FORMAT(harvest_date, '%Y-%m-%d') AS d, SUM(quantity_kg) AS v "
              + "FROM bff_harvest_batch GROUP BY d"));
        List<Map<String, Object>> dist = series(query(
                "SELECT crop AS name, SUM(quantity_kg) AS value FROM bff_harvest_batch "
              + "WHERE crop IS NOT NULL AND crop <> '' GROUP BY crop ORDER BY value DESC"), 0);
        List<Map<String, Object>> rank = series(query(
                "SELECT plot_name AS name, SUM(quantity_kg) AS value FROM bff_harvest_batch "
              + "WHERE plot_name IS NOT NULL AND plot_name <> '' GROUP BY plot_name "
              + "ORDER BY value DESC LIMIT 8"), 0);
        return payload(summary, trend, dist, rank);
    }

    /** INPUT 投入品分析 */
    private Map<String, Object> inputPayload() {
        Map<String, Object> sup = one("SELECT COUNT(*) AS c, COALESCE(SUM(quantity * price), 0) AS val, "
                + "COALESCE(SUM(CASE WHEN status <> 'NORMAL' THEN 1 ELSE 0 END), 0) AS low "
                + "FROM bff_supply_item");
        Map<String, Object> plog = one("SELECT COUNT(*) AS c, COALESCE(AVG(safe_interval_days), 0) AS avgInt "
                + "FROM bff_pesticide_log");

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalValue", round(num(sup.get("val")), 2));
        summary.put("pesticideLogCount", (long) num(plog.get("c")));
        summary.put("lowStockCount", (long) num(sup.get("low")));
        summary.put("avgSafeInterval", round(num(plog.get("avgInt")), 1));

        List<Map<String, Object>> trend = buildTrend(query(
                "SELECT DATE_FORMAT(applied_at, '%Y-%m-%d') AS d, COUNT(*) AS v "
              + "FROM bff_pesticide_log GROUP BY d"));
        List<Map<String, Object>> dist = series(query(
                "SELECT category_name AS name, SUM(quantity * price) AS value FROM bff_supply_item "
              + "WHERE category_name IS NOT NULL AND category_name <> '' "
              + "GROUP BY category_name ORDER BY value DESC"), 0);
        List<Map<String, Object>> rank = series(query(
                "SELECT pesticide_name AS name, COUNT(*) AS value FROM bff_pesticide_log "
              + "WHERE pesticide_name IS NOT NULL AND pesticide_name <> '' "
              + "GROUP BY pesticide_name ORDER BY value DESC LIMIT 8"), 0);
        return payload(summary, trend, dist, rank);
    }

    /** ALARM 告警分析 */
    private Map<String, Object> alarmPayload() {
        Map<String, Object> row = one("SELECT COUNT(*) AS c, "
                + "COALESCE(SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pend, "
                + "COALESCE(SUM(CASE WHEN level = 'CRITICAL' THEN 1 ELSE 0 END), 0) AS crit, "
                + "COALESCE(SUM(CASE WHEN status = 'RESOLVED' THEN 1 ELSE 0 END), 0) AS res "
                + "FROM bff_alarm");
        double total = num(row.get("c"));

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", (long) total);
        summary.put("pendingCount", (long) num(row.get("pend")));
        summary.put("criticalCount", (long) num(row.get("crit")));
        summary.put("resolvedRate", total <= 0 ? 0d : round(num(row.get("res")) / total * 100d, 1));

        List<Map<String, Object>> trend = buildTrend(query(
                "SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS d, COUNT(*) AS v "
              + "FROM bff_alarm GROUP BY d"));
        List<Map<String, Object>> dist = series(query(
                "SELECT level_name AS name, COUNT(*) AS value FROM bff_alarm "
              + "WHERE level_name IS NOT NULL AND level_name <> '' GROUP BY level_name ORDER BY value DESC"), 0);
        List<Map<String, Object>> rank = series(query(
                "SELECT plot_name AS name, COUNT(*) AS value FROM bff_alarm "
              + "WHERE plot_name IS NOT NULL AND plot_name <> '' "
              + "GROUP BY plot_name ORDER BY value DESC LIMIT 8"), 0);
        return payload(summary, trend, dist, rank);
    }

    /** TRACE 溯源分析 */
    private Map<String, Object> tracePayload() {
        Map<String, Object> row = one("SELECT COUNT(*) AS c, "
                + "COALESCE(SUM(CASE WHEN printed = 1 THEN 1 ELSE 0 END), 0) AS pr, "
                + "COALESCE(SUM(scan_count), 0) AS sc, "
                + "COALESCE(SUM(CASE WHEN status = 'VOID' THEN 1 ELSE 0 END), 0) AS vd "
                + "FROM bff_trace_code");

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalCodes", (long) num(row.get("c")));
        summary.put("printedCount", (long) num(row.get("pr")));
        summary.put("totalScan", (long) num(row.get("sc")));
        summary.put("voidCount", (long) num(row.get("vd")));

        List<Map<String, Object>> trend = buildTrend(query(
                "SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS d, COUNT(*) AS v "
              + "FROM bff_trace_code GROUP BY d"));
        List<Map<String, Object>> dist = series(query(
                "SELECT status_name AS name, COUNT(*) AS value FROM bff_trace_code "
              + "WHERE status_name IS NOT NULL AND status_name <> '' "
              + "GROUP BY status_name ORDER BY value DESC"), 0);
        List<Map<String, Object>> rank = series(query(
                "SELECT crop AS name, COUNT(*) AS value FROM bff_trace_code "
              + "WHERE crop IS NOT NULL AND crop <> '' GROUP BY crop ORDER BY value DESC LIMIT 8"), 0);
        return payload(summary, trend, dist, rank);
    }

    /** TRADE 产销分析 */
    private Map<String, Object> tradePayload() {
        Map<String, Object> row = one("SELECT COUNT(*) AS c, COALESCE(SUM(total_amount), 0) AS total, "
                + "COALESCE(SUM(CASE WHEN status NOT IN ('PENDING', 'CANCELLED') THEN total_amount ELSE 0 END), 0) AS paid "
                + "FROM bff_order");
        double c = num(row.get("c"));
        double total = num(row.get("total"));

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("orderCount", (long) c);
        summary.put("totalAmount", round(total, 2));
        summary.put("paidAmount", round(num(row.get("paid")), 2));
        summary.put("avgOrderAmount", c <= 0 ? 0d : round(total / c, 2));

        List<Map<String, Object>> trend = buildTrend(query(
                "SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS d, SUM(total_amount) AS v "
              + "FROM bff_order GROUP BY d"));
        List<Map<String, Object>> dist = series(query(
                "SELECT status_name AS name, COUNT(*) AS value FROM bff_order "
              + "WHERE status_name IS NOT NULL AND status_name <> '' "
              + "GROUP BY status_name ORDER BY value DESC"), 0);
        List<Map<String, Object>> rank = series(query(
                "SELECT customer_name AS name, SUM(total_amount) AS value FROM bff_order "
              + "WHERE customer_name IS NOT NULL AND customer_name <> '' "
              + "GROUP BY customer_name ORDER BY value DESC LIMIT 8"), 0);
        return payload(summary, trend, dist, rank);
    }

    private Map<String, Object> payload(Map<String, Object> summary, List<Map<String, Object>> trend,
                                        List<Map<String, Object>> distribution,
                                        List<Map<String, Object>> ranking) {
        Map<String, Object> charts = new LinkedHashMap<>();
        charts.put("trend", trend);
        charts.put("distribution", distribution);
        charts.put("ranking", ranking);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("summary", summary);
        data.put("charts", charts);
        return data;
    }

    /** 按「MM-dd」标签补齐 7 个时间桶，锚点为源数据最新日期 */
    private List<Map<String, Object>> buildTrend(List<Map<String, Object>> rows) {
        Map<String, Double> byDate = new HashMap<>();
        LocalDate end = null;
        for (Map<String, Object> r : rows) {
            String d = str(r.get("d"));
            if (d.length() < 10) {
                continue;
            }
            String day = d.substring(0, 10);
            byDate.put(day, num(r.get("v")));
            LocalDate ld = LocalDate.parse(day, DATE);
            if (end == null || ld.isAfter(end)) {
                end = ld;
            }
        }
        if (end == null) {
            end = LocalDate.now();
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = end.minusDays(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", d.format(MM_DD));
            item.put("value", valueOut(byDate.getOrDefault(d.format(DATE), 0d)));
            list.add(item);
        }
        return list;
    }

    /** {name, value} 序列，value 四舍五入 2 位 */
    private List<Map<String, Object>> series(List<Map<String, Object>> rows, int ignore) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", str(r.get("name")));
            item.put("value", valueOut(round(num(r.get("value")), 2)));
            list.add(item);
        }
        return list;
    }

    private List<Map<String, Object>> query(String sql, Object... args) {
        return jdbcTemplate.queryForList(sql, args);
    }

    private Map<String, Object> one(String sql, Object... args) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, args);
        return rows.isEmpty() ? new HashMap<String, Object>() : rows.get(0);
    }

    // ==================== 当前用户 ====================

    /** 当前登录人真实姓名（mock 的 user.name），取不到退回 username */
    public String currentUserName() {
        String username = UserContext.username();
        if (notBlank(username)) {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT name FROM bff_user WHERE username = ? ORDER BY id LIMIT 1", username);
            if (!rows.isEmpty()) {
                String name = str(rows.get(0).get("name"));
                if (notBlank(name)) {
                    return name;
                }
            }
        }
        return notBlank(username) ? username : "系统";
    }

    // ==================== 工具 ====================

    static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    static double num(Object o) {
        if (o == null) {
            return 0d;
        }
        if (o instanceof BigDecimal) {
            return ((BigDecimal) o).doubleValue();
        }
        if (o instanceof Number) {
            return ((Number) o).doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(o).trim());
        } catch (Exception e) {
            return 0d;
        }
    }

    static double round(double v, int scale) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return 0d;
        }
        double p = Math.pow(10, scale);
        return Math.round(v * p) / p;
    }

    /** 整数值输出成整型，避免前端图表出现 3.0 / 13777.0 之类的噪音 */
    static Object valueOut(double v) {
        double r = round(v, 2);
        if (Math.abs(r - Math.rint(r)) < 1e-9 && Math.abs(r) < 1e15) {
            return (long) Math.rint(r);
        }
        return r;
    }
}
