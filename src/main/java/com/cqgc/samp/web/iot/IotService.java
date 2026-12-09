package com.cqgc.samp.web.iot;

import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.PageArgs;
import com.cqgc.samp.web.common.Rows;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 物联网模块的业务逻辑（设备台账 / 设备详情 / 实时监测 / 历史时序）。
 *
 * <p>三条复合字段的取数口径：
 * <ul>
 *   <li>{@code metrics}：环境采样。库里没有 {@code bff_telemetry}，legacy 的
 *       {@code iot_telemetry} 与前端窗口不重叠，所以由 {@link Telemetry} 按 mock 的
 *       确定性算法复算（详见该类注释与自检报告）。</li>
 *   <li>{@code recentAlarms} / {@code recentCommands}：真读 {@code bff_alarm} 与
 *       {@code bff_control_log}，各取最近 5 条。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class IotService {

    /** 设备详情里告警/指令各带最近几条（与 mock 的 slice(0,5) 对齐） */
    private static final int RECENT_LIMIT = 5;

    private final IotDao iotDao;

    /** A03 设备台账分页 */
    public FrontPage<Map<String, Object>> listDevices(String keyword, String type, String status,
                                                      String plotId, String category,
                                                      Integer pageParam, Integer sizeParam) {
        PageArgs page = PageArgs.of(pageParam, sizeParam);
        List<Map<String, Object>> rows = iotDao.listDevices(
                keyword, type, status, plotId, category, page.getOffset(), page.getLimit());
        long total = iotDao.countDevices(keyword, type, status, plotId, category);
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(IotView.device(row));
        }
        return FrontPage.of(list, total, page.getPage(), page.getSize());
    }

    /** A03b 设备详情：台账字段 + metrics + recentAlarms + recentCommands */
    public Map<String, Object> deviceDetail(String code) {
        Map<String, Object> row = iotDao.findDevice(code);
        if (row == null) {
            throw notFoundDevice(code.trim());
        }
        Map<String, Object> detail = IotView.device(row);
        String deviceCode = Rows.getString(row, "code");
        String category = Rows.getString(row, "category");
        detail.put("metrics", Telemetry.latest(deviceCode, category));

        List<Map<String, Object>> alarms = new ArrayList<>();
        for (Map<String, Object> alarm : iotDao.recentAlarms(deviceCode, RECENT_LIMIT)) {
            alarms.add(IotView.alarm(alarm));
        }
        detail.put("recentAlarms", alarms);

        List<Map<String, Object>> commands = new ArrayList<>();
        for (Map<String, Object> command : iotDao.recentCommands(deviceCode, RECENT_LIMIT)) {
            commands.add(IotView.command(command));
        }
        detail.put("recentCommands", commands);
        return detail;
    }

    /**
     * A06 实时环境数据。
     *
     * <p>基准采样取该地块上的温湿度设备（TH）；没有 TH 时退到任意传感器，再退到第一台设备，
     * 与 mock 的三级兜底一致。执行设备的 {@code metrics} 在基准采样之上补一个布尔
     * {@code running}（前端用 {@code v-if="device.metrics.running"} 渲染开关态，
     * 数字 0/1 会让「关机」也显示成开启）。
     */
    public Map<String, Object> realtime(String plotId) {
        String key = plotId == null ? "" : plotId.trim();
        Map<String, Object> plot = key.isEmpty() ? iotDao.firstPlot() : iotDao.findPlot(key);
        if (plot == null) {
            throw notFoundPlot(key);
        }
        String code = Rows.getString(plot, "code");
        List<Map<String, Object>> rows = iotDao.listDevicesOfPlot(code);

        Map<String, Object> baseRow = pickBaseDevice(rows);
        Map<String, Object> baseMetrics = baseRow == null
                ? new LinkedHashMap<>()
                : Telemetry.latest(Rows.getString(baseRow, "code"), Rows.getString(baseRow, "category"));

        List<Map<String, Object>> devices = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> device = IotView.device(row);
            Map<String, Object> metrics = new LinkedHashMap<>(baseMetrics);
            if ("ACTUATOR".equals(Rows.getString(row, "category"))) {
                Map<String, Object> own = Telemetry.latest(
                        Rows.getString(row, "code"), Rows.getString(row, "category"));
                Object running = own.get("running");
                metrics.put("running", running instanceof Number number && number.doubleValue() != 0);
            }
            device.put("metrics", metrics);
            devices.add(device);
        }

        Map<String, Object> data = new LinkedHashMap<>(16);
        data.put("plotId", code);
        data.put("plotName", Fields.text(Rows.get(plot, "name")));
        data.put("crop", Fields.text(Rows.get(plot, "crop")));
        data.put("areaMu", Fields.decimal(Rows.get(plot, "area_mu")));
        data.put("updatedAt", Telemetry.NOW_TEXT);
        data.put("metrics", baseMetrics);
        data.put("devices", devices);
        return data;
    }

    /**
     * A07 历史时序数据。
     *
     * <p>参数口径照 mock：{@code deviceCode} 必填；{@code interval} 传了就必须在 30/60/120/240
     * 之内（否则 40001），没传按 60；{@code from}/{@code to} 缺省为「窗口终点前一整天 ~ 窗口终点」。
     * 返回的 {@code from}/{@code to} 是实际首个/末个采样点的时间，不是入参回显。
     */
    public Map<String, Object> history(String deviceCode, String intervalText, String fromText, String toText) {
        String code = deviceCode == null ? "" : deviceCode.trim();
        if (code.isEmpty()) {
            throw BizException.param("缺少 deviceCode 参数");
        }
        Map<String, Object> row = iotDao.findDevice(code);
        if (row == null) {
            throw notFoundDevice(code);
        }
        String deviceCodeValue = Rows.getString(row, "code");
        String category = Rows.getString(row, "category");

        int interval = 60;
        String rawInterval = intervalText == null ? "" : intervalText.trim();
        if (!rawInterval.isEmpty()) {
            interval = parseInterval(rawInterval);
            if (!Telemetry.supports(interval)) {
                throw BizException.param("interval 仅支持 30/60/120/240 分钟");
            }
        }

        long fromMs = Telemetry.parse(fromText);
        long toMs = Telemetry.parse(toText);
        if (fromMs < 0) {
            fromMs = Telemetry.END_MS - 86_400_000L;
        }
        if (toMs < 0) {
            toMs = Telemetry.END_MS;
        }
        List<Map<String, Object>> points = Telemetry.history(deviceCodeValue, category, fromMs, toMs, interval);

        Object firstTime = points.isEmpty() ? null : points.get(0).get("time");
        Object lastTime = points.isEmpty() ? null : points.get(points.size() - 1).get("time");

        Map<String, Object> data = new LinkedHashMap<>(16);
        data.put("deviceCode", deviceCodeValue);
        data.put("deviceName", Rows.getString(row, "name"));
        data.put("plotId", Rows.getString(row, "plot_id"));
        data.put("plotName", Rows.getString(row, "plot_name"));
        data.put("metric", "environment");
        data.put("interval", interval);
        data.put("from", firstTime == null ? blank(fromText) : firstTime);
        data.put("to", lastTime == null ? blank(toText) : lastTime);
        data.put("total", points.size());
        data.put("points", points);
        return data;
    }

    // ---------------------------------------------------------------- 内部

    /**
     * 设备不存在的提示。基座 {@code BizException.notFound(what)} 会拼成「{@code what}不存在」，
     * 而前端 mock 的文案是「设备 EQ-NOPE 不存在」（中间有空格），这里直接给定稿文案。
     */
    private static BizException notFoundDevice(String code) {
        return new BizException(BizException.CODE_NOT_FOUND, "设备 " + code + " 不存在");
    }

    /** 地块不存在的提示（同 {@link #notFoundDevice}，对齐 mock 的「地块 X 不存在」） */
    private static BizException notFoundPlot(String key) {
        return new BizException(BizException.CODE_NOT_FOUND, "地块 " + key + " 不存在");
    }

    /** 基准设备：TH → 任意 SENSOR → 第一台 */
    private static Map<String, Object> pickBaseDevice(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        Map<String, Object> sensor = null;
        for (Map<String, Object> row : rows) {
            if ("TH".equals(Rows.getString(row, "type"))) {
                return row;
            }
            if (sensor == null && "SENSOR".equals(Rows.getString(row, "category"))) {
                sensor = row;
            }
        }
        return sensor == null ? rows.get(0) : sensor;
    }

    /**
     * interval 文本转数字，语义等价于 mock 的 {@code Number.parseInt(v, 10)}：
     * 取前导整数部分，{@code "60abc"} 也算 60；完全不是数字返回 -1（交给 40001 分支）。
     */
    private static int parseInterval(String text) {
        String value = text == null ? "" : text.trim();
        int index = 0;
        boolean negative = false;
        if (index < value.length() && (value.charAt(index) == '+' || value.charAt(index) == '-')) {
            negative = value.charAt(index) == '-';
            index++;
        }
        int start = index;
        while (index < value.length() && Character.isDigit(value.charAt(index))) {
            index++;
        }
        if (index == start) {
            // 与 mock 的 toInt(text, 60) 一致：完全不是数字时按默认 60 处理，不报错
            return 60;
        }
        try {
            int parsed = Integer.parseInt(value.substring(start, index));
            return negative ? -parsed : parsed;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String blank(String value) {
        return value == null ? "" : value.trim();
    }
}
