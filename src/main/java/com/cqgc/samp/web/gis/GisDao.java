package com.cqgc.samp.web.gis;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * GIS 模块的数据访问：读 {@code bff_plot}，写回边界几何。
 *
 * <p>写操作只更新 {@code center_json} / {@code boundary_json} / {@code area_mu} /
 * {@code updated_at} / {@code updated_by} 五列，不碰其它业务列；SQL 全部走参数占位符。
 */
@Repository
@RequiredArgsConstructor
public class GisDao {

    private static final String PLOT_COLUMNS = "id, biz_id, code, name, short_name, crop, variety, area_mu, "
            + "greenhouse, manager, soil, irrigation, center_json, boundary_json, address, updated_at, updated_by";

    private final JdbcTemplate jdbcTemplate;

    /**
     * 地块列表（keyword 匹配 编号/名称/作物/品种/负责人，crop 与 greenhouse 精确过滤）。
     */
    public List<Map<String, Object>> listPlots(String keyword, String crop, String greenhouse,
                                               int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = plotWhere(keyword, crop, greenhouse, args);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(
                "SELECT " + PLOT_COLUMNS + " FROM bff_plot" + where + " ORDER BY id LIMIT ? OFFSET ?",
                args.toArray());
    }

    /** 与 {@link #listPlots} 同条件的总数 */
    public long countPlots(String keyword, String crop, String greenhouse) {
        List<Object> args = new ArrayList<>();
        String where = plotWhere(keyword, crop, greenhouse, args);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_plot" + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    /** 统计用全量（8 行，量级很小，一次性读完在内存里聚合更简单） */
    public List<Map<String, Object>> listAllForStat() {
        return jdbcTemplate.queryForList(
                "SELECT code, name, crop, area_mu, greenhouse FROM bff_plot ORDER BY id");
    }

    /** 按编号 / 名称查地块，与 mock 的 findPlot 一致 */
    public Map<String, Object> findPlot(String key) {
        String value = key == null ? "" : key.trim();
        if (value.isEmpty()) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + PLOT_COLUMNS + " FROM bff_plot WHERE code = ? OR name = ? ORDER BY id LIMIT 1",
                value, value);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * 写回地块边界几何。
     *
     * @param id          地块编号（{@code code}）
     * @param boundaryJson 边界 JSON 文本
     * @param centerJson   中心点 JSON 文本
     * @param areaMu       重新算出的面积（亩）
     * @param updatedAt    更新时间文本（{@code yyyy-MM-dd HH:mm:ss}）
     * @param updatedBy    更新人真实姓名
     * @return 实际影响行数（0 表示地块不存在）
     */
    public int updateBoundary(String id, String boundaryJson, String centerJson,
                              double areaMu, String updatedAt, String updatedBy) {
        return jdbcTemplate.update(
                "UPDATE bff_plot SET boundary_json = ?, center_json = ?, area_mu = ?, "
                        + "updated_at = ?, updated_by = ? WHERE code = ?",
                boundaryJson, centerJson, areaMu, updatedAt, updatedBy, id);
    }

    /** 登录名 → 真实姓名（{@code updated_by} 要写姓名，不是账号） */
    public String findRealName(String username) {
        String value = username == null ? "" : username.trim();
        if (value.isEmpty()) {
            return "";
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT name FROM bff_user WHERE username = ? LIMIT 1", value);
        return rows.isEmpty() ? value : com.cqgc.samp.web.common.Rows.getString(rows.get(0), "name");
    }

    // ---------------------------------------------------------------- 内部

    private String plotWhere(String keyword, String crop, String greenhouse, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (hasText(keyword)) {
            // 与 mock 的 matchKeyword([id, name, crop, variety, manager]) 对齐：id 在库里就是 code
            where.append(" AND (code LIKE ? OR name LIKE ? OR crop LIKE ? OR variety LIKE ? OR manager LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            for (int index = 0; index < 5; index++) {
                args.add(like);
            }
        }
        if (hasText(crop)) {
            where.append(" AND crop = ?");
            args.add(crop.trim());
        }
        if (hasText(greenhouse)) {
            // mock 里是 String(plot.greenhouse) === greenhouse，只认 "true"/"false"；
            // 其它取值在 mock 下匹配不到任何地块，这里同样用恒假条件复现，而不是把非法值当 0
            String flag = greenhouse.trim().toLowerCase();
            if ("true".equals(flag)) {
                where.append(" AND greenhouse = ?");
                args.add(1);
            } else if ("false".equals(flag)) {
                where.append(" AND greenhouse = ?");
                args.add(0);
            } else {
                where.append(" AND 1 = 0");
            }
        }
        return where.toString();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
