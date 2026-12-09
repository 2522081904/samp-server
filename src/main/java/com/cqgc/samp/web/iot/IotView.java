package com.cqgc.samp.web.iot;

import com.cqgc.samp.web.common.Rows;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code bff_*} 行 → 前端契约对象。
 *
 * <p>为什么不直接用基座的 {@link Rows#toFront}：那个方法只把 snake_case 转成 camelCase
 * 并把 {@code _json} 列解析成对象，时间列仍是 {@link java.sql.Timestamp}、布尔列仍是
 * {@code 0/1}。前端契约要求 {@code lastSeen} 是 {@code "2026-11-16 18:28:00"} 字符串、
 * {@code online} 是 {@code true} 布尔、{@code triggerValue} 是 {@code 35.6} 而不是
 * {@code 35.600000}，所以设备/告警/指令三类行在这里逐字段显式构造，
 * 顺带把库里的 {@code biz_id}/{@code create_time} 等内部列挡在前端之外。
 */
public final class IotView {

    private IotView() {
    }

    /**
     * 设备台账行（21 个字段，与前端 mock 的设备对象键序一致）。
     *
     * @param row {@code bff_device} 原始行
     */
    public static Map<String, Object> device(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(32);
        out.put("id", Fields.intValue(Rows.get(row, "id")));
        out.put("code", Fields.text(Rows.get(row, "code")));
        out.put("name", Fields.text(Rows.get(row, "name")));
        out.put("type", Fields.text(Rows.get(row, "type")));
        out.put("typeName", Fields.text(Rows.get(row, "type_name")));
        out.put("category", Fields.text(Rows.get(row, "category")));
        out.put("categoryName", Fields.text(Rows.get(row, "category_name")));
        out.put("status", Fields.text(Rows.get(row, "status")));
        out.put("statusName", Fields.text(Rows.get(row, "status_name")));
        out.put("online", Fields.bool(Rows.get(row, "online")));
        out.put("lastSeen", Fields.dateTime(Rows.get(row, "last_seen")));
        out.put("plotId", Fields.text(Rows.get(row, "plot_id")));
        out.put("plotName", Fields.text(Rows.get(row, "plot_name")));
        out.put("crop", Fields.text(Rows.get(row, "crop")));
        out.put("firmware", Fields.text(Rows.get(row, "firmware")));
        out.put("installDate", Fields.date(Rows.get(row, "install_date")));
        out.put("signal", Fields.intValue(Rows.get(row, "signal")));
        out.put("ip", Fields.text(Rows.get(row, "ip")));
        out.put("manufacturer", Fields.text(Rows.get(row, "manufacturer")));
        out.put("lastMaintainAt", Fields.date(Rows.get(row, "last_maintain_at")));
        return out;
    }

    /**
     * 告警行（设备详情里的 recentAlarms 元素，21 个字段）。
     * {@code handledAt}/{@code handledBy}/{@code handleRemark} 未处置时库里是 null，契约要空串。
     */
    public static Map<String, Object> alarm(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(32);
        out.put("id", Fields.intValue(Rows.get(row, "id")));
        out.put("alarmNo", Fields.text(Rows.get(row, "alarm_no")));
        out.put("level", Fields.text(Rows.get(row, "level")));
        out.put("levelName", Fields.text(Rows.get(row, "level_name")));
        out.put("type", Fields.text(Rows.get(row, "type")));
        out.put("typeName", Fields.text(Rows.get(row, "type_name")));
        out.put("content", Fields.text(Rows.get(row, "content")));
        out.put("deviceCode", Fields.text(Rows.get(row, "device_code")));
        out.put("deviceName", Fields.text(Rows.get(row, "device_name")));
        out.put("plotId", Fields.text(Rows.get(row, "plot_id")));
        out.put("plotName", Fields.text(Rows.get(row, "plot_name")));
        out.put("metric", Fields.text(Rows.get(row, "metric")));
        out.put("triggerValue", Fields.decimal(Rows.get(row, "trigger_value")));
        out.put("threshold", Fields.intValue(Rows.get(row, "threshold")));
        out.put("unit", Fields.text(Rows.get(row, "unit")));
        out.put("status", Fields.text(Rows.get(row, "status")));
        out.put("statusName", Fields.text(Rows.get(row, "status_name")));
        out.put("createdAt", Fields.dateTime(Rows.get(row, "created_at")));
        out.put("handledBy", Fields.text(Rows.get(row, "handled_by")));
        out.put("handledAt", Fields.dateTime(Rows.get(row, "handled_at")));
        out.put("handleRemark", Fields.text(Rows.get(row, "handle_remark")));
        return out;
    }

    /**
     * 控制指令行（设备详情里的 recentCommands 元素，16 个字段）。
     */
    public static Map<String, Object> command(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(32);
        out.put("id", Fields.intValue(Rows.get(row, "id")));
        out.put("logNo", Fields.text(Rows.get(row, "log_no")));
        out.put("requestId", Fields.text(Rows.get(row, "request_id")));
        out.put("deviceCode", Fields.text(Rows.get(row, "device_code")));
        out.put("deviceName", Fields.text(Rows.get(row, "device_name")));
        out.put("plotName", Fields.text(Rows.get(row, "plot_name")));
        out.put("action", Fields.text(Rows.get(row, "action")));
        out.put("actionName", Fields.text(Rows.get(row, "action_name")));
        out.put("operator", Fields.text(Rows.get(row, "operator")));
        out.put("source", Fields.text(Rows.get(row, "source")));
        out.put("sourceName", Fields.text(Rows.get(row, "source_name")));
        out.put("status", Fields.text(Rows.get(row, "status")));
        out.put("statusName", Fields.text(Rows.get(row, "status_name")));
        out.put("result", Fields.text(Rows.get(row, "result")));
        out.put("createdAt", Fields.dateTime(Rows.get(row, "created_at")));
        out.put("finishedAt", Fields.dateTime(Rows.get(row, "finished_at")));
        return out;
    }

    /** 地块的最小投影：实时监测只需要 plotId/plotName/crop/areaMu/updatedAt */
    public static Map<String, Object> plotBrief(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(12);
        out.put("plotId", Fields.text(Rows.get(row, "code")));
        out.put("plotName", Fields.text(Rows.get(row, "name")));
        out.put("crop", Fields.text(Rows.get(row, "crop")));
        out.put("areaMu", Fields.decimal(Rows.get(row, "area_mu")));
        out.put("updatedAt", Fields.dateTime(Rows.get(row, "updated_at")));
        return out;
    }
}
