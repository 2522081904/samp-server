package com.cqgc.samp.web.trace;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 质量安全溯源数据访问（bff_trace_code / bff_inspection / bff_harvest_batch / bff_plot / bff_pesticide_log）。
 *
 * <p>SQL 条件一律参数化；返回原始 snake_case 行，字段整理交给 TraceService。
 */
@Repository
@RequiredArgsConstructor
public class TraceDao {

    private final JdbcTemplate jdbcTemplate;

    // ------------------------------------------------------------ 溯源码

    /** 溯源码分页查询（不排序时按主键，与初始化数据顺序一致）。 */
    public List<Map<String, Object>> listCodes(String keyword, String status, String batchId,
                                               String batchNo, String printed, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = codeWhere(keyword, status, batchId, batchNo, printed, args);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(
                "SELECT * FROM bff_trace_code" + where + " ORDER BY id ASC LIMIT ? OFFSET ?", args.toArray());
    }

    public long countCodes(String keyword, String status, String batchId, String batchNo, String printed) {
        List<Object> args = new ArrayList<>();
        String where = codeWhere(keyword, status, batchId, batchNo, printed, args);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_trace_code" + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    private String codeWhere(String keyword, String status, String batchId, String batchNo,
                             String printed, List<Object> args) {
        StringBuilder sb = new StringBuilder(" WHERE 1 = 1");
        String kw = trim(keyword);
        if (!kw.isEmpty()) {
            String like = "%" + kw.toLowerCase() + "%";
            sb.append(" AND (LOWER(code) LIKE ? OR LOWER(IFNULL(batch_no,'')) LIKE ?")
              .append(" OR LOWER(IFNULL(crop,'')) LIKE ? OR LOWER(IFNULL(plot_name,'')) LIKE ?)");
            for (int i = 0; i < 4; i++) {
                args.add(like);
            }
        }
        String st = trim(status);
        if (!st.isEmpty()) {
            sb.append(" AND status = ?");
            args.add(st);
        }
        Long bid = parseLong(trim(batchId));
        if (bid != null) {
            sb.append(" AND batch_id = ?");
            args.add(bid);
        }
        String bno = trim(batchNo);
        if (!bno.isEmpty()) {
            sb.append(" AND batch_no = ?");
            args.add(bno);
        }
        String pr = trim(printed).toLowerCase();
        if ("true".equals(pr) || "1".equals(pr)) {
            sb.append(" AND printed = 1");
        } else if ("false".equals(pr) || "0".equals(pr)) {
            sb.append(" AND printed = 0");
        }
        return sb.toString();
    }

    /** 按码查（公开溯源入口）。 */
    public Map<String, Object> findCode(String code) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_trace_code WHERE code = ? LIMIT 1", code);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 扫码计数 +1（公开溯源页每次访问都记一次）。 */
    public int increaseScanCount(long id) {
        return jdbcTemplate.update("UPDATE bff_trace_code SET scan_count = scan_count + 1 WHERE id = ?", id);
    }

    /** 按批次号取该批次全部溯源码。 */
    public List<Map<String, Object>> listCodesByBatchNo(String batchNo) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM bff_trace_code WHERE batch_no = ? ORDER BY id ASC", batchNo);
    }

    /** 下一个溯源码业务号（biz_id 是字符串，取数值最大值）。 */
    public long nextCodeBizId() {
        Long max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(biz_id AS UNSIGNED)), 0) FROM bff_trace_code", Long.class);
        return max == null ? 0L : max;
    }

    /** 插入一条溯源码（biz_id 显式给定，保证批量生成的连续性）。 */
    public int insertCode(long bizId, String code, long batchId, String batchNo, String crop,
                          String plotName, String createdAt, String expireAt) {
        return jdbcTemplate.update(
                "INSERT INTO bff_trace_code (biz_id, code, batch_id, batch_no, crop, plot_name, status,"
                        + " status_name, scan_count, printed, created_at, expire_at)"
                        + " VALUES (?,?,?,?,?,?,'ACTIVE','有效',0,0,?,?)",
                String.valueOf(bizId), code, batchId, batchNo, crop, plotName, createdAt, expireAt);
    }

    // ------------------------------------------------------------ 采收批次

    /** 按 batch_no / biz_id / 数值 id 三种口径找采收批次（前端可能传任一）。 */
    public Map<String, Object> findBatch(String key) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_harvest_batch WHERE batch_no = ? OR biz_id = ?", key, key);
        if (!rows.isEmpty()) {
            return rows.get(0);
        }
        Long numeric = parseLong(key);
        if (numeric != null) {
            rows = jdbcTemplate.queryForList("SELECT * FROM bff_harvest_batch WHERE id = ?", numeric);
            return rows.isEmpty() ? null : rows.get(0);
        }
        return null;
    }

    /** 按批次号找采收批次。 */
    public Map<String, Object> findBatchByNo(String batchNo) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_harvest_batch WHERE batch_no = ? LIMIT 1", batchNo);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 生成溯源码后累加该批次的赋码数量。 */
    public int addTraceCodeCount(long batchId, int delta) {
        return jdbcTemplate.update(
                "UPDATE bff_harvest_batch SET trace_code_count = COALESCE(trace_code_count, 0) + ? WHERE id = ?",
                delta, batchId);
    }

    /** 检测登记后回写批次状态（QUALIFIED / REJECTED）。 */
    public int updateBatchStatus(long batchId, String status, String statusName) {
        return jdbcTemplate.update(
                "UPDATE bff_harvest_batch SET status = ?, status_name = ? WHERE id = ?",
                status, statusName, batchId);
    }

    // ------------------------------------------------------------ 检测报告

    public List<Map<String, Object>> listInspections(String keyword, String conclusion, String batchId,
                                                     String batchNo, String from, String to,
                                                     int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = inspectionWhere(keyword, conclusion, batchId, batchNo, from, to, args);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(
                "SELECT * FROM bff_inspection" + where + " ORDER BY inspected_at DESC, id ASC LIMIT ? OFFSET ?",
                args.toArray());
    }

    public long countInspections(String keyword, String conclusion, String batchId, String batchNo,
                                 String from, String to) {
        List<Object> args = new ArrayList<>();
        String where = inspectionWhere(keyword, conclusion, batchId, batchNo, from, to, args);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_inspection" + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    private String inspectionWhere(String keyword, String conclusion, String batchId, String batchNo,
                                   String from, String to, List<Object> args) {
        StringBuilder sb = new StringBuilder(" WHERE 1 = 1");
        String kw = trim(keyword);
        if (!kw.isEmpty()) {
            String like = "%" + kw.toLowerCase() + "%";
            sb.append(" AND (LOWER(IFNULL(report_no,'')) LIKE ? OR LOWER(IFNULL(batch_no,'')) LIKE ?")
              .append(" OR LOWER(IFNULL(sample_name,'')) LIKE ? OR LOWER(IFNULL(lab,'')) LIKE ?")
              .append(" OR LOWER(IFNULL(inspector,'')) LIKE ?)");
            for (int i = 0; i < 5; i++) {
                args.add(like);
            }
        }
        String con = trim(conclusion);
        if (!con.isEmpty()) {
            sb.append(" AND conclusion = ?");
            args.add(con);
        }
        Long bid = parseLong(trim(batchId));
        if (bid != null) {
            sb.append(" AND batch_id = ?");
            args.add(bid);
        }
        String bno = trim(batchNo);
        if (!bno.isEmpty()) {
            sb.append(" AND batch_no = ?");
            args.add(bno);
        }
        String f = trim(from);
        if (!f.isEmpty()) {
            sb.append(" AND inspected_at >= ?");
            args.add(f);
        }
        String t = trim(to);
        if (!t.isEmpty()) {
            sb.append(" AND inspected_at <= ?");
            args.add(t);
        }
        return sb.toString();
    }

    /** 按批次号取检测报告（公开溯源档案里的 inspections 段）。 */
    public List<Map<String, Object>> listInspectionsByBatchNo(String batchNo) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM bff_inspection WHERE batch_no = ? ORDER BY inspected_at ASC", batchNo);
    }

    /** 按业务号（前端 id）取检测报告，数值 id 也兼容。 */
    public Map<String, Object> findInspection(String key) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_inspection WHERE biz_id = ?", key);
        if (!rows.isEmpty()) {
            return rows.get(0);
        }
        Long numeric = parseLong(key);
        if (numeric != null) {
            rows = jdbcTemplate.queryForList("SELECT * FROM bff_inspection WHERE id = ?", numeric);
            return rows.isEmpty() ? null : rows.get(0);
        }
        return null;
    }

    public long nextInspectionBizId() {
        Long max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(biz_id AS UNSIGNED)), 0) FROM bff_inspection", Long.class);
        return (max == null ? 0L : max) + 1;
    }

    public int insertInspection(long bizId, String reportNo, long batchId, String batchNo, String sampleName,
                                String sampleSource, String itemsJson, String conclusion,
                                String conclusionName, String inspector, String lab,
                                String inspectedAt, String reportUrl) {
        return jdbcTemplate.update(
                "INSERT INTO bff_inspection (biz_id, report_no, batch_id, batch_no, sample_name, sample_source,"
                        + " inspect_items_json, conclusion, conclusion_name, inspector, lab, inspected_at,"
                        + " report_url, created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,NOW())",
                String.valueOf(bizId), reportNo, batchId, batchNo, sampleName, sampleSource, itemsJson,
                conclusion, conclusionName, inspector, lab, inspectedAt, reportUrl);
    }

    // ----------------------------------------------- 公开溯源用的关联数据

    /** 按地块业务号取地块。 */
    public Map<String, Object> findPlotByPlotId(String plotId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_plot WHERE biz_id = ? OR code = ? LIMIT 1", plotId, plotId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 该地块最近的几条用药记录（公开档案显示前 3 条）。 */
    public List<Map<String, Object>> listRecentPesticides(String plotId, int limit) {
        return jdbcTemplate.queryForList(
                "SELECT * FROM bff_pesticide_log WHERE plot_id = ? ORDER BY applied_at DESC LIMIT ?",
                plotId, limit);
    }

    private static Long parseLong(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
