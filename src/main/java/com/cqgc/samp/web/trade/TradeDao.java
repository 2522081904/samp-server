package com.cqgc.samp.web.trade;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 产销对接 DAO：订单 / 商品 / 客户三张 {@code bff_*} 表。
 *
 * <p>与 legacy {@code OrderMapper} 完全隔离：legacy 走 MyBatis 的 {@code biz_order} 等表，
 * 这里只用 JdbcTemplate 直连 {@code bff_*} 契约表，避免两套实体互相污染。
 *
 * <p>分页在 SQL 层完成（{@code LIMIT ? OFFSET ?}），不把全表捞到内存再切片。
 */
@Repository
@RequiredArgsConstructor
public class TradeDao {

    /** 订单列序 = 前端契约键序，Rows.toFront 会保持这个顺序 */
    private static final String ORDER_COLUMNS =
            "id, order_no, customer_id, customer_name, contact, phone, address, items_json, "
                    + "total_amount, status, status_name, pay_method, created_at, paid_at, shipped_at, "
                    + "logistics_no, remark";

    private static final String GOODS_COLUMNS =
            "id, code, name, category, category_name, spec, unit, price, stock, status, "
                    + "status_name, sales_count, created_at";

    private static final String CUSTOMER_COLUMNS =
            "id, code, name, contact, phone, address, `level`, level_name, order_count, "
                    + "total_amount, status, created_at";

    private final JdbcTemplate jdbcTemplate;

    // ------------------------------------------------------------------ 订单

    public long countOrders(String status, String customerId, String keyword, String from, String to) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM bff_order WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendOrderFilters(sql, args, status, customerId, keyword, from, to);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> listOrders(String status, String customerId, String keyword,
                                                String from, String to, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + ORDER_COLUMNS + " FROM bff_order WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendOrderFilters(sql, args, status, customerId, keyword, from, to);
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    public Map<String, Object> findOrderById(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + ORDER_COLUMNS + " FROM bff_order WHERE id = ? LIMIT 1", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 插入订单，返回自增主键；biz_id / order_no 依赖主键，插入后回填。 */
    public long insertOrder(long customerId, String customerName, String contact, String phone,
                            String address, String itemsJson, long totalAmount, String payMethod,
                            String remark, String bizPlaceholder) {
        String sql = "INSERT INTO bff_order (biz_id, order_no, customer_id, customer_name, contact, phone,"
                + " address, items_json, total_amount, status, status_name, pay_method, created_at,"
                + " paid_at, shipped_at, logistics_no, remark)"
                + " VALUES (?, '', ?, ?, ?, ?, ?, ?, ?, 'PENDING', ?, ?, NOW(), NULL, NULL, '', ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, bizPlaceholder);
            ps.setLong(2, customerId);
            ps.setString(3, customerName);
            ps.setString(4, contact);
            ps.setString(5, phone);
            ps.setString(6, address);
            ps.setString(7, itemsJson);
            ps.setLong(8, totalAmount);
            ps.setString(9, "待付款");
            ps.setString(10, payMethod);
            ps.setString(11, remark);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public void updateOrderIdentifiers(long id, String bizId, String orderNo) {
        jdbcTemplate.update("UPDATE bff_order SET biz_id = ?, order_no = ? WHERE id = ?", bizId, orderNo, id);
    }

    public void markOrderPaid(long id, String statusName) {
        jdbcTemplate.update(
                "UPDATE bff_order SET status = 'PAID', status_name = ?, paid_at = NOW() WHERE id = ?",
                statusName, id);
    }

    public void markOrderShipped(long id, String statusName, String logisticsNo) {
        jdbcTemplate.update(
                "UPDATE bff_order SET status = 'SHIPPED', status_name = ?, shipped_at = NOW(),"
                        + " logistics_no = ? WHERE id = ?",
                statusName, logisticsNo, id);
    }

    public void bumpCustomerAfterOrder(long customerId, long totalAmount) {
        jdbcTemplate.update(
                "UPDATE bff_customer SET order_count = order_count + 1, total_amount = total_amount + ?"
                        + " WHERE id = ?", new BigDecimal(totalAmount), customerId);
    }

    private void appendOrderFilters(StringBuilder sql, List<Object> args, String status,
                                    String customerId, String keyword, String from, String to) {
        if (notBlank(status)) {
            sql.append(" AND status = ?");
            args.add(status.trim());
        }
        if (notBlank(customerId)) {
            sql.append(" AND CAST(customer_id AS CHAR) = ?");
            args.add(customerId.trim());
        }
        if (notBlank(from)) {
            sql.append(" AND created_at >= ?");
            args.add(from.trim());
        }
        if (notBlank(to)) {
            sql.append(" AND created_at <= ?");
            args.add(to.trim());
        }
        if (notBlank(keyword)) {
            String like = likePattern(keyword);
            sql.append(" AND (LOWER(order_no) LIKE ? OR LOWER(customer_name) LIKE ?"
                    + " OR LOWER(contact) LIKE ? OR LOWER(phone) LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
    }

    // ------------------------------------------------------------------ 商品

    public long countGoods(String category, String status, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM bff_goods WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendGoodsFilters(sql, args, category, status, keyword);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> listGoods(String category, String status, String keyword,
                                               int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + GOODS_COLUMNS + " FROM bff_goods WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendGoodsFilters(sql, args, category, status, keyword);
        sql.append(" ORDER BY id ASC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    /** 按主键或商品编码查商品（POST 订单明细的 goodsId / code 两种写法都支持） */
    public Map<String, Object> findGoodsByKey(String key) {
        if (!notBlank(key)) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + GOODS_COLUMNS + " FROM bff_goods WHERE CAST(id AS CHAR) = ? OR code = ? LIMIT 1",
                key.trim(), key.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> findGoodsById(long id) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + GOODS_COLUMNS + " FROM bff_goods WHERE id = ? LIMIT 1", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insertGoods(String name, String category, String categoryName, String spec, String unit,
                            long price, long stock, String status, String statusName, String bizPlaceholder) {
        String sql = "INSERT INTO bff_goods (biz_id, code, name, category, category_name, spec, unit, price,"
                + " stock, status, status_name, sales_count, created_at)"
                + " VALUES (?, '', ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, NOW())";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, bizPlaceholder);
            ps.setString(2, name);
            ps.setString(3, category);
            ps.setString(4, categoryName);
            ps.setString(5, spec);
            ps.setString(6, unit);
            ps.setLong(7, price);
            ps.setLong(8, stock);
            ps.setString(9, status);
            ps.setString(10, statusName);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public void updateGoodsIdentifiers(long id, String bizId, String code) {
        jdbcTemplate.update("UPDATE bff_goods SET biz_id = ?, code = ? WHERE id = ?", bizId, code, id);
    }

    private void appendGoodsFilters(StringBuilder sql, List<Object> args, String category,
                                    String status, String keyword) {
        if (notBlank(category)) {
            sql.append(" AND category = ?");
            args.add(category.trim());
        }
        if (notBlank(status)) {
            sql.append(" AND status = ?");
            args.add(status.trim());
        }
        if (notBlank(keyword)) {
            String like = likePattern(keyword);
            sql.append(" AND (LOWER(code) LIKE ? OR LOWER(name) LIKE ? OR LOWER(spec) LIKE ?"
                    + " OR LOWER(category_name) LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
    }

    // ------------------------------------------------------------------ 客户

    public long countCustomers(String level, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM bff_customer WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendCustomerFilters(sql, args, level, keyword);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> listCustomers(String level, String keyword, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + CUSTOMER_COLUMNS + " FROM bff_customer WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendCustomerFilters(sql, args, level, keyword);
        sql.append(" ORDER BY id ASC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbcTemplate.queryForList(sql.toString(), args.toArray());
    }

    public Map<String, Object> findCustomerByKey(String key) {
        if (!notBlank(key)) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + CUSTOMER_COLUMNS + " FROM bff_customer WHERE CAST(id AS CHAR) = ? OR code = ? LIMIT 1",
                key.trim(), key.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public Map<String, Object> findCustomerByName(String name) {
        if (!notBlank(name)) {
            return null;
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + CUSTOMER_COLUMNS + " FROM bff_customer WHERE name = ? LIMIT 1", name.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insertCustomer(String name, String contact, String phone, String address, String level,
                               String levelName, String bizPlaceholder) {
        String sql = "INSERT INTO bff_customer (biz_id, code, name, contact, phone, address, `level`,"
                + " level_name, order_count, total_amount, status, created_at)"
                + " VALUES (?, '', ?, ?, ?, ?, ?, ?, 0, 0, 'ENABLED', NOW())";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, bizPlaceholder);
            ps.setString(2, name);
            ps.setString(3, contact);
            ps.setString(4, phone);
            ps.setString(5, address);
            ps.setString(6, level);
            ps.setString(7, levelName);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public void updateCustomerIdentifiers(long id, String bizId, String code) {
        jdbcTemplate.update("UPDATE bff_customer SET biz_id = ?, code = ? WHERE id = ?", bizId, code, id);
    }

    private void appendCustomerFilters(StringBuilder sql, List<Object> args, String level, String keyword) {
        if (notBlank(level)) {
            sql.append(" AND `level` = ?");
            args.add(level.trim());
        }
        if (notBlank(keyword)) {
            String like = likePattern(keyword);
            sql.append(" AND (LOWER(code) LIKE ? OR LOWER(name) LIKE ? OR LOWER(contact) LIKE ?"
                    + " OR LOWER(phone) LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
    }

    // ------------------------------------------------------------------ 工具

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /** 构造 LIKE 模式并转义通配符，避免用户输入的 % / _ 变成任意匹配 */
    private static String likePattern(String keyword) {
        String escaped = keyword.trim().toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    /** 未使用但保留：需要按列拼动态更新时用 */
    static Map<String, Object> newColumns() {
        return new LinkedHashMap<>();
    }
}
