package com.cqgc.samp.web.iot;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 行字段格式化：把 JDBC 返回的 Date / Timestamp / Decimal 转成前端契约里的类型。
 *
 * <p>基座的 {@code Rows.toFront} 只做 snake_case → camelCase 与 {@code _json} 解析，
 * 不转时间与布尔；前端有 {@code .slice()} 之类的调用，裸 Timestamp 会序列化成
 * ISO 带 T 的字符串导致页面崩，所以时间列一律在这里转字符串。
 */
public final class Fields {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private Fields() {
    }

    /** DATETIME 列 → {@code yyyy-MM-dd HH:mm:ss}；null → 空串 */
    public static String dateTime(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATE_TIME);
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().atStartOfDay().format(DATE_TIME);
        }
        if (value instanceof java.util.Date date) {
            return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault()).format(DATE_TIME);
        }
        return normalize(value.toString(), 19);
    }

    /** DATE 列 → {@code yyyy-MM-dd}；null → 空串 */
    public static String date(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().toLocalDate().format(DATE);
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().format(DATE);
        }
        if (value instanceof LocalDate date) {
            return date.format(DATE);
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate().format(DATE);
        }
        return normalize(value.toString(), 10);
    }

    /** 字符串列；null → 空串（前端会直接对字段做字符串操作） */
    public static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    /** TINYINT(1) 布尔列 → true/false */
    public static boolean bool(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean flag) {
            return flag;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        String text = value.toString().trim();
        return "1".equals(text) || "true".equalsIgnoreCase(text);
    }

    /** Decimal 列 → 去掉尾随 0 的数字：35.600000 → 35.6，12.000000 → 12 */
    public static BigDecimal decimal(Object value) {
        if (value == null) {
            return null;
        }
        BigDecimal number = value instanceof BigDecimal decimal
                ? decimal
                : new BigDecimal(value.toString().trim());
        number = number.stripTrailingZeros();
        if (number.scale() < 0) {
            number = number.setScale(0);
        }
        return number;
    }

    /** 整数列 → Integer；null → null */
    public static Integer intValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String normalize(String raw, int length) {
        String text = raw == null ? "" : raw.trim().replace('T', ' ');
        if (text.isEmpty()) {
            return "";
        }
        return text.length() > length ? text.substring(0, length) : text;
    }
}
