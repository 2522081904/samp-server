package com.cqgc.samp.web.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JdbcTemplate 行 → 前端契约行。
 *
 * <p>本工程的 DAO 层统一用 JdbcTemplate 返回 {@link LinkedHashMap}，列名是
 * snake_case（{@code plot_name}）。前端要的是 camelCase（{@code plotName}），
 * 且以 {@code _json} 结尾的列（{@code tags_json}、{@code boundary_json}）需要
 * 解析成 List/Map 并把键名去掉后缀。所有映射都收敛到本类，避免每个端点各写一遍。
 *
 * <p>约定：{@code null} 值原样保留（前端要靠 null 区分「没有值」和「空串」）。
 */
@Slf4j
public final class Rows {

    /** 与 Spring 容器内共享的 ObjectMapper 解耦：这里只做纯 JSON 解析，不需要日期格式配置 */
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String JSON_SUFFIX = "_json";

    private Rows() {
    }

    /** 单行转换；入参 null 返回 null */
    public static Map<String, Object> toFront(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>(Math.max(16, row.size() * 2));
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            String column = entry.getKey();
            Object value = entry.getValue();
            if (column == null) {
                continue;
            }
            String lower = column.toLowerCase();
            if (lower.endsWith(JSON_SUFFIX)) {
                String key = camel(lower.substring(0, lower.length() - JSON_SUFFIX.length()));
                out.put(key, parseJson(value));
            } else {
                // 列名大小写不敏感（MySQL 在部分配置下会返回大写列名）
                out.put(camel(lower), value);
            }
        }
        return out;
    }

    /** 多行转换；入参 null 或空返回空列表 */
    public static List<Map<String, Object>> toFrontList(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return new ArrayList<>();
        }
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            out.add(toFront(row));
        }
        return out;
    }

    /**
     * 单值取列的便捷方法（转换前的原始列名），不存在返回 null。
     * 供各端点从原始行里取 id 等标量，避免先 toFront 再回头查。
     */
    public static Object get(Map<String, Object> row, String column) {
        if (row == null || column == null) {
            return null;
        }
        if (row.containsKey(column)) {
            return row.get(column);
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (column.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    /** 取 Long，兼容 Integer/BigInteger/String */
    public static Long getLong(Map<String, Object> row, String column) {
        Object value = get(row, column);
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

    /** 取 String，null 保持 null */
    public static String getString(Map<String, Object> row, String column) {
        Object value = get(row, column);
        return value == null ? null : value.toString();
    }

    // ---------------------------------------------------------------- 内部

    /**
     * snake_case → camelCase。已经不含下划线的列名原样返回（小写化）。
     */
    private static String camel(String lowerSnake) {
        if (lowerSnake.indexOf('_') < 0) {
            return lowerSnake;
        }
        StringBuilder sb = new StringBuilder(lowerSnake.length());
        boolean upperNext = false;
        for (int i = 0; i < lowerSnake.length(); i++) {
            char c = lowerSnake.charAt(i);
            if (c == '_') {
                upperNext = true;
                continue;
            }
            if (upperNext) {
                sb.append(Character.toUpperCase(c));
                upperNext = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 解析 {@code _json} 列。DB 里可能是 JSON 字符串、已经是 List/Map（驱动自动解），
     * 也可能是 null/空串。解析失败时降级返回原始字符串并打 warn，不让整个列表 500。
     */
    private static Object parseJson(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Map || value instanceof List) {
            return value;
        }
        String text = value.toString().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readValue(text, Object.class);
        } catch (Exception e) {
            log.warn("Rows: JSON 列解析失败，按原始字符串返回: {}", truncate(text), e);
            return value;
        }
    }

    private static String truncate(String text) {
        return text.length() <= 120 ? text : text.substring(0, 120) + "...";
    }

    /** 空 Map 常量，供端点返回「查不到」时用 */
    public static Map<String, Object> emptyRow() {
        return Collections.emptyMap();
    }
}
