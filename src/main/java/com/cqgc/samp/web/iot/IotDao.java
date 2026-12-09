package com.cqgc.samp.web.iot;

import com.cqgc.samp.web.common.Rows;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 物联网模块的数据访问。
 *
 * <p>只读 {@code bff_device} / {@code bff_alarm} / {@code bff_control_log} / {@code bff_plot}，
 * 全部走 JdbcTemplate + 参数占位符（不拼字符串，keyword 里带 {@code %} 也不会出事）。
 *
 * <p><b>过滤条件的构造方式</b>：先把「非空才算条件」的片段和参数各收进两个容器，
 * 再一次性拼成 SQL。前端 {@code queryValue()} 把空串当「没传」，所以这里同样按
 * {@code null 或 isBlank} 判定，避免 {@code ?type=} 这种请求把结果过滤空。
 */
@Repository
@RequiredArgsConstructor
public class IotDao {

    /**
     * 设备台账的列清单。
     *
     * <p>{@code signal} 是 MySQL 8 的保留字（SIGNAL 语句），不加反引号会直接报语法错误，
     * 所以这里统一加反引号，避免以后再加列时踩同一个坑。
     */
    private static final String DEVICE_COLUMNS = "id, biz_id, code, name, type, type_name, category, "
            + "category_name, status, status_name, online, last_seen, plot_id, plot_name, crop, "
            + "firmware, install_date, `signal`, ip, manufacturer, last_maintain_at";

    private final JdbcTemplate jdbcTemplate;

    /**
     * 设备台账分页查询。
     *
     * @param keyword  模糊匹配 编码/名称/地块名/作物/厂商
     * @param type     设备型号码（TH/LUX/...）
     * @param status   在线状态码（ONLINE/OFFLINE/FAULT）
     * @param plotId   所属地块编号
     * @param category 设备分类（SENSOR/CAMERA/ACTUATOR）
     * @param offset   LIMIT 偏移
     * @param limit    LIMIT 行数
     */
    public List<Map<String, Object>> listDevices(String keyword, String type, String status,
                                                 String plotId, String category, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = deviceWhere(keyword, type, status, plotId, category, args);
        args.add(limit);
        args.add(offset);
        String sql = "SELECT " + DEVICE_COLUMNS + " FROM bff_device" + where
                + " ORDER BY id LIMIT ? OFFSET ?";
        return jdbcTemplate.queryForList(sql, args.toArray());
    }

    /** 与 {@link #listDevices} 同条件的总数（分页响应里的 total） */
    public long countDevices(String keyword, String type, String status, String plotId, String category) {
        List<Object> args = new ArrayList<>();
        String where = deviceWhere(keyword, type, status, plotId, category, args);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_device" + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    /** 按设备编码查设备；同时兼容直接传数字主键（mock 的 findDevice 也认 id） */
    public Map<String, Object> findDevice(String key) {
        String value = key == null ? "" : key.trim();
        if (value.isEmpty()) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + DEVICE_COLUMNS + " FROM bff_device WHERE code = ? OR CAST(id AS CHAR) = ? "
                        + "ORDER BY id LIMIT 1", value, value);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 某地块下的全部设备（实时监测的 devices 数组），按主键升序 */
    public List<Map<String, Object>> listDevicesOfPlot(String plotId) {
        return jdbcTemplate.queryForList(
                "SELECT " + DEVICE_COLUMNS + " FROM bff_device WHERE plot_id = ? ORDER BY id", plotId);
    }

    /** 设备最近的告警（最多 5 条，按发生时间倒序，与 mock 的 slice(0,5) 一致） */
    public List<Map<String, Object>> recentAlarms(String deviceCode, int limit) {
        return jdbcTemplate.queryForList(
                "SELECT id, biz_id, alarm_no, level, level_name, type, type_name, content, device_code, "
                        + "device_name, plot_id, plot_name, metric, trigger_value, threshold, unit, status, "
                        + "status_name, created_at, handled_by, handled_at, handle_remark "
                        + "FROM bff_alarm WHERE device_code = ? ORDER BY created_at DESC, id DESC LIMIT ?",
                deviceCode, limit);
    }

    /** 设备最近的控制指令（最多 5 条，按下发时间倒序） */
    public List<Map<String, Object>> recentCommands(String deviceCode, int limit) {
        return jdbcTemplate.queryForList(
                "SELECT id, biz_id, log_no, request_id, device_code, device_name, plot_name, action, "
                        + "action_name, operator, source, source_name, status, status_name, result, "
                        + "created_at, finished_at "
                        + "FROM bff_control_log WHERE device_code = ? ORDER BY created_at DESC, id DESC LIMIT ?",
                deviceCode, limit);
    }

    /**
     * 按编号 / 名称查地块（{@code /iot/realtime} 的 plotId 入参）。
     * 与 mock 的 {@code findPlot} 一致：id、code、name 三者任一命中即可。
     */
    public Map<String, Object> findPlot(String key) {
        String value = key == null ? "" : key.trim();
        if (value.isEmpty()) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, code, name, crop, area_mu, greenhouse, updated_at FROM bff_plot "
                        + "WHERE code = ? OR name = ? ORDER BY id LIMIT 1", value, value);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 默认地块（{@code /iot/realtime} 未传 plotId 时取第一块，与 mock 的 plots[0] 一致） */
    public Map<String, Object> firstPlot() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, code, name, crop, area_mu, greenhouse, updated_at FROM bff_plot "
                        + "ORDER BY id LIMIT 1");
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 从设备行取描述文字（日志用） */
    public static String label(Map<String, Object> row) {
        return Rows.getString(row, "code");
    }

    // ---------------------------------------------------------------- 内部

    /** 组装设备查询的 WHERE 片段，非空条件才拼进去 */
    private String deviceWhere(String keyword, String type, String status, String plotId,
                               String category, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (hasText(keyword)) {
            where.append(" AND (code LIKE ? OR name LIKE ? OR plot_name LIKE ? OR crop LIKE ? OR manufacturer LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            for (int index = 0; index < 5; index++) {
                args.add(like);
            }
        }
        if (hasText(type)) {
            where.append(" AND type = ?");
            args.add(type.trim());
        }
        if (hasText(status)) {
            where.append(" AND status = ?");
            args.add(status.trim());
        }
        if (hasText(plotId)) {
            where.append(" AND plot_id = ?");
            args.add(plotId.trim());
        }
        if (hasText(category)) {
            where.append(" AND category = ?");
            args.add(category.trim());
        }
        return where.toString();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
