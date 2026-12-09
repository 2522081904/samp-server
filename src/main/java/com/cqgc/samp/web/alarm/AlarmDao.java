package com.cqgc.samp.web.alarm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * alarm 模块数据访问（JdbcTemplate，与基座 {@code web/auth/AuthDao} 同风格）。
 *
 * <p><b>所有筛选与分页都在 SQL 里完成</b>：{@code bff_alarm} 现在 60 行，但契约要求
 * 「数据来自 MySQL」且 {@code total} 必须与筛选条件一致，因此统一用
 * 「同一个 {@link Cond} 条件对象分别拼 count 和 page 两条语句」的写法，
 * 避免把全表捞回内存再筛（那种写法一旦数据涨到几万行就会立刻拖垮接口）。
 *
 * <p>时间列一律 {@code DATE_FORMAT} 成 {@code yyyy-MM-dd HH:mm:ss} 再出库：
 * 驱动给的是 {@code java.sql.Timestamp}，直接交给 Jackson 会序列化成带 {@code T} 的 ISO 文本，
 * 与 spec.json 快照不一致；{@code handled_at} 为 NULL 时格式化成 NULL，由上层转空串。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AlarmDao {

    /** 列表/详情共用的列投影：时间列已格式化，顺序与 {@code AlarmService} 的取值无关（按列名取） */
    private static final String COLUMNS = " biz_id, alarm_no, level, level_name, type, type_name, content, "
            + " device_code, device_name, plot_id, plot_name, metric, trigger_value, threshold, unit, "
            + " status, status_name, "
            + " DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at, "
            + " handled_by, "
            + " DATE_FORMAT(handled_at, '%Y-%m-%d %H:%i:%s') AS handled_at, "
            + " handle_remark ";

    private final JdbcTemplate jdbcTemplate;

    // ------------------------------------------------------------------ 列表

    /** 按条件统计总数（与 {@link #findAlarms} 共用同一份条件，保证 total 与 list 同源） */
    public long countAlarms(String keyword, String level, String status, String type,
                            String deviceCode, String plotId, String from, String to) {
        Cond cond = filter(keyword, level, status, type, deviceCode, plotId, from, to);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_alarm" + cond.where(), Long.class, cond.args().toArray());
        return total == null ? 0L : total;
    }

    /** 分页查询（created_at 倒序，同刻按 id 倒序保证翻页稳定） */
    public List<Map<String, Object>> findAlarms(String keyword, String level, String status, String type,
                                                String deviceCode, String plotId, String from, String to,
                                                int offset, int limit) {
        Cond cond = filter(keyword, level, status, type, deviceCode, plotId, from, to);
        String sql = "SELECT" + COLUMNS + "FROM bff_alarm" + cond.where()
                + " ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?";
        List<Object> args = new ArrayList<>(cond.args());
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    /**
     * 筛选条件拼装：关键词跨列 OR，其余条件 AND。
     *
     * <p>关键词覆盖的列与 mock 的 {@code matchKeyword} 一致（alarmNo / content / deviceName / plotName / typeName），
     * 另补 content 里的内容与 metric，便于前端搜索框直接搜业务文本。
     */
    private Cond filter(String keyword, String level, String status, String type,
                        String deviceCode, String plotId, String from, String to) {
        Cond cond = new Cond();
        String kw = trimToNull(keyword);
        if (kw != null) {
            String like = "%" + kw + "%";
            cond.and("(alarm_no LIKE ? OR content LIKE ? OR device_name LIKE ? OR plot_name LIKE ? "
                    + "OR type_name LIKE ? OR device_code LIKE ?)", like, like, like, like, like, like);
        }
        if (trimToNull(level) != null) {
            cond.and("level = ?", level.trim());
        }
        if (trimToNull(status) != null) {
            cond.and("status = ?", status.trim());
        }
        if (trimToNull(type) != null) {
            cond.and("type = ?", type.trim());
        }
        if (trimToNull(deviceCode) != null) {
            cond.and("device_code = ?", deviceCode.trim());
        }
        if (trimToNull(plotId) != null) {
            cond.and("plot_id = ?", plotId.trim());
        }
        String lower = timeLowerBound(from);
        if (lower != null) {
            cond.and("created_at >= ?", lower);
        }
        String upper = timeUpperBound(to);
        if (upper != null) {
            cond.and("created_at <= ?", upper);
        }
        return cond;
    }

    // ------------------------------------------------------------------ 详情

    /** 按 biz_id 查单条告警（详情与处置回查共用） */
    public Map<String, Object> findAlarm(String bizId) {
        String sql = "SELECT" + COLUMNS + "FROM bff_alarm WHERE biz_id = ? LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, bizId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 按地块编号查地块（详情里的 plot 子对象；编号可传 biz_id 或 code） */
    public Map<String, Object> findPlot(String plotId) {
        String sql = "SELECT biz_id, code, name, crop, manager, greenhouse FROM bff_plot "
                + "WHERE biz_id = ? OR code = ? ORDER BY id LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, plotId, plotId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 按设备编号查设备（新建告警时补 deviceName/plotId/plotName） */
    public Map<String, Object> findDevice(String code) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT code, name, type, category, plot_id, plot_name FROM bff_device WHERE code = ? LIMIT 1", code);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 当前登录用户的显示名（告警处置落 handled_by，存人名而非 id：前端直接展示文本） */
    public String findRealName(Long userId) {
        if (userId == null) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT real_name FROM sys_user WHERE id = ? LIMIT 1", userId);
        if (rows.isEmpty()) {
            return null;
        }
        Object value = rows.get(0).get("real_name");
        return value == null ? null : value.toString();
    }

    // ------------------------------------------------------------------ 写入

    /** 下一个 biz_id（前端 id 取 biz_id，自增主键不对外） */
    public long nextBizId() {
        Long next = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(biz_id AS UNSIGNED)), 0) + 1 FROM bff_alarm", Long.class);
        return next == null ? 1L : next;
    }

    /** 写入一条告警（新建 / 人工上报） */
    public int insertAlarm(Map<String, Object> row) {
        String sql = "INSERT INTO bff_alarm (biz_id, alarm_no, level, level_name, type, type_name, content, "
                + "device_code, device_name, plot_id, plot_name, metric, trigger_value, threshold, unit, "
                + "status, status_name, created_at, handled_by, handled_at, handle_remark) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), ?, NULL, ?)";
        return jdbcTemplate.update(sql,
                row.get("bizId"), row.get("alarmNo"), row.get("level"), row.get("levelName"),
                row.get("type"), row.get("typeName"), row.get("content"),
                row.get("deviceCode"), row.get("deviceName"), row.get("plotId"), row.get("plotName"),
                row.get("metric"), row.get("triggerValue"), row.get("threshold"), row.get("unit"),
                row.get("status"), row.get("statusName"), row.get("handledBy"), row.get("handleRemark"));
    }

    /**
     * 处置告警：写 status / status_name / handled_by / handled_at / handle_remark。
     *
     * <p>WHERE 里带 {@code status NOT IN ('RESOLVED','IGNORED')} 作为并发兜底：
     * 两个人同时点「处置」时，第二次 update 影响 0 行，service 据此返回 40901，
     * 不会出现后者覆盖前者处置意见的情况。
     */
    public int handleAlarm(String bizId, String status, String statusName,
                           String handledBy, String handleRemark) {
        String sql = "UPDATE bff_alarm SET status = ?, status_name = ?, handled_by = ?, "
                + "handled_at = NOW(), handle_remark = ? "
                + "WHERE biz_id = ? AND status NOT IN ('RESOLVED', 'IGNORED')";
        return jdbcTemplate.update(sql, status, statusName, handledBy, handleRemark, bizId);
    }

    // ------------------------------------------------------------------ 统计

    /**
     * 按列分组计数：返回 {@code [{name, value}]}，{@code name} 为 NULL 的行丢弃。
     *
     * @param column 只能是内部常量（level / status / plot_name），不接受外部入参
     */
    public List<Map<String, Object>> countBy(String column) {
        String sql = "SELECT " + column + " AS name, COUNT(*) AS value FROM bff_alarm "
                + "WHERE " + column + " IS NOT NULL AND " + column + " <> '' "
                + "GROUP BY " + column;
        return jdbcTemplate.queryForList(sql);
    }

    /** 告警总数 / 待处置数 / 严重数（三条聚合一次查回） */
    public Map<String, Object> summary() {
        String sql = "SELECT COUNT(*) AS total, "
                + "COALESCE(SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_count, "
                + "COALESCE(SUM(CASE WHEN level = 'CRITICAL' THEN 1 ELSE 0 END), 0) AS critical_count "
                + "FROM bff_alarm";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    // ------------------------------------------------------------------ 内部

    /** 条件累加器：负责 WHERE 片段与参数顺序对齐，避免手写 args 与占位符错位 */
    private static final class Cond {

        private final List<String> clauses = new ArrayList<>();
        private final List<Object> args = new ArrayList<>();

        void and(String clause, Object... values) {
            clauses.add(clause);
            for (Object value : values) {
                args.add(value);
            }
        }

        String where() {
            return clauses.isEmpty() ? "" : " WHERE " + String.join(" AND ", clauses);
        }

        List<Object> args() {
            return args;
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 时间下界：纯日期补 00:00:00 */
    private static String timeLowerBound(String value) {
        String text = normalizeTime(value);
        if (text == null) {
            return null;
        }
        return text.length() == 10 ? text + " 00:00:00" : text;
    }

    /** 时间上界：纯日期补到当天 23:59:59（含整天，与前端选日期时的直觉一致） */
    private static String timeUpperBound(String value) {
        String text = normalizeTime(value);
        if (text == null) {
            return null;
        }
        return text.length() == 10 ? text + " 23:59:59" : text;
    }

    /**
     * 时间入参归一：接受 {@code 2026-11-16}、{@code 2026-11-16 12:00:00}、
     * {@code 2026-11-16T12:00:00}（前端 el-date-picker 可能给 ISO）以及毫秒时间戳串。
     * 无法识别返回 null（不参与过滤，避免把整张表筛空）。
     */
    private static String normalizeTime(String value) {
        String text = trimToNull(value);
        if (text == null) {
            return null;
        }
        if (text.length() > 10 && text.charAt(10) == 'T') {
            text = text.substring(0, 10) + " " + text.substring(11);
        }
        if (text.length() > 19) {
            text = text.substring(0, 19);
        }
        if (text.length() == 10 || text.length() == 19) {
            return text;
        }
        if (text.chars().allMatch(Character::isDigit) && text.length() == 13) {
            java.time.LocalDateTime time = java.time.Instant.ofEpochMilli(Long.parseLong(text))
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
            return time.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        return null;
    }
}
