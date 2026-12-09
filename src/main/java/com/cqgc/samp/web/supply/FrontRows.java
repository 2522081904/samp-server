package com.cqgc.samp.web.supply;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * supply / trace 两个 BFF 包共用的「行 → 前端契约值」转换工具。
 *
 * <p>为什么要自己写：{@code JdbcTemplate} 返回的 DATE / DATETIME 是 {@code java.sql.Date}
 * 与 {@code java.sql.Timestamp}，Jackson 默认会序列化成 ISO 带 T 与毫秒的字符串，
 * 前端 request.js 直接把它们拼进页面就会崩。基座 web/common/Rows 只负责列名与
 * _json 解析，不碰日期，所以这里补齐日期/数值/布尔三类转换（基座与 legacy 目录只读）。
 *
 * <p>约定（与 weekwork/wk6/MODULE-BRIEF.md 一致）：
 * <ul>
 *   <li>null 的 DATE / DATETIME → 空串 ""（前端靠空串判断「没有值」）；</li>
 *   <li>DATE → yyyy-MM-dd，DATETIME → yyyy-MM-dd HH:mm:ss；</li>
 *   <li>DECIMAL 去掉无意义的尾随零，仍以 JSON 数值输出（168.000000 → 168、15.500000 → 15.5）；</li>
 *   <li>TINYINT(1) 布尔列 → true / false。</li>
 * </ul>
 */
public final class FrontRows {

    public static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FrontRows() {
    }

    /**
     * 前端 id：取自 biz_id。全数字的 biz_id（如 '1'）输出成 JSON 数值，
     * 非数字的（如 'PLOT-01'）原样输出字符串，与 mock 数据里 id 的类型保持一致。
     */
    public static Object idOf(Object bizId) {
        if (bizId == null) {
            return null;
        }
        String text = bizId.toString().trim();
        if (text.isEmpty()) {
            return null;
        }
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i))) {
                return text;
            }
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return text;
        }
    }

    /** DECIMAL → 去掉尾随零的 BigDecimal（JSON 数值，不是字符串）。 */
    public static Object dec(Object value) {
        if (value == null) {
            return null;
        }
        BigDecimal bd;
        if (value instanceof BigDecimal b) {
            bd = b;
        } else if (value instanceof Number n) {
            bd = new BigDecimal(n.toString());
        } else {
            String text = value.toString().trim();
            if (text.isEmpty()) {
                return null;
            }
            try {
                bd = new BigDecimal(text);
            } catch (NumberFormatException e) {
                return value;
            }
        }
        BigDecimal stripped = bd.stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0);
        }
        return stripped;
    }

    /** DATE → yyyy-MM-dd；null → ""。 */
    public static String date(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDate ld) {
            return ld.format(DATE_FMT);
        }
        if (value instanceof Date d) {
            return d.toLocalDate().format(DATE_FMT);
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime().toLocalDate().format(DATE_FMT);
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt.format(DATE_FMT);
        }
        String text = value.toString().trim();
        return text.length() >= 10 ? text.substring(0, 10) : text;
    }

    /** DATETIME → yyyy-MM-dd HH:mm:ss；null → ""。 */
    public static String dateTime(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt.format(DATETIME_FMT);
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime().format(DATETIME_FMT);
        }
        if (value instanceof LocalDate ld) {
            return ld.atStartOfDay().format(DATETIME_FMT);
        }
        if (value instanceof Date d) {
            return d.toLocalDate().atStartOfDay().format(DATETIME_FMT);
        }
        String text = value.toString().trim().replace('T', ' ');
        return text.length() > 19 ? text.substring(0, 19) : text;
    }

    /** TINYINT(1) → Boolean；null 视为 false。 */
    public static Boolean bool(Object value) {
        if (value == null) {
            return Boolean.FALSE;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        String text = value.toString().trim().toLowerCase();
        return "1".equals(text) || "true".equals(text) || "y".equals(text) || "yes".equals(text);
    }

    /** 任意值 → 字符串，null 转空串（remark / reportUrl 之类前端要 "" 不要 null）。 */
    public static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    /** 整数列 → Integer，null 保持 null。 */
    public static Integer intOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 解析前端传来的时间文本，支持 yyyy-MM-dd、yyyy-MM-dd HH:mm:ss，
     * 也接受 ISO 的 T 分隔与尾部毫秒/时区。解析失败返回 null。
     */
    public static LocalDateTime parseDateTime(String text) {
        if (text == null) {
            return null;
        }
        String s = text.trim();
        if (s.isEmpty()) {
            return null;
        }
        s = s.replace('T', ' ');
        if (s.endsWith("Z")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.length() > 19) {
            s = s.substring(0, 19);
        }
        try {
            if (s.length() == 10) {
                return LocalDate.parse(s, DATE_FMT).atStartOfDay();
            }
            return LocalDateTime.parse(s, DATETIME_FMT);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** 编码成 MySQL DATETIME 文本（作为 SQL 参数写入）。 */
    public static String sqlDateTime(LocalDateTime value) {
        return value == null ? null : value.format(DATETIME_FMT);
    }

    /** 编码成 MySQL DATE 文本（作为 SQL 参数写入）。 */
    public static String sqlDate(LocalDate value) {
        return value == null ? null : value.format(DATE_FMT);
    }
}
