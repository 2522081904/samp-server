package com.cqgc.samp.web.farm;

import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.Rows;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * farm（农事计划 / 工单 / 农事记录）数据访问。
 *
 * <p>全部读写走 bff_farm_plan / bff_work_order / bff_farm_record 三张真正的 MySQL 表，
 * 对外 id 一律使用 biz_id（内部自增 id 只在库内使用）。</p>
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class FarmDao {

    /** bff_farm_record 不在 20 张交付表内，由本模块幂等初始化。 */
    private static final String DDL_FARM_RECORD = """
            CREATE TABLE IF NOT EXISTS bff_farm_record (
              id BIGINT NOT NULL AUTO_INCREMENT COMMENT '内部自增主键',
              biz_id VARCHAR(64) NOT NULL COMMENT '前端业务主键',
              task_id BIGINT NOT NULL COMMENT '关联工单业务 id',
              task_no VARCHAR(64) DEFAULT NULL COMMENT '工单编号',
              plan_id BIGINT DEFAULT NULL COMMENT '关联计划业务 id',
              plan_no VARCHAR(64) DEFAULT NULL COMMENT '计划编号',
              plot_id VARCHAR(64) DEFAULT NULL COMMENT '地块编号',
              plot_name VARCHAR(64) DEFAULT NULL COMMENT '地块名称',
              crop VARCHAR(64) DEFAULT NULL COMMENT '作物',
              content VARCHAR(255) DEFAULT NULL COMMENT '打卡内容',
              photos_json TEXT COMMENT '现场照片文件名数组（JSON）',
              location VARCHAR(255) DEFAULT NULL COMMENT '打卡位置',
              operator VARCHAR(64) DEFAULT NULL COMMENT '打卡人',
              checked_at DATETIME DEFAULT NULL COMMENT '打卡时间',
              created_at DATETIME DEFAULT NULL COMMENT '创建时间',
              create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
              update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
              PRIMARY KEY (id),
              UNIQUE KEY uk_farm_record_biz (biz_id),
              KEY idx_farm_record_task (task_id),
              KEY idx_farm_record_plot (plot_id),
              KEY idx_farm_record_checked (checked_at)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='农事打卡记录（BFF 自建）'
            """;

    private static final String PLAN_COLUMNS = " biz_id, plan_no, title, plot_id, plot_name, crop, plan_date,"
            + " start_time, end_time, status, status_name, priority, owner, workers_json, remark,"
            + " created_at, updated_at ";

    private static final String TASK_COLUMNS = " biz_id, task_no, plan_id, plan_no, title, plot_id, plot_name, crop,"
            + " assignee, assignee_phone, status, status_name, planned_at, checkin_at, finished_at,"
            + " checkin_location, content, created_at ";

    private static final String RECORD_COLUMNS = " biz_id, task_id, task_no, plan_id, plan_no, plot_id, plot_name,"
            + " crop, content, photos_json, location, operator, checked_at, created_at ";

    private final JdbcTemplate jdbcTemplate;

    /** 首次使用前建表；重复启动不报错（CREATE TABLE IF NOT EXISTS）。 */
    @PostConstruct
    public void initSchema() {
        try {
            jdbcTemplate.execute(DDL_FARM_RECORD);
            log.info("[bff-farm] bff_farm_record 已就绪");
        } catch (DataAccessException e) {
            log.warn("[bff-farm] 初始化 bff_farm_record 失败: {}", e.getMessage());
        }
    }

    // ---------------------------------------------------------------- 地块

    public Map<String, Object> findPlot(String plotId) {
        if (plotId == null || plotId.isBlank()) {
            return null;
        }
        String key = plotId.trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, biz_id, code, name, crop, variety FROM bff_plot"
                        + " WHERE biz_id = ? OR code = ? LIMIT 1", key, key);
        if (rows.isEmpty()) {
            return null;
        }
        return rows.get(0);
    }

    // ---------------------------------------------------------------- 计划

    public long countPlans(FrontSql filter) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_farm_plan" + filter.where(), Long.class, filter.args().toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> listPlans(FrontSql filter, int limit, int offset) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + PLAN_COLUMNS + " FROM bff_farm_plan" + filter.where() + " ORDER BY id ASC LIMIT ? OFFSET ?",
                filter.argsWithPaging(limit, offset));
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            out.add(toPlan(row));
        }
        return out;
    }

    public Map<String, Object> findPlan(String bizId) {
        if (bizId == null || bizId.isBlank()) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + PLAN_COLUMNS + " FROM bff_farm_plan WHERE biz_id = ? LIMIT 1", bizId.trim());
        return rows.isEmpty() ? null : toPlan(rows.get(0));
    }

    public long nextId(String table) {
        String safeTable = switch (table) {
            case "bff_farm_plan", "bff_work_order", "bff_harvest_batch", "bff_farm_record" -> table;
            default -> throw new IllegalArgumentException("unsupported table: " + table);
        };
        Long next = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(biz_id AS UNSIGNED)), 0) + 1 FROM " + safeTable, Long.class);
        return next == null ? 1L : next;
    }

    public void insertPlan(Map<String, Object> plan) {
        jdbcTemplate.update("INSERT INTO bff_farm_plan (biz_id, plan_no, title, plot_id, plot_name, crop, plan_date,"
                        + " start_time, end_time, status, status_name, priority, owner, workers_json, remark,"
                        + " created_at, updated_at)"
                        + " VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                plan.get("bizId"), plan.get("planNo"), plan.get("title"), plan.get("plotId"), plan.get("plotName"),
                plan.get("crop"), plan.get("planDate"), plan.get("startTime"), plan.get("endTime"),
                plan.get("status"), plan.get("statusName"), plan.get("priority"), plan.get("owner"),
                plan.get("workersJson"), plan.get("remark"), plan.get("createdAt"), plan.get("updatedAt"));
    }

    public int markPlanDispatched(String bizId, String updatedAt) {
        return jdbcTemplate.update(
                "UPDATE bff_farm_plan SET status = 'DISPATCHED', status_name = ?, updated_at = ? WHERE biz_id = ?",
                Dicts.planStatusName("DISPATCHED"), updatedAt, bizId);
    }

    // ---------------------------------------------------------------- 工单

    public long countTasks(FrontSql filter) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_work_order" + filter.where(), Long.class, filter.args().toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> listTasks(FrontSql filter, int limit, int offset) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + TASK_COLUMNS + " FROM bff_work_order" + filter.where()
                        + " ORDER BY planned_at DESC, id ASC LIMIT ? OFFSET ?",
                filter.argsWithPaging(limit, offset));
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            out.add(toTask(row));
        }
        return out;
    }

    public Map<String, Object> findTask(String bizId) {
        if (bizId == null || bizId.isBlank()) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + TASK_COLUMNS + " FROM bff_work_order WHERE biz_id = ? LIMIT 1", bizId.trim());
        return rows.isEmpty() ? null : toTask(rows.get(0));
    }

    public void insertTask(Map<String, Object> task) {
        jdbcTemplate.update("INSERT INTO bff_work_order (biz_id, task_no, plan_id, plan_no, title, plot_id, plot_name,"
                        + " crop, assignee, assignee_phone, status, status_name, planned_at, checkin_at, finished_at,"
                        + " checkin_location, content, created_at)"
                        + " VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                task.get("bizId"), task.get("taskNo"), task.get("planId"), task.get("planNo"), task.get("title"),
                task.get("plotId"), task.get("plotName"), task.get("crop"), task.get("assignee"),
                task.get("assigneePhone"), task.get("status"), task.get("statusName"), task.get("plannedAt"),
                task.get("checkinAt"), task.get("finishedAt"), task.get("checkinLocation"), task.get("content"),
                task.get("createdAt"));
    }

    public int updateTaskStatus(String bizId, String status, String statusName, String finishedAt) {
        if (finishedAt == null) {
            return jdbcTemplate.update(
                    "UPDATE bff_work_order SET status = ?, status_name = ? WHERE biz_id = ?",
                    status, statusName, bizId);
        }
        return jdbcTemplate.update(
                "UPDATE bff_work_order SET status = ?, status_name = ?, finished_at = ? WHERE biz_id = ?",
                status, statusName, finishedAt, bizId);
    }

    public int updateTaskCheckin(String bizId, String statusName, String checkinAt, String checkinLocation) {
        return jdbcTemplate.update(
                "UPDATE bff_work_order SET status = 'DOING', status_name = ?, checkin_at = ?, checkin_location = ?"
                        + " WHERE biz_id = ?",
                statusName, checkinAt, checkinLocation, bizId);
    }

    // ---------------------------------------------------------------- 农事记录

    public long countRecords(FrontSql filter) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_farm_record" + filter.where(), Long.class, filter.args().toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> listRecords(FrontSql filter, int limit, int offset) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + RECORD_COLUMNS + " FROM bff_farm_record" + filter.where()
                        + " ORDER BY checked_at DESC, id ASC LIMIT ? OFFSET ?",
                filter.argsWithPaging(limit, offset));
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            out.add(toRecord(row));
        }
        return out;
    }

    public boolean existsRecordOnDay(long taskId, String day) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_farm_record WHERE task_id = ? AND DATE(checked_at) = ?",
                Long.class, taskId, day);
        return count != null && count > 0;
    }

    public void insertRecord(Map<String, Object> record) {
        jdbcTemplate.update("INSERT INTO bff_farm_record (biz_id, task_id, task_no, plan_id, plan_no, plot_id,"
                        + " plot_name, crop, content, photos_json, location, operator, checked_at, created_at)"
                        + " VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                record.get("bizId"), record.get("taskId"), record.get("taskNo"), record.get("planId"),
                record.get("planNo"), record.get("plotId"), record.get("plotName"), record.get("crop"),
                record.get("content"), record.get("photosJson"), record.get("location"), record.get("operator"),
                record.get("checkedAt"), record.get("createdAt"));
    }

    public Map<String, Object> findRecord(String bizId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + RECORD_COLUMNS + " FROM bff_farm_record WHERE biz_id = ? LIMIT 1", bizId);
        return rows.isEmpty() ? null : toRecord(rows.get(0));
    }

    // ---------------------------------------------------------------- 行 -> 前端契约

    private Map<String, Object> toPlan(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", FrontFmt.longOf(Rows.get(row, "biz_id"), 0L));
        out.put("planNo", FrontFmt.str(Rows.get(row, "plan_no")));
        out.put("title", FrontFmt.str(Rows.get(row, "title")));
        out.put("plotId", FrontFmt.str(Rows.get(row, "plot_id")));
        out.put("plotName", FrontFmt.str(Rows.get(row, "plot_name")));
        out.put("crop", FrontFmt.str(Rows.get(row, "crop")));
        out.put("planDate", FrontFmt.date(Rows.get(row, "plan_date")));
        out.put("startTime", FrontFmt.hhmm(Rows.get(row, "start_time")));
        out.put("endTime", FrontFmt.hhmm(Rows.get(row, "end_time")));
        String status = FrontFmt.str(Rows.get(row, "status"));
        out.put("status", status);
        out.put("statusName", Dicts.planStatusName(status));
        out.put("priority", FrontFmt.str(Rows.get(row, "priority")));
        out.put("owner", FrontFmt.str(Rows.get(row, "owner")));
        out.put("workers", FrontFmt.stringList(Rows.get(row, "workers_json")));
        out.put("remark", FrontFmt.str(Rows.get(row, "remark")));
        out.put("createdAt", FrontFmt.dateTime(Rows.get(row, "created_at")));
        out.put("updatedAt", FrontFmt.dateTime(Rows.get(row, "updated_at")));
        return out;
    }

    private Map<String, Object> toTask(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", FrontFmt.longOf(Rows.get(row, "biz_id"), 0L));
        out.put("taskNo", FrontFmt.str(Rows.get(row, "task_no")));
        out.put("planId", FrontFmt.longOf(Rows.get(row, "plan_id"), 0L));
        out.put("planNo", FrontFmt.str(Rows.get(row, "plan_no")));
        out.put("title", FrontFmt.str(Rows.get(row, "title")));
        out.put("plotId", FrontFmt.str(Rows.get(row, "plot_id")));
        out.put("plotName", FrontFmt.str(Rows.get(row, "plot_name")));
        out.put("crop", FrontFmt.str(Rows.get(row, "crop")));
        out.put("assignee", FrontFmt.str(Rows.get(row, "assignee")));
        out.put("assigneePhone", FrontFmt.str(Rows.get(row, "assignee_phone")));
        String status = FrontFmt.str(Rows.get(row, "status"));
        out.put("status", status);
        out.put("statusName", Dicts.taskStatusName(status));
        out.put("plannedAt", FrontFmt.dateTime(Rows.get(row, "planned_at")));
        out.put("checkinAt", FrontFmt.dateTime(Rows.get(row, "checkin_at")));
        out.put("finishedAt", FrontFmt.dateTime(Rows.get(row, "finished_at")));
        out.put("checkinLocation", FrontFmt.str(Rows.get(row, "checkin_location")));
        out.put("content", FrontFmt.str(Rows.get(row, "content")));
        out.put("createdAt", FrontFmt.dateTime(Rows.get(row, "created_at")));
        return out;
    }

    private Map<String, Object> toRecord(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", FrontFmt.longOf(Rows.get(row, "biz_id"), 0L));
        out.put("taskId", FrontFmt.longOf(Rows.get(row, "task_id"), 0L));
        out.put("taskNo", FrontFmt.str(Rows.get(row, "task_no")));
        out.put("planId", FrontFmt.longOf(Rows.get(row, "plan_id"), 0L));
        out.put("planNo", FrontFmt.str(Rows.get(row, "plan_no")));
        out.put("plotId", FrontFmt.str(Rows.get(row, "plot_id")));
        out.put("plotName", FrontFmt.str(Rows.get(row, "plot_name")));
        out.put("crop", FrontFmt.str(Rows.get(row, "crop")));
        out.put("content", FrontFmt.str(Rows.get(row, "content")));
        out.put("photos", FrontFmt.stringList(Rows.get(row, "photos_json")));
        out.put("location", FrontFmt.str(Rows.get(row, "location")));
        out.put("operator", FrontFmt.str(Rows.get(row, "operator")));
        out.put("checkedAt", FrontFmt.dateTime(Rows.get(row, "checked_at")));
        out.put("createdAt", FrontFmt.dateTime(Rows.get(row, "created_at")));
        return out;
    }
}
