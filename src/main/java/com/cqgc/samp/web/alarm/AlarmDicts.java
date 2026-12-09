package com.cqgc.samp.web.alarm;

import java.util.List;
import java.util.Map;

/**
 * alarm 模块私有字典（只补基座 {@code Dicts} 缺的码，不改 {@code Dicts} 本身）。
 *
 * <p>基座已有 {@code Dicts.alarmLevelName / alarmStatusName / alarmTypeName}，
 * 覆盖了种子数据里的全部 7 种告警类型；唯独「人工上报」({@code MANUAL}) 只存在于
 * BFF 新增告警这条链路（{@code mock/handlers/alarm.js} 的 POST /alarms 默认值），
 * 种子表里没有对应行，因此在这里补齐。
 */
final class AlarmDicts {

    private AlarmDicts() {
    }

    /** 告警类型补充码：MANUAL = 人工上报（BFF POST /alarms 的默认类型） */
    private static final Map<String, String> TYPE_EXTRA = Map.of(
            "MANUAL", "人工上报");

    /**
     * 统计口径的固定顺序。
     *
     * <p>{@code spec.json} A19b 的 byLevel/byStatus 不是按数量倒序，而是按等级/状态固有次序
     * （CRITICAL18 排在 MAJOR26 前面），必须显式指定，不能用 {@code ORDER BY value DESC}。
     */
    static final List<String> LEVEL_ORDER = List.of("CRITICAL", "MAJOR", "MINOR");
    static final List<String> STATUS_ORDER = List.of("PENDING", "CONFIRMED", "RESOLVED", "IGNORED");

    /** 告警类型 → 中文名：先查本模块补充码（MANUAL），未命中落回基座 {@code Dicts.alarmTypeName} */
    static String typeNameOrCode(String type) {
        if (type == null) {
            return null;
        }
        String trimmed = type.trim();
        if (trimmed.isEmpty()) {
            return type;
        }
        String extra = TYPE_EXTRA.get(trimmed);
        return extra != null ? extra : com.cqgc.samp.web.common.Dicts.alarmTypeName(trimmed);
    }

    /** 处置接口允许的目标状态（PENDING 只能通过新建产生，不能手工回退） */
    static boolean isHandleStatus(String status) {
        return "CONFIRMED".equals(status) || "RESOLVED".equals(status) || "IGNORED".equals(status);
    }

    /** 已终结状态：再次提交处置要被拒（40901） */
    static boolean isFinal(String status) {
        return "RESOLVED".equals(status) || "IGNORED".equals(status);
    }
}
