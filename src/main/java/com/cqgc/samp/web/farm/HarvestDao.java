package com.cqgc.samp.web.farm;

import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.Rows;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * harvest（采收批次）数据访问，表 bff_harvest_batch。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class HarvestDao {

    private static final String COLUMNS = " biz_id, batch_no, plot_id, plot_name, crop, variety, harvest_date,"
            + " quantity_kg, grade, unit_price, operator, status, status_name, trace_code_count, remark, created_at ";

    private final JdbcTemplate jdbcTemplate;

    public long count(FrontSql filter) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_harvest_batch" + filter.where(), Long.class, filter.args().toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> list(FrontSql filter, int limit, int offset) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + COLUMNS + " FROM bff_harvest_batch" + filter.where()
                        + " ORDER BY harvest_date DESC, id ASC LIMIT ? OFFSET ?",
                filter.argsWithPaging(limit, offset));
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            out.add(toFront(row));
        }
        return out;
    }

    public Map<String, Object> findByBizId(String bizId) {
        if (bizId == null || bizId.isBlank()) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + COLUMNS + " FROM bff_harvest_batch WHERE biz_id = ? LIMIT 1", bizId.trim());
        return rows.isEmpty() ? null : toFront(rows.get(0));
    }

    public boolean existsBatchNo(String batchNo) {
        if (batchNo == null || batchNo.isBlank()) {
            return false;
        }
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_harvest_batch WHERE batch_no = ?", Long.class, batchNo.trim());
        return count != null && count > 0;
    }

    public void insert(Map<String, Object> batch) {
        jdbcTemplate.update("INSERT INTO bff_harvest_batch (biz_id, batch_no, plot_id, plot_name, crop, variety,"
                        + " harvest_date, quantity_kg, grade, unit_price, operator, status, status_name,"
                        + " trace_code_count, remark, created_at)"
                        + " VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                batch.get("bizId"), batch.get("batchNo"), batch.get("plotId"), batch.get("plotName"),
                batch.get("crop"), batch.get("variety"), batch.get("harvestDate"), batch.get("quantityKg"),
                batch.get("grade"), batch.get("unitPrice"), batch.get("operator"), batch.get("status"),
                batch.get("statusName"), batch.get("traceCodeCount"), batch.get("remark"), batch.get("createdAt"));
    }

    public Map<String, Object> toFront(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", FrontFmt.longOf(Rows.get(row, "biz_id"), 0L));
        out.put("batchNo", FrontFmt.str(Rows.get(row, "batch_no")));
        out.put("plotId", FrontFmt.str(Rows.get(row, "plot_id")));
        out.put("plotName", FrontFmt.str(Rows.get(row, "plot_name")));
        out.put("crop", FrontFmt.str(Rows.get(row, "crop")));
        out.put("variety", FrontFmt.str(Rows.get(row, "variety")));
        out.put("harvestDate", FrontFmt.date(Rows.get(row, "harvest_date")));
        out.put("quantityKg", FrontFmt.num(Rows.get(row, "quantity_kg")));
        out.put("grade", FrontFmt.str(Rows.get(row, "grade")));
        out.put("unitPrice", FrontFmt.num(Rows.get(row, "unit_price")));
        out.put("operator", FrontFmt.str(Rows.get(row, "operator")));
        String status = FrontFmt.str(Rows.get(row, "status"));
        out.put("status", status);
        out.put("statusName", Dicts.harvestStatusName(status));
        out.put("traceCodeCount", FrontFmt.longOf(Rows.get(row, "trace_code_count"), 0L));
        out.put("remark", FrontFmt.str(Rows.get(row, "remark")));
        out.put("createdAt", FrontFmt.dateTime(Rows.get(row, "created_at")));
        return out;
    }
}
