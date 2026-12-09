package com.cqgc.samp.web.alarm;

import java.math.BigDecimal;

/**
 * alarm 模块的行值转换（包私有）。
 *
 * <p>与 ctl 模块同款约定：时间列由 DAO 的 {@code DATE_FORMAT} 取成字符串，
 * 这里只把 null 变空串（{@code bff_alarm.handled_at} 有 3 行为 NULL，
 * 前端 {@code AlertHandle.vue} 直接渲染该字段，不能出现 {@code null} 或 ISO 带 T 的时间）。
 */
final class AlarmFrame {

    private AlarmFrame() {
    }

    static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    static String trim(Object value) {
        return value == null ? "" : value.toString().trim();
    }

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
        return "1".equals(text) || "true".equalsIgnoreCase(text);
    }

    /** 前端 id：取 biz_id，数字串输出 Long（与 spec.json 的 {@code id: 60} 一致） */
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
}
