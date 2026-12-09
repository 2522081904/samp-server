package com.cqgc.samp.web.iot;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 环境时序数据的确定性生成算法。
 *
 * <p>本模块的 {@code /iot/history} 需要返回 7×24 的采样点，但 20 张 {@code bff_*} 表里
 * 没有遥测表；legacy 的 {@code iot_telemetry} 只有 579 行、8 台设备、3 个指标码，
 * 且时间范围是 2026-11-30 ~ 2026-12-02，与前端窗口（2026-11-10 ~ 2026-11-16）完全不重叠。
 * 因此这里按 {@code agri-web/src/mock/db.js} 的原始算法（日内正弦 + 天级正弦 + 设备个体偏移）
 * 在服务端复算，输出与 mock 快照逐字段一致，保证切后端后曲线不断层。
 *
 * <p>算法由设备编码推导稳定哈希，所以同一台设备任何时候复算结果都相同，不需要落库。
 */
public final class Telemetry {

    /** 契约支持的采样间隔（分钟） */
    public static final int[] INTERVALS = {30, 60, 120, 240};

    private static final long MINUTE_MS = 60_000L;
    private static final long DAY_MS = 86_400_000L;
    private static final long STEP_MS = 30 * MINUTE_MS;
    private static final ZoneOffset BEIJING = ZoneOffset.ofHours(8);
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 时序窗口起点：2026-11-10 00:00:00（东八区） */
    public static final long START_MS = parse("2026-11-10 00:00:00");
    /** 时序窗口终点：2026-11-16 23:30:00 */
    public static final long END_MS = parse("2026-11-16 23:30:00");
    /** mock 的「当前时刻」常量，实时数据与设备最新采样都对齐到它，而不是系统时钟 */
    public static final long NOW_MS = parse("2026-11-16 18:30:00");
    /** 实时接口的 updatedAt 文案 */
    public static final String NOW_TEXT = format(NOW_MS);

    private Telemetry() {
    }

    /** 是否受支持的采样间隔 */
    public static boolean supports(int interval) {
        for (int candidate : INTERVALS) {
            if (candidate == interval) {
                return true;
            }
        }
        return false;
    }

    /** 解析 {@code yyyy-MM-dd HH:mm:ss} / {@code yyyy-MM-dd}（按东八区），失败返回 -1 */
    public static long parse(String text) {
        if (text == null) {
            return -1L;
        }
        String value = text.trim().replace('T', ' ');
        if (value.isEmpty()) {
            return -1L;
        }
        try {
            if (value.length() <= 10) {
                return LocalDateTime.parse(value + " 00:00:00", FORMATTER).toInstant(BEIJING).toEpochMilli();
            }
            String normalized = value.length() > 19 ? value.substring(0, 19) : value;
            if (normalized.length() < 19) {
                normalized = normalized + " 00:00:00".substring(normalized.length() - 10);
            }
            return LocalDateTime.parse(normalized, FORMATTER).toInstant(BEIJING).toEpochMilli();
        } catch (Exception e) {
            return -1L;
        }
    }

    /** 时间戳 → {@code yyyy-MM-dd HH:mm:ss}（东八区） */
    public static String format(long timestamp) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), BEIJING).format(FORMATTER);
    }

    /**
     * 设备最新一次采样（对齐到 30 分钟桶）。
     *
     * @param code     设备编码
     * @param category 设备分类（ACTUATOR 会多一个 running）
     */
    public static Map<String, Object> latest(String code, String category) {
        long bucket = Math.floorDiv(NOW_MS, STEP_MS) * STEP_MS;
        return point(code, category, bucket);
    }

    /**
     * 生成设备在窗口内的历史采样点。
     *
     * @param code     设备编码
     * @param category 设备分类
     * @param fromMs   起始时间戳
     * @param toMs     结束时间戳
     * @param interval 采样间隔（分钟）
     */
    public static List<Map<String, Object>> history(String code, String category,
                                                    long fromMs, long toMs, int interval) {
        int step = interval <= 0 ? 60 : interval;
        long stepMs = step * MINUTE_MS;
        long startMs = (long) (Math.ceil((double) fromMs / stepMs)) * stepMs;
        List<Map<String, Object>> points = new ArrayList<>();
        for (long timestamp = startMs; timestamp <= toMs; timestamp += stepMs) {
            if (timestamp < START_MS || timestamp > END_MS) {
                continue;
            }
            points.add(point(code, category, timestamp));
        }
        return points;
    }

    /** 单点采样：日内正弦（凌晨 6 点最低）+ 天级正弦（7 天周期）+ 设备个体偏移 */
    public static Map<String, Object> point(String code, String category, long timestamp) {
        LocalDateTime beijing = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), BEIJING);
        long seed = deviceSeed(code);
        double offset = (seed % 97) / 97.0;
        double hour = beijing.getHour() + beijing.getMinute() / 60.0;
        long dayIndex = Math.floorDiv(timestamp - START_MS, DAY_MS);
        double daily = Math.sin(((hour - 6) / 24.0) * Math.PI * 2);
        double dayWave = Math.sin(((Math.floorMod(dayIndex, 7) + 1) / 7.0) * Math.PI * 2 + offset);

        Map<String, Object> point = new LinkedHashMap<>(16);
        point.put("time", format(timestamp));
        point.put("temperature", round(18.2 + offset * 2.4 + daily * 4.1 + dayWave * 0.7, 1));
        point.put("humidity", round(71 - daily * 11.5 + offset * 3.2, 1));
        point.put("light", Math.round(Math.max(0, Math.sin(((hour - 6.5) / 12.0) * Math.PI)) * (26000 + offset * 8000)));
        point.put("co2", Math.round(430 + Math.sin(((hour - 4) / 24.0) * Math.PI * 2) * 58 + offset * 42));
        point.put("soilMoisture", round(24 + offset * 4 + dayWave * 1.6 - daily * 0.8, 1));
        point.put("soilTemperature", round(15.6 + offset * 1.8 + daily * 3.2 + dayWave * 0.5, 1));
        point.put("ph", round(6.4 + offset * 0.22, 2));
        point.put("ec", round(1.4 + offset * 0.35, 2));
        point.put("windSpeed", round(1.2 + offset * 1.5 + Math.abs(daily) * 0.8, 1));
        if ("ACTUATOR".equals(category)) {
            // 执行设备额外给出运行态：白天工作时段按固定规律启停（与 mock 一致）
            boolean running = hour >= 8 && hour < 18 && (dayIndex + seed) % 4 != 0;
            point.put("running", running ? 1 : 0);
        }
        return point;
    }

    /** 由设备编码推导稳定哈希（0 ~ 1000002），作为个体差异因子 */
    public static long deviceSeed(String code) {
        long hash = 0;
        if (code == null) {
            return hash;
        }
        for (int index = 0; index < code.length(); index++) {
            hash = (hash * 31 + code.charAt(index)) % 1000003L;
        }
        return hash;
    }

    /** 保留小数位（与 mock 的 Math.round(v * 10^d) / 10^d 一致） */
    public static double round(double value, int digits) {
        double factor = Math.pow(10, digits);
        return Math.round(value * factor) / factor;
    }
}
