package com.cqgc.samp.web.supply;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 投入品与库存两类数据（bff_supply_item / bff_pesticide_log / bff_plot）的只读 + 少量写入访问。
 *
 * <p>只用 {@link JdbcTemplate}，与基座 AuthDao 保持一致；SQL 全部走参数占位符，
 * 条件用 StringBuilder 拼，值永远走 args 列表，不做字符串拼接。
 */
@Repository
@RequiredArgsConstructor
public class SupplyDao {

    private final JdbcTemplate jdbcTemplate;

    /** 库存列表：keyword 匹配 code/name/supplier/spec，其余条件等值。 */
    public List<Map<String, Object>> listStock(String keyword, String category, String status,
                                               String warehouse, boolean lowStockOnly,
                                               int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = stockWhere(keyword, category, status, warehouse, lowStockOnly, args);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(
                "SELECT * FROM bff_supply_item" + where + " ORDER BY id ASC LIMIT ? OFFSET ?", args.toArray());
    }

    /** 库存总数（同样的过滤条件）。 */
    public long countStock(String keyword, String category, String status,
                           String warehouse, boolean lowStockOnly) {
        List<Object> args = new ArrayList<>();
        String where = stockWhere(keyword, category, status, warehouse, lowStockOnly, args);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_supply_item" + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    private String stockWhere(String keyword, String category, String status, String warehouse,
                              boolean lowStockOnly, List<Object> args) {
        StringBuilder sb = new StringBuilder(" WHERE 1 = 1");
        String kw = trim(keyword);
        if (!kw.isEmpty()) {
            String like = "%" + kw.toLowerCase() + "%";
            sb.append(" AND (LOWER(code) LIKE ? OR LOWER(name) LIKE ?")
              .append(" OR LOWER(IFNULL(supplier,'')) LIKE ? OR LOWER(IFNULL(spec,'')) LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
        String cat = trim(category);
        if (!cat.isEmpty()) {
            sb.append(" AND category = ?");
            args.add(cat);
        }
        String st = trim(status);
        if (!st.isEmpty()) {
            sb.append(" AND status = ?");
            args.add(st);
        }
        String wh = trim(warehouse);
        if (!wh.isEmpty()) {
            sb.append(" AND warehouse = ?");
            args.add(wh);
        }
        if (lowStockOnly) {
            sb.append(" AND quantity <= safety_stock");
        }
        return sb.toString();
    }

    /** 按前端 id（biz_id）或物资编码找一条库存记录。 */
    public Map<String, Object> findStockItem(String key) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_supply_item WHERE biz_id = ? OR code = ? ORDER BY id ASC LIMIT 1", key, key);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 按主键找库存记录（写后回查用）。 */
    public Map<String, Object> findStockItemById(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_supply_item WHERE id = ?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * 出库专用：只有当前数量足够才扣减，返回受影响行数。
     * 用 {@code quantity >= ?} 做乐观守卫，避免并发下扣成负数。
     */
    public int decreaseQuantity(long id, long quantity) {
        return jdbcTemplate.update(
                "UPDATE bff_supply_item SET quantity = quantity - ?, updated_at = NOW() WHERE id = ? AND quantity >= ?",
                quantity, id, quantity);
    }

    /** 入库：直接加。 */
    public int increaseQuantity(long id, long quantity) {
        return jdbcTemplate.update(
                "UPDATE bff_supply_item SET quantity = quantity + ?, updated_at = NOW() WHERE id = ?",
                quantity, id);
    }

    /** 写回状态与状态名（出/入库后由 stockStatus 规则重算）。 */
    public int updateStatus(long id, String status, String statusName) {
        return jdbcTemplate.update(
                "UPDATE bff_supply_item SET status = ?, status_name = ? WHERE id = ?", status, statusName, id);
    }

    /** 投入品统计：总条数 / 总货值 / 低库存条数。 */
    public Map<String, Object> stockSummary() {
        return jdbcTemplate.queryForMap(
                "SELECT COUNT(*) AS item_count,"
                        + " COALESCE(SUM(quantity * price), 0) AS total_value,"
                        + " SUM(CASE WHEN status <> 'NORMAL' THEN 1 ELSE 0 END) AS low_stock_count"
                        + " FROM bff_supply_item");
    }

    /** 按分类聚合，数量降序（对应前端「分类占比」图）。 */
    public List<Map<String, Object>> stockByCategory() {
        return jdbcTemplate.queryForList(
                "SELECT category_name, category, SUM(quantity) AS quantity, COUNT(*) AS item_count"
                        + " FROM bff_supply_item GROUP BY category, category_name"
                        + " ORDER BY SUM(quantity) DESC, category ASC");
    }

    /** 用药台账列表。 */
    public List<Map<String, Object>> listPesticideLogs(String keyword, String plotId, String pesticideName,
                                                       String from, String to, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = pesticideWhere(keyword, plotId, pesticideName, from, to, args);
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(
                "SELECT * FROM bff_pesticide_log" + where + " ORDER BY applied_at DESC, id ASC LIMIT ? OFFSET ?",
                args.toArray());
    }

    public long countPesticideLogs(String keyword, String plotId, String pesticideName, String from, String to) {
        List<Object> args = new ArrayList<>();
        String where = pesticideWhere(keyword, plotId, pesticideName, from, to, args);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bff_pesticide_log" + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    private String pesticideWhere(String keyword, String plotId, String pesticideName,
                                  String from, String to, List<Object> args) {
        StringBuilder sb = new StringBuilder(" WHERE 1 = 1");
        String kw = trim(keyword);
        if (!kw.isEmpty()) {
            String like = "%" + kw.toLowerCase() + "%";
            sb.append(" AND (LOWER(log_no) LIKE ? OR LOWER(pesticide_name) LIKE ?")
              .append(" OR LOWER(IFNULL(plot_name,'')) LIKE ? OR LOWER(IFNULL(crop,'')) LIKE ?")
              .append(" OR LOWER(IFNULL(operator,'')) LIKE ?)");
            for (int i = 0; i < 5; i++) {
                args.add(like);
            }
        }
        String pid = trim(plotId);
        if (!pid.isEmpty()) {
            sb.append(" AND plot_id = ?");
            args.add(pid);
        }
        String pname = trim(pesticideName);
        if (!pname.isEmpty()) {
            sb.append(" AND pesticide_name = ?");
            args.add(pname);
        }
        String f = trim(from);
        if (!f.isEmpty()) {
            sb.append(" AND applied_at >= ?");
            args.add(f);
        }
        String t = trim(to);
        if (!t.isEmpty()) {
            sb.append(" AND applied_at <= ?");
            args.add(t);
        }
        return sb.toString();
    }

    /** 地块：按 biz_id / code / name 三种口径找（前端可能传 PLOT-01，也可能传地块名）。 */
    public Map<String, Object> findPlot(String key) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_plot WHERE biz_id = ? OR code = ? OR name = ? ORDER BY id ASC LIMIT 1",
                key, key, key);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 取某条台账（新建后回查用）。 */
    public Map<String, Object> findPesticideLogById(String bizId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT * FROM bff_pesticide_log WHERE biz_id = ?", bizId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 下一个台账业务号（biz_id 是字符串，取数值最大值 + 1）。 */
    public long nextPesticideLogBizId() {
        Long max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(CAST(biz_id AS UNSIGNED)), 0) FROM bff_pesticide_log", Long.class);
        return (max == null ? 0L : max) + 1;
    }

    /** 插入用药台账，返回受影响行数。 */
    public int insertPesticideLog(long bizId, String logNo, String pesticideName, String activeIngredient,
                                  String formulation, String dilution, double dose, String unit,
                                  String plotId, String plotName, String crop, String appliedAt,
                                  String operator, String deviceCode, int safeIntervalDays,
                                  String withdrawEndDate, String remark) {
        return jdbcTemplate.update(
                "INSERT INTO bff_pesticide_log (biz_id, log_no, pesticide_name, active_ingredient, formulation,"
                        + " dilution, dose, unit, plot_id, plot_name, crop, applied_at, operator, device_code,"
                        + " safe_interval_days, withdraw_end_date, remark, created_at)"
                        + " VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,NOW())",
                String.valueOf(bizId), logNo, pesticideName, activeIngredient, formulation, dilution, dose, unit,
                plotId, plotName, crop, appliedAt, operator, deviceCode, safeIntervalDays, withdrawEndDate, remark);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
