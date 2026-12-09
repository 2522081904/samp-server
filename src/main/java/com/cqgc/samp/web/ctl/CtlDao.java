package com.cqgc.samp.web.ctl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ctl 模块的数据访问：{@code bff_control_log} / {@code bff_strategy} / {@code bff_device} / {@code bff_plot}。
 *
 * <p><b>分页与筛选全部下推到 SQL</b>：条件用 {@code StringBuilder} 动态拼、参数全部走占位符，
 * {@code COUNT(*)} 与 {@code LIMIT/OFFSET} 各发一次，{@code total} 是真值，不是把全表捞回内存再数。
 *
 * <p>时间列一律用 {@code DATE_FORMAT} 取成 {@code yyyy-MM-dd HH:mm:ss} 字符串：
 * 若让驱动返回 {@code Timestamp}，Jackson 会序列化成 ISO 带 {@code T}，前端 {@code .slice()} 直接崩。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class CtlDao {

    private final JdbcTemplate jdbcTemplate;

    /** 策略列（顺序即响应键序的取用顺序） */
    private static final String STRATEGY_COLUMNS =
            "biz_id, strategy_no, name, plot_id, plot_name, device_type, metric, metric_name, "
                    + "operator, threshold, duration, action, action_name, level, enabled, priority, "
                    + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at, "
                    + "DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s') AS updated_at";

    /** 控制日志列 */
    private static final String LOG_COLUMNS =
            "biz_id, log_no, request_id, device_code, device_name, plot_name, action, action_name, "
                    + "operator, source, source_name, status, status_name, result, "
                    + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at, "
                    + "DATE_FORMAT(finished_at, '%Y-%m-%d %H:%i:%s') AS finished_at";

    /**
     * 安全锁哨兵行的判别条件：A09 控制日志列表必须把它们排除掉，
     * 否则「安全锁开/关」会被当成一次设备控制出现在日志表里，40 行的契约总数也会变。
     */
    private static final String LOCK_ACTION_ON = "LOCK_ON";
    private static final String LOCK_ACTION_OFF = "LOCK_OFF";
    private static final String NOT_LOCK_SENTINEL =
            " (action IS NULL OR action NOT IN ('" + LOCK_ACTION_ON + "', '" + LOCK_ACTION_OFF + "')) ";

    // ------------------------------------------------------------------ 策略

    /** 策略分页查询：keyword/plotId/metric/enabled 全部在 SQL 层过滤 */
    public List<Map<String, Object>> findStrategies(String keyword, String plotId, String metric,
                                                    String enabled, int offset, int limit) {
        Cond cond = new Cond();
        appendStrategyConds(cond, keyword, plotId, metric, enabled);
        String sql = "SELECT " + STRATEGY_COLUMNS + " FROM bff_strategy" + cond.where()
                + " ORDER BY priority ASC, biz_id ASC LIMIT ? OFFSET ?";
        List<Object> args = cond.args();
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    /** 策略总数（与列表同条件，保证 total 与筛选一致） */
    public long countStrategies(String keyword, String plotId, String metric, String enabled) {
        Cond cond = new Cond();
        appendStrategyConds(cond, keyword, plotId, metric, enabled);
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM bff_strategy" + cond.where(),
                Long.class, cond.args().toArray());
        return total == null ? 0L : total;
    }

    /** 按前端 id（biz_id）查单条策略 */
    public Map<String, Object> findStrategy(String bizId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + STRATEGY_COLUMNS + " FROM bff_strategy WHERE biz_id = ? LIMIT 1", bizId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 策略号：STG-2026-009 形式，序号取当前最大 biz_id + 1 */
    public long nextStrategyBizId() {
        Long max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(biz_id AS UNSIGNED)), 0) FROM bff_strategy", Long.class);
        return (max == null ? 0L : max) + 1L;
    }

    /** 新增策略；返回受影响行数 */
    public int insertStrategy(Map<String, Object> row) {
        String sql = "INSERT INTO bff_strategy (biz_id, strategy_no, name, plot_id, plot_name, device_type, "
                + "metric, metric_name, operator, threshold, duration, action, action_name, level, enabled, "
                + "priority, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), NOW())";
        return jdbcTemplate.update(sql,
                row.get("bizId"), row.get("strategyNo"), row.get("name"), row.get("plotId"),
                row.get("plotName"), row.get("deviceType"), row.get("metric"), row.get("metricName"),
                row.get("operator"), row.get("threshold"), row.get("duration"), row.get("action"),
                row.get("actionName"), row.get("level"), row.get("enabled"), row.get("priority"));
    }

    /**
     * 修改策略：只更新调用方真正传了的列（{@code columns} 由 service 决定），
     * 其余列保持库里的值，语义与 mock 的 {@code editable.forEach} 一致。
     */
    public int updateStrategy(String bizId, Map<String, Object> columns) {
        if (columns.isEmpty()) {
            return 0;
        }
        StringBuilder sql = new StringBuilder("UPDATE bff_strategy SET updated_at = NOW()");
        List<Object> args = new ArrayList<>();
        for (Map.Entry<String, Object> entry : columns.entrySet()) {
            sql.append(", ").append(entry.getKey()).append(" = ?");
            args.add(entry.getValue());
        }
        sql.append(" WHERE biz_id = ?");
        args.add(bizId);
        int changed = jdbcTemplate.update(sql.toString(), args.toArray());
        if (changed == 0) {
            // 没有任何列变化时 MySQL 也返回 0（行存在但值相同），这里不当作「不存在」
            Long exists = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM bff_strategy WHERE biz_id = ?", Long.class, bizId);
            return exists == null ? 0 : exists.intValue();
        }
        return changed;
    }

    private void appendStrategyConds(Cond cond, String keyword, String plotId, String metric, String enabled) {
        if (!blank(plotId)) {
            cond.and("plot_id = ?", plotId.trim());
        }
        if (!blank(metric)) {
            cond.and("metric = ?", metric.trim());
        }
        if (!blank(enabled)) {
            // 前端传的是 true/false（字符串），库里是 TINYINT(1)
            String flag = enabled.trim();
            boolean on = "true".equalsIgnoreCase(flag) || "1".equals(flag);
            boolean off = "false".equalsIgnoreCase(flag) || "0".equals(flag);
            if (on) {
                cond.and("enabled = 1", null);
            } else if (off) {
                cond.and("enabled = 0", null);
            }
        }
        if (!blank(keyword)) {
            String like = "%" + keyword.trim().toLowerCase() + "%";
            cond.and("(LOWER(name) LIKE ? OR LOWER(strategy_no) LIKE ? OR LOWER(plot_name) LIKE ? "
                    + "OR LOWER(metric_name) LIKE ?)", like, like, like, like);
        }
    }

    // ------------------------------------------------------------------ 日志

    /** 控制日志分页：keyword/deviceCode/status/operator/from/to 全部在 SQL 层过滤 */
    public List<Map<String, Object>> findLogs(String keyword, String deviceCode, String status,
                                              String operator, String from, String to,
                                              int offset, int limit) {
        Cond cond = new Cond();
        appendLogConds(cond, keyword, deviceCode, status, operator, from, to);
        String sql = "SELECT " + LOG_COLUMNS + " FROM bff_control_log" + cond.where()
                + " ORDER BY created_at DESC, biz_id DESC LIMIT ? OFFSET ?";
        List<Object> args = cond.args();
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    /** 日志总数（与列表同条件） */
    public long countLogs(String keyword, String deviceCode, String status, String operator,
                          String from, String to) {
        Cond cond = new Cond();
        appendLogConds(cond, keyword, deviceCode, status, operator, from, to);
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM bff_control_log" + cond.where(),
                Long.class, cond.args().toArray());
        return total == null ? 0L : total;
    }

    private void appendLogConds(Cond cond, String keyword, String deviceCode, String status,
                                String operator, String from, String to) {
        cond.and(NOT_LOCK_SENTINEL, null);
        if (!blank(deviceCode)) {
            cond.and("device_code = ?", deviceCode.trim());
        }
        if (!blank(status)) {
            cond.and("status = ?", status.trim());
        }
        if (!blank(operator)) {
            cond.and("operator = ?", operator.trim());
        }
        String fromArg = timeLowerBound(from);
        if (fromArg != null) {
            cond.and("created_at >= ?", fromArg);
        }
        String toArg = timeUpperBound(to);
        if (toArg != null) {
            cond.and("created_at <= ?", toArg);
        }
        if (!blank(keyword)) {
            String like = "%" + keyword.trim().toLowerCase() + "%";
            cond.and("(LOWER(log_no) LIKE ? OR LOWER(device_name) LIKE ? OR LOWER(action_name) LIKE ? "
                    + "OR LOWER(operator) LIKE ?)", like, like, like, like);
        }
    }

    /**
     * 按 requestId 查一条指令（含 params/remark 与设备类型/地块，供回执补全字段）。
     *
     * <p>params/remark/device_type/plot_id 都是<b>下发当时</b>写在 {@code bff_control_log} 里的快照列，
     * 所以进程重启后回执仍然完整。{@code device_type}/{@code plot_id} 用
     * {@code COALESCE(NULLIF(快照列, ''), 设备表)} 兜底：新行取快照，旧的 40 行种子数据列值为 NULL，
     * 自动退回联表查设备，形状不变。
     */
    public Map<String, Object> findCommandByRequestId(String requestId) {
        String sql = "SELECT c.biz_id, c.log_no, c.request_id, c.device_code, c.device_name, c.plot_name, "
                + "c.action, c.action_name, c.operator, c.source, c.source_name, c.status, c.status_name, "
                + "c.result, DATE_FORMAT(c.created_at, '%Y-%m-%d %H:%i:%s') AS created_at, "
                + "DATE_FORMAT(c.finished_at, '%Y-%m-%d %H:%i:%s') AS finished_at, "
                + "c.params_json, c.remark AS log_remark, "
                + "COALESCE(NULLIF(c.device_type, ''), d.type) AS device_type, "
                + "COALESCE(NULLIF(c.plot_id, ''), d.plot_id) AS plot_id "
                + "FROM bff_control_log c LEFT JOIN bff_device d ON d.code = c.device_code "
                + "WHERE c.request_id = ? AND " + NOT_LOCK_SENTINEL.replace("action", "c.action")
                + " ORDER BY c.biz_id DESC LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, requestId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 幂等判据：同一个 requestId 已经写过就算重复下发 */
    public boolean existsRequestId(String requestId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_control_log WHERE request_id = ?", Long.class, requestId);
        return count != null && count > 0;
    }

    /** 下一次业务 id（bff_control_log 的 biz_id 是数字串，按数值取最大） */
    public long nextLogBizId() {
        Long max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(biz_id AS UNSIGNED)), 0) FROM bff_control_log "
                        + "WHERE biz_id REGEXP '^[0-9]+$'", Long.class);
        return (max == null ? 0L : max) + 1L;
    }

    /**
     * 写一条控制日志（下发指令 / 安全锁切换都走这里）。
     *
     * <p>后 4 列是「下发当时的请求快照」：{@code params_json}（params 的 JSON 文本）、{@code remark}、
     * {@code device_type}、{@code plot_id}。安全锁哨兵行不传这些键，落库为 {@code NULL}。
     */
    public int insertLog(Map<String, Object> row) {
        String sql = "INSERT INTO bff_control_log (biz_id, log_no, request_id, device_code, device_name, "
                + "plot_name, action, action_name, operator, source, source_name, status, status_name, "
                + "result, created_at, finished_at, params_json, remark, device_type, plot_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), NULL, ?, ?, ?, ?)";
        return jdbcTemplate.update(sql,
                row.get("bizId"), row.get("logNo"), row.get("requestId"), row.get("deviceCode"),
                row.get("deviceName"), row.get("plotName"), row.get("action"), row.get("actionName"),
                row.get("operator"), row.get("source"), row.get("sourceName"), row.get("status"),
                row.get("statusName"), row.get("result"),
                row.get("paramsJson"), row.get("remark"), row.get("deviceType"), row.get("plotId"));
    }

    /**
     * 回执推进：指令从「下发中」转「执行成功」。
     *
     * <p>判据用时间而不是「查询次数」，因为次数无处持久化：
     * 创建满 {@code CtlService.ACK_DELAY_MILLIS}（1200ms）后视为网关已回执
     * （前端 {@code pollReceipt} 每轮 sleep 800ms：第 1 次查仍在「下发中」，
     * 第 2 次（约 1.6s）起稳定拿到终态，与 mock 的「第 2 次查询翻转」行为一致）。
     */
    public int markCommandFinished(String requestId, String status, String statusName, String result) {
        String sql = "UPDATE bff_control_log SET status = ?, status_name = ?, result = ?, finished_at = NOW() "
                + "WHERE request_id = ? AND status IN ('PENDING', 'SENT') "
                + "AND TIMESTAMPDIFF(MICROSECOND, created_at, NOW(3)) >= 1200000";
        return jdbcTemplate.update(sql, status, statusName, result, requestId);
    }

    // ------------------------------------------------------------------ 安全锁

    /**
     * 读安全锁当前状态：取最新一条哨兵行（{@code action IN (LOCK_ON, LOCK_OFF)}）。
     *
     * <p>库里没有「当前是否锁定」的单值表，见 {@link CtlService} 里对存储方案的选择说明。
     */
    public Map<String, Object> findLatestLockRecord() {
        String sql = "SELECT biz_id, action, action_name, operator, "
                + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS created_at "
                + "FROM bff_control_log WHERE action IN ('" + LOCK_ACTION_ON + "', '" + LOCK_ACTION_OFF + "') "
                + "ORDER BY id DESC LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        return rows.isEmpty() ? null : rows.get(0);
    }

    // ------------------------------------------------------------------ 设备 / 地块

    /** 按设备编号查设备（下发校验 + 回执补全 deviceType/plotId） */
    public Map<String, Object> findDevice(String code) {
        String sql = "SELECT code, name, type, category, status, plot_id, plot_name FROM bff_device "
                + "WHERE code = ? LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, code);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 按地块 id 查地块（策略新增/改地块时校验存在性） */
    public Map<String, Object> findPlot(String plotId) {
        String sql = "SELECT biz_id, code, name FROM bff_plot WHERE biz_id = ? OR code = ? "
                + "ORDER BY id LIMIT 1";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, plotId, plotId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    // ------------------------------------------------------------------ 操作人

    /**
     * 当前登录用户的显示名（sys_user.real_name）。
     *
     * <p>控制日志与告警处置都要落「谁干的」，BFF 存的是人名而不是 id：
     * 前端列表直接展示 {@code operator}/{@code handledBy} 文本，没有二次查人的机会。
     * 查不到（历史账号被删）时由调用方退回登录账号。
     */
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

    // ------------------------------------------------------------------ 内部

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * 时间下界：DATE 型入参补 00:00:00，DATETIME 原样；无法识别则不参与过滤。
     */
    private static String timeLowerBound(String value) {
        String text = normalizeTime(value);
        if (text == null) {
            return null;
        }
        return text.length() == 10 ? text + " 00:00:00" : text;
    }

    /**
     * 时间上界：只给日期时补到当天 23:59:59（含整天），
     * 与 mock 的 {@code inTimeRange}（把纯日期当 00:00:00 比较）不同，
     * 这里按业务直觉处理，避免 {@code to=2026-11-30} 只命中零点整的记录。
     */
    private static String timeUpperBound(String value) {
        String text = normalizeTime(value);
        if (text == null) {
            return null;
        }
        return text.length() == 10 ? text + " 23:59:59" : text;
    }

    /** 把 2026-11-16 / 2026-11-16 18:00 / 2026-11-16T18:00:00 统一成 MySQL 可比较的文本 */
    private static String normalizeTime(String value) {
        if (blank(value)) {
            return null;
        }
        String text = value.trim().replace('T', ' ');
        if (!text.matches("\\d{4}-\\d{2}-\\d{2}([ T]\\d{2}:\\d{2}(:\\d{2})?)?")) {
            return null;
        }
        return text;
    }

    /** WHERE 子句累加器：条件与参数一起攒，避免位置错位 */
    private static final class Cond {

        private final List<String> conditions = new ArrayList<>();
        private final List<Object> args = new ArrayList<>();

        void and(String condition, Object... values) {
            conditions.add(condition);
            if (values != null) {
                for (Object value : values) {
                    args.add(value);
                }
            }
        }

        String where() {
            return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
        }

        List<Object> args() {
            return new ArrayList<>(args);
        }
    }
}
