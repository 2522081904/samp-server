package com.cqgc.samp.web.common;

/**
 * 地块编号与主键互转。
 *
 * <p>前端 mock 用 {@code PLOT-01} 形式的编号，MySQL 里 {@code farm_plot.plot_code}
 * 实际是 {@code P001} 形式。BFF 对外统一用 {@code PLOT-<两位序号>}，
 * 与前端既有页面文案保持一致，内部再映射回 id。
 */
public final class Ids {

    private static final String PREFIX = "PLOT-";

    private Ids() {
    }

    /** 地块 id → 前端编号，如 1 → PLOT-01；null 返回 null */
    public static String plotCode(Long id) {
        if (id == null) {
            return null;
        }
        return PREFIX + String.format("%02d", id);
    }

    /**
     * 前端编号 → 地块 id。认 {@code "PLOT-01"}、{@code "plot-1"}、{@code "01"}、{@code "1"}。
     * 解析不出来返回 null（调用方按 40401 处理）。
     */
    public static Long plotId(String code) {
        if (code == null) {
            return null;
        }
        String s = code.trim();
        if (s.isEmpty()) {
            return null;
        }
        String upper = s.toUpperCase();
        if (upper.startsWith(PREFIX)) {
            s = s.substring(PREFIX.length());
            if (s.isEmpty()) {
                return null;
            }
        }
        try {
            long value = Long.parseLong(s);
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
