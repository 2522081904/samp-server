package com.cqgc.samp.web.gis;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 地块几何相关的工具：边界校验、多边形面积、中心点、JSON 解析与序列化。
 *
 * <p>算法与前端 mock 的 {@code computePolygonAreaMu} 完全一致（经纬度先折算成米，再用鞋带公式），
 * 保证同一块地在切换前后面积不会跳变。
 */
public final class Geo {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 每亩对应的平方米数（1 亩 ≈ 666.6667 ㎡） */
    private static final double SQUARE_METERS_PER_MU = 666.6667;

    private Geo() {
    }

    /**
     * 校验边界点数组。
     *
     * @return 校验失败时的提示文案；通过时返回 {@code null}
     */
    public static String validateBoundary(Object boundary) {
        if (!(boundary instanceof List<?> points) || points.size() < 3) {
            return "边界至少需要 3 个坐标点";
        }
        for (Object point : points) {
            if (!(point instanceof List<?> pair) || pair.size() < 2) {
                return "边界点格式应为 [经度, 纬度]";
            }
            Double lng = toDouble(pair.get(0));
            Double lat = toDouble(pair.get(1));
            if (lng == null || lat == null) {
                return "边界点坐标必须为数字";
            }
            if (lng < 73 || lng > 136 || lat < 3 || lat > 54) {
                return "边界点坐标超出国内合理范围";
            }
        }
        return null;
    }

    /**
     * 把请求里的边界点规范成 {@code [[lng, lat], ...]}（数值化，去掉多余小数位）。
     *
     * <p>调用前必须已通过 {@link #validateBoundary}。
     */
    public static List<List<Double>> normalizeBoundary(Object boundary) {
        List<List<Double>> normalized = new ArrayList<>();
        if (!(boundary instanceof List<?> points)) {
            return normalized;
        }
        for (Object point : points) {
            List<?> pair = (List<?>) point;
            List<Double> value = new ArrayList<>(2);
            value.add(toDouble(pair.get(0)));
            value.add(toDouble(pair.get(1)));
            normalized.add(value);
        }
        return normalized;
    }

    /**
     * 多边形面积（亩）：先按纬度把经纬度差折算成米，再用鞋带公式取面积。
     *
     * @param boundary 闭合或非闭合都可以（内部按 {@code (i+1) % n} 收尾）
     */
    public static double polygonAreaMu(List<List<Double>> boundary) {
        int size = boundary == null ? 0 : boundary.size();
        if (size < 3) {
            return 0.0;
        }
        double latitudeSum = 0;
        for (List<Double> point : boundary) {
            latitudeSum += point.get(1);
        }
        double averageLat = latitudeSum / size;
        double metersPerLng = 111320 * Math.cos(averageLat * Math.PI / 180);
        double metersPerLat = 110540;
        double doubleArea = 0;
        for (int index = 0; index < size; index++) {
            List<Double> current = boundary.get(index);
            List<Double> next = boundary.get((index + 1) % size);
            double x1 = current.get(0) * metersPerLng;
            double y1 = current.get(1) * metersPerLat;
            double x2 = next.get(0) * metersPerLng;
            double y2 = next.get(1) * metersPerLat;
            doubleArea += x1 * y2 - x2 * y1;
        }
        return Math.abs(doubleArea / 2) / SQUARE_METERS_PER_MU;
    }

    /** 多边形中心点：各点经纬度的算术平均，保留 6 位小数 */
    public static List<Double> center(List<List<Double>> boundary) {
        List<Double> center = new ArrayList<>(2);
        if (boundary == null || boundary.isEmpty()) {
            center.add(0.0);
            center.add(0.0);
            return center;
        }
        double lngSum = 0;
        double latSum = 0;
        for (List<Double> point : boundary) {
            lngSum += point.get(0);
            latSum += point.get(1);
        }
        center.add(round(lngSum / boundary.size(), 6));
        center.add(round(latSum / boundary.size(), 6));
        return center;
    }

    /** 保留小数位 */
    public static double round(double value, int digits) {
        double factor = Math.pow(10, digits);
        return Math.round(value * factor) / factor;
    }

    /** 解析库里的 JSON 文本列（{@code center_json} / {@code boundary_json}），失败返回空列表 */
    public static Object parseJson(String text) {
        if (text == null || text.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return MAPPER.readValue(text, Object.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** 序列化成紧凑 JSON 文本写回库 */
    public static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("地块几何数据序列化失败", e);
        }
    }

    /** 数字化：接受 Number 与数字字符串，其它返回 null */
    private static Double toDouble(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Double.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 地块几何的默认空结构（库列为空时兜底） */
    public static Map<String, Object> emptyGeometry() {
        return new LinkedHashMap<>();
    }
}
