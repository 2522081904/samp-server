package com.cqgc.samp.web.farm;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * BFF farm / harvest 契约层字段格式化工具。
 *
 * <p>数据库列（DATE / DATETIME / TIME / DECIMAL / BIGINT）在这里统一转成前端认的形态，
 * 不依赖 Jackson 的全局配置，避免出现 ISO-8601 带 T 带毫秒、decimal 带 6 位尾零等问题。</p>
 */
final class FrontFmt {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter HHMM_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter HHMMSS_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter YYYYMM_FMT = DateTimeFormatter.ofPattern("yyyyMM");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private FrontFmt() {
    }

    // ------------------------------------------------------------ 时间

    static String nowText() {
        return LocalDateTime.now().format(DATETIME_FMT);
    }

    /** 宽松解析：DATE / DATETIME / ISO 字符串 / java.sql.* 都能吃，解析不了返回 null。 */
    static LocalDateTime toDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (value instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate().atStartOfDay();
        }
        if (value instanceof java.sql.Time t) {
            return LocalDate.now().atStartOfDay().with(t.toLocalTime());
        }
        if (value instanceof LocalDate ld) {
            return ld.atStartOfDay();
        }
        if (value instanceof LocalTime lt) {
            return LocalDate.now().atStartOfDay().with(lt);
        }
        if (value instanceof java.util.Date d) {
            return new java.sql.Timestamp(d.getTime()).toLocalDateTime();
        }
        String s = String.valueOf(value).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        s = s.replace('T', ' ').replace('/', '-');
        if (s.length() > 19) {
            s = s.substring(0, 19);
        }
        try {
            if (s.length() == 10) {
                return LocalDate.parse(s, DATE_FMT).atStartOfDay();
            }
            if (s.length() == 16) {
                return LocalDateTime.parse(s + ":00", DATETIME_FMT);
            }
            return LocalDateTime.parse(s, DATETIME_FMT);
        } catch (RuntimeException ignore) {
            return null;
        }
    }

    static LocalDate toDate(Object value) {
        LocalDateTime dt = toDateTime(value);
        return dt == null ? null : dt.toLocalDate();
    }

    /** DATE 列 -> yyyy-MM-dd，空 -> "" */
    static String date(Object value) {
        LocalDate d = toDate(value);
        return d == null ? "" : d.format(DATE_FMT);
    }

    /** DATETIME 列 -> yyyy-MM-dd HH:mm:ss，空 -> ""（前端 String(x).startsWith 依赖空串而不是 null） */
    static String dateTime(Object value) {
        LocalDateTime dt = toDateTime(value);
        return dt == null ? "" : dt.format(DATETIME_FMT);
    }

    /** TIME 列 -> HH:mm */
    static String hhmm(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalTime lt) {
            return lt.format(HHMM_FMT);
        }
        if (value instanceof java.sql.Time t) {
            return t.toLocalTime().format(HHMM_FMT);
        }
        String s = String.valueOf(value).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return "";
        }
        int space = s.indexOf(' ');
        if (space > 0) {
            s = s.substring(space + 1);
        }
        return s.length() >= 5 ? s.substring(0, 5) : s;
    }

    /** 入参时间 -> 写库用的 HH:mm:ss，解析不了返回 null */
    static String hhmmss(Object value) {
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        int space = s.indexOf(' ');
        if (space > 0) {
            s = s.substring(space + 1);
        }
        s = s.replace('T', ' ');
        if (s.length() == 5) {
            s = s + ":00";
        }
        if (s.length() == 8 && s.charAt(2) == ':') {
            return s;
        }
        try {
            return LocalTime.parse(s).format(HHMMSS_FMT);
        } catch (RuntimeException ignore) {
            return null;
        }
    }

    static String yyyymm(LocalDate date) {
        return date == null ? "" : date.format(YYYYMM_FMT);
    }

    // ------------------------------------------------------------ 数值 / 文本

    static Long longOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        String s = String.valueOf(value).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException ignore) {
            try {
                return (long) Double.parseDouble(s);
            } catch (NumberFormatException ignore2) {
                return null;
            }
        }
    }

    static long longOf(Object value, long fallback) {
        Long v = longOf(value);
        return v == null ? fallback : v;
    }

    /** DECIMAL / BIGINT -> 前端数值：整数去 .0，小数保留 */
    static Object num(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal bd) {
            BigDecimal stripped = bd.stripTrailingZeros();
            if (stripped.scale() <= 0) {
                try {
                    return stripped.longValueExact();
                } catch (ArithmeticException ignore) {
                    return bd.doubleValue();
                }
            }
            return bd.doubleValue();
        }
        return value;
    }

    static String str(Object value) {
        if (value == null) {
            return "";
        }
        String s = String.valueOf(value);
        return "null".equalsIgnoreCase(s) ? "" : s;
    }

    static String str(Map<String, Object> row, String column) {
        return row == null ? "" : str(row.get(column));
    }

    static String trimToNull(Object value) {
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        return (s.isEmpty() || "null".equalsIgnoreCase(s)) ? null : s;
    }

    /** 请求体里的字符串数组（workers / photos），脏数据降级成空数组 */
    static List<String> stringList(Object value) {
        List<String> out = new ArrayList<>();
        if (value == null) {
            return out;
        }
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                String s = trimToNull(item);
                if (s != null) {
                    out.add(s);
                }
            }
            return out;
        }
        String s = String.valueOf(value).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return out;
        }
        if (s.startsWith("[") || s.startsWith("\"")) {
            try {
                Object parsed = MAPPER.readValue(s, Object.class);
                if (parsed instanceof Collection<?> collection) {
                    for (Object item : collection) {
                        String item2 = trimToNull(item);
                        if (item2 != null) {
                            out.add(item2);
                        }
                    }
                    return out;
                }
                if (parsed != null) {
                    out.add(String.valueOf(parsed));
                    return out;
                }
            } catch (Exception ignore) {
                // 落到下面按分隔符切
            }
        }
        for (String part : s.split("[,，;；]")) {
            String item = trimToNull(part);
            if (item != null) {
                out.add(item);
            }
        }
        return out;
    }

    static String json(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }

    static String pad3(long value) {
        return String.format("%03d", value);
    }
}
