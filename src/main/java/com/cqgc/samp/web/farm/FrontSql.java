package com.cqgc.samp.web.farm;

import java.util.ArrayList;
import java.util.List;

/**
 * 极简 WHERE 拼装器：条件全部走 ? 占位，参数顺序与 where 片段一致。
 */
final class FrontSql {

    private final StringBuilder where = new StringBuilder(" WHERE 1=1");
    private final List<Object> args = new ArrayList<>();

    String where() {
        return where.toString();
    }

    List<Object> args() {
        return args;
    }

    Object[] argsWithPaging(int limit, int offset) {
        List<Object> all = new ArrayList<>(args);
        all.add(limit);
        all.add(offset);
        return all.toArray();
    }

    /** 精确匹配，空值跳过 */
    FrontSql eq(String column, String value) {
        if (value != null && !value.isBlank()) {
            where.append(" AND ").append(column).append(" = ?");
            args.add(value.trim());
        }
        return this;
    }

    /** 状态类：大小写不敏感 */
    FrontSql eqUpper(String column, String value) {
        if (value != null && !value.isBlank()) {
            where.append(" AND UPPER(").append(column).append(") = ?");
            args.add(value.trim().toUpperCase());
        }
        return this;
    }

    FrontSql eqLong(String column, Long value) {
        if (value != null) {
            where.append(" AND ").append(column).append(" = ?");
            args.add(value);
        }
        return this;
    }

    /** 多列模糊匹配，全小写比较，与前端 matchKeyword 语义一致 */
    FrontSql keyword(String keyword, String... columns) {
        if (keyword == null || keyword.isBlank()) {
            return this;
        }
        String like = "%" + keyword.trim().toLowerCase() + "%";
        where.append(" AND (");
        for (int i = 0; i < columns.length; i++) {
            if (i > 0) {
                where.append(" OR ");
            }
            where.append("LOWER(COALESCE(").append(columns[i]).append(", '')) LIKE ?");
            args.add(like);
        }
        where.append(")");
        return this;
    }

    /**
     * 时间区间闭区间。
     *
     * @param dateTime true 表示列是 DATETIME（to 只有日期时补 23:59:59，保证当天数据不被截掉）
     */
    FrontSql range(String column, String from, String to, boolean dateTime) {
        if (from != null && !from.isBlank()) {
            where.append(" AND ").append(column).append(" >= ?");
            args.add(bound(from, dateTime, false));
        }
        if (to != null && !to.isBlank()) {
            where.append(" AND ").append(column).append(" <= ?");
            args.add(bound(to, dateTime, true));
        }
        return this;
    }

    private String bound(String value, boolean dateTime, boolean end) {
        String s = value.trim().replace('T', ' ');
        if (dateTime && end && s.length() == 10) {
            return s + " 23:59:59";
        }
        return s;
    }
}
