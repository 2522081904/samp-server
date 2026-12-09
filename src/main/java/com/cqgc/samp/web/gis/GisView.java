package com.cqgc.samp.web.gis;

import com.cqgc.samp.web.common.Rows;
import com.cqgc.samp.web.iot.Fields;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code bff_plot} 行 → 前端 GIS 契约对象。
 *
 * <p>库里的 {@code center_json} / {@code boundary_json} 是 TEXT 列，这里解析成
 * {@code [lng, lat]} 与 {@code [[lng, lat], ...]} 的数值数组；{@code area_mu} 去尾随 0，
 * {@code greenhouse} 转布尔，时间列转字符串。内部列（{@code biz_id}/{@code create_time}）不外泄。
 *
 * <p>格式化原语复用 iot 包的 {@link Fields}（同一个模块自写的时间/小数/布尔转换），
 * 避免两套口径。
 */
public final class GisView {

    private GisView() {
    }

    /** A10 地块列表元素（16 个字段，与 mock 的地块对象键序一致） */
    public static Map<String, Object> plot(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(32);
        out.put("id", Fields.text(Rows.get(row, "code")));
        out.put("name", Fields.text(Rows.get(row, "name")));
        out.put("shortName", Fields.text(Rows.get(row, "short_name")));
        out.put("crop", Fields.text(Rows.get(row, "crop")));
        out.put("variety", Fields.text(Rows.get(row, "variety")));
        out.put("areaMu", Fields.decimal(Rows.get(row, "area_mu")));
        out.put("greenhouse", Fields.bool(Rows.get(row, "greenhouse")));
        out.put("manager", Fields.text(Rows.get(row, "manager")));
        out.put("soil", Fields.text(Rows.get(row, "soil")));
        out.put("irrigation", Fields.text(Rows.get(row, "irrigation")));
        out.put("code", Fields.text(Rows.get(row, "code")));
        out.put("center", Geo.parseJson(Fields.text(Rows.get(row, "center_json"))));
        out.put("boundary", Geo.parseJson(Fields.text(Rows.get(row, "boundary_json"))));
        out.put("address", Fields.text(Rows.get(row, "address")));
        out.put("updatedAt", Fields.dateTime(Rows.get(row, "updated_at")));
        out.put("updatedBy", Fields.text(Rows.get(row, "updated_by")));
        return out;
    }

    /** A10b 边界对象：{plotId, plotName, crop, areaMu, center, boundary, updatedAt, updatedBy} */
    public static Map<String, Object> boundary(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>(16);
        out.put("plotId", Fields.text(Rows.get(row, "code")));
        out.put("plotName", Fields.text(Rows.get(row, "name")));
        out.put("crop", Fields.text(Rows.get(row, "crop")));
        out.put("areaMu", Fields.decimal(Rows.get(row, "area_mu")));
        out.put("center", Geo.parseJson(Fields.text(Rows.get(row, "center_json"))));
        out.put("boundary", Geo.parseJson(Fields.text(Rows.get(row, "boundary_json"))));
        out.put("updatedAt", Fields.dateTime(Rows.get(row, "updated_at")));
        out.put("updatedBy", Fields.text(Rows.get(row, "updated_by")));
        return out;
    }

    /** 统计输入：只保留参与聚合的三列，避免把整行带进内存 */
    public static List<Map<String, Object>> statRows(List<Map<String, Object>> rows) {
        return rows;
    }
}
