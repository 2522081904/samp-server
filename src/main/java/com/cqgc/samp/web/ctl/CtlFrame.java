package com.cqgc.samp.web.ctl;

import java.math.BigDecimal;
import java.util.function.Function;

/**
 * ctl 模块的行值转换工具（故意做成包私有，不进 {@code web/common}）。
 *
 * <p>三件事都必须在这里做完，不能让 Jackson 兜底：
 * <ol>
 *   <li>时间列：DAO 已用 {@code DATE_FORMAT} 取成字符串，这里只兜 null → 空串
 *       （前端 {@code ControlPanel.vue:334} 对 updatedAt 直接当文本用）；</li>
 *   <li>布尔列：{@code TINYINT(1)} 驱动会给 Integer/Long，必须转成 true/false；</li>
 *   <li>前端 id：取 {@code biz_id}，数字串转 Long 与 spec.json 的 {@code id: 1} 一致。</li>
 * </ol>
 */
final class CtlFrame {

    private CtlFrame() {
    }

    /** 字符串列：null → 空串（前端对时间/备注类字段有 .slice() 之类调用） */
    static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    /** 去掉首尾空白的字符串列，null → 空串 */
    static String trim(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    /** 整数列（BIGINT / INT），null 或不可解析 → null */
    static Long lng(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 整数列，缺省值兜底（duration / priority 之类） */
    static long lng(Object value, long fallback) {
        Long parsed = lng(value);
        return parsed == null ? fallback : parsed;
    }

    /** 小数列（DECIMAL(18,6)）：转 double 去掉补零，输出 35.6 而不是 35.600000 */
    static Double dbl(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.doubleValue();
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 布尔列（TINYINT(1)）→ true/false */
    static boolean bool(Object value) {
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
        return "1".equals(text) || "true".equalsIgnoreCase(text) || "Y".equalsIgnoreCase(text);
    }

    /**
     * 前端 id：{@code biz_id} 是数字串时输出 Long（与 spec.json 的 {@code id: 1} 一致），
     * 非数字（例如将来手工写入的业务编号）原样输出字符串。
     */
    static Object id(Object bizId) {
        String text = trim(bizId);
        if (text.isEmpty()) {
            return null;
        }
        if (text.length() <= 18 && text.chars().allMatch(Character::isDigit)) {
            return Long.parseLong(text);
        }
        return text;
    }

    /**
     * 中文名三选一：库里的冗余列优先（种子数据是权威快照），
     * 为空时用字典按 code 派生，字典也缺就原样返回 code。
     */
    static String nameOf(Object storedName, Object code, Function<String, String> dict) {
        String stored = trim(storedName);
        if (!stored.isEmpty()) {
            return stored;
        }
        String raw = trim(code);
        if (raw.isEmpty()) {
            return "";
        }
        String derived = dict.apply(raw);
        return derived == null ? raw : derived;
    }
}
