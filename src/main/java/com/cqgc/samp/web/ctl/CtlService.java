package com.cqgc.samp.web.ctl;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.PageArgs;
import com.cqgc.samp.web.support.FrontPerms;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ctl 模块业务服务：指令下发/回执、控制策略增改查、控制日志、安全锁。
 *
 * <h2>安全锁状态存在哪（本模块必须显式做出的取舍）</h2>
 *
 * <p>数据库里<b>没有</b>「当前是否锁定」的单值表，只有两种可行落点，最终选了方案 A：
 *
 * <ul>
 *   <li><b>方案 A（采用）：{@code bff_control_log} 里的哨兵记录。</b>
 *       {@code action} 取 {@code LOCK_ON}/{@code LOCK_OFF}，一条记录 = 一次切换，
 *       「当前状态」= 最新一条哨兵行的 action，{@code updatedAt} = 它的 {@code created_at}。
 *       <br>理由：① 不动 legacy 表结构，也不写 legacy 语义；② 天然带操作人、时间的完整审计链
 *       （谁在什么时候锁/解锁，正是「安全锁」这个功能最需要留痕的东西）；
 *       ③ 表本身就是控制域的数据，字段（action/action_name/operator/created_at）刚好够用，不需要新列。</li>
 *   <li><b>方案 B（否决）：legacy 的 {@code ctl_safety_lock}。</b>
 *       那张表是<b>设备级</b>锁：{@code device_id NOT NULL}、{@code lock_type(MAINTAIN/SAFETY)}、
 *       {@code release_time}，没有「全局开关」语义。要表达全站安全锁只能塞一个假 device_id，
 *       而 legacy 的 {@code DeviceServiceImpl}（{@code lockMapper.listActive()}）与
 *       {@code ControlServiceImpl}（{@code findActiveByDeviceId}）正在读这张表，
 *       假行会污染 8080 上主实例的设备锁列表——等于用 BFF 的演示开关去改别人的业务数据。</li>
 * </ul>
 *
 * <p>为了让 A09 的 40 行契约不被哨兵行撑大，日志查询显式排除 {@code LOCK_ON}/{@code LOCK_OFF}。
 *
 * <h2>回执为什么按时间推进而不是按查询次数</h2>
 *
 * <p>mock 用内存里的 {@code queryCount} 在第 2 次查询时翻转状态，但 {@code bff_control_log}
 * 没有计数字段，内存计数在重启后失效、多实例下也不一致。这里改成：
 * 指令写入满 {@value #ACK_DELAY_MILLIS} 毫秒即视为网关已回执，由一条 UPDATE 落库
 * （同时写 {@code finished_at} 与 {@code result}），之后任何一次 GET 读到的都是库里的终态。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CtlService {

    /** 下发到回执的模拟时延：前端首次轮询在 800ms，第二次 1600ms，此处取 1200ms 复现「先下发中、后成功」 */
    private static final long ACK_DELAY_MILLIS = 1200L;

    private static final String SOURCE_MANUAL = "MANUAL";
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_SUCCESS = "SUCCESS";
    private static final String RESULT_ACKED = "设备已响应并反馈";

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CtlDao ctlDao;

    /** params_json 的序列化器：与 Spring 容器的 ObjectMapper 解耦，只做纯 JSON 读写 */
    private static final ObjectMapper JSON = new ObjectMapper();

    /**
     * 指令请求体（params/remark）的进程内副本，<b>仅为兼容历史数据</b>。
     *
     * <p>params/remark/deviceType/plotId 自本版起随指令一起写进 {@code bff_control_log} 的
     * 4 个新列（{@code params_json}/{@code remark}/{@code device_type}/{@code plot_id}），
     * 回执的唯一数据源是 MySQL，进程重启不影响。
     * 这个缓存只在一行 4 列全为 {@code NULL}（加列之前写入的历史行）时才被 {@link #extrasOf} 读到，
     * 且仅在同一进程生命周期内有效；有界（最多 512 条）避免长时间运行撑爆内存。
     */
    private final Map<String, Map<String, Object>> commandExtras =
            Collections.synchronizedMap(new LinkedHashMap<String, Map<String, Object>>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Map<String, Object>> eldest) {
                    return size() > 512;
                }
            });

    // ------------------------------------------------------------------ 指令下发

    /**
     * A04 下发控制指令：写 bff_control_log 并返回回执对象。
     *
     * @param requestId 幂等号（请求头 X-Request-Id）
     * @param body      {@code {deviceCode, action, params, remark}}
     */
    public Map<String, Object> sendCommand(String requestId, Map<String, Object> body) {
        String idem = CtlFrame.trim(requestId);
        if (idem.isEmpty()) {
            throw new BizException(BizException.CODE_PARAM, "缺少 X-Request-Id 请求头，无法保证指令幂等");
        }
        if (ctlDao.existsRequestId(idem)) {
            throw new BizException(40901, "该请求编号已提交过，请勿重复下发");
        }
        if (isLocked()) {
            throw new BizException(42301, "安全锁已开启，远程控制已锁定");
        }

        Map<String, Object> payload = body == null ? Map.of() : body;
        String deviceCode = CtlFrame.trim(payload.get("deviceCode"));
        String action = CtlFrame.trim(payload.get("action")).toUpperCase();
        if (deviceCode.isEmpty() || action.isEmpty()) {
            throw new BizException(BizException.CODE_PARAM, "deviceCode 与 action 不能为空");
        }
        if (!CtlDicts.isActionAllowed(action)) {
            throw new BizException(BizException.CODE_PARAM, "不支持的指令动作：" + action);
        }
        Map<String, Object> device = ctlDao.findDevice(deviceCode);
        if (device == null) {
            throw BizException.notFound("设备 " + deviceCode);
        }
        if (!"ACTUATOR".equalsIgnoreCase(CtlFrame.trim(device.get("category")))) {
            throw new BizException(40901, "该设备为采集类设备，不支持远程控制");
        }

        String operator = operatorName();
        long bizId = ctlDao.nextLogBizId();
        String day = LocalDate.now().format(DAY);
        Map<String, Object> row = new LinkedHashMap<>(16);
        row.put("bizId", String.valueOf(bizId));
        row.put("logNo", "CL-" + day + "-" + String.format("%03d", bizId));
        row.put("requestId", idem);
        row.put("deviceCode", deviceCode);
        row.put("deviceName", CtlFrame.text(device.get("name")));
        row.put("plotName", CtlFrame.text(device.get("plot_name")));
        row.put("action", action);
        row.put("actionName", CtlDicts.actionName(action));
        row.put("operator", operator);
        row.put("source", SOURCE_MANUAL);
        row.put("sourceName", CtlDicts.sourceName(SOURCE_MANUAL));
        row.put("status", STATUS_PENDING);
        row.put("statusName", Dicts.commandStatusName(STATUS_PENDING));
        row.put("result", "");
        // 下发当时的请求快照，直接写进 bff_control_log 的 4 个新列：
        // params 存 JSON 文本；deviceType/plotId 是设备行的快照（设备后来改类型也不影响历史回执）。
        row.put("paramsJson", paramsJson(payload.get("params")));
        // 落库列有长度上限（remark 255 / device_type 32 / plot_id 64），超长截断而不是让 INSERT 报错
        row.put("remark", clamp(CtlFrame.text(payload.get("remark")), 255));
        row.put("deviceType", clamp(CtlFrame.text(device.get("type")), 32));
        row.put("plotId", clamp(CtlFrame.text(device.get("plot_id")), 64));
        ctlDao.insertLog(row);

        // 同进程内的兜底副本：库写成功后它不再是数据来源，只在读到的历史行 4 列为空时才用得上。
        Map<String, Object> extras = new LinkedHashMap<>(6);
        extras.put("params", payload.get("params"));
        extras.put("remark", CtlFrame.text(payload.get("remark")));
        extras.put("deviceType", CtlFrame.text(device.get("type")));
        extras.put("plotId", CtlFrame.text(device.get("plot_id")));
        commandExtras.put(idem, extras);

        log.info("BFF 指令已下发 requestId={} device={} action={} operator={}",
                idem, deviceCode, action, operator);
        return commandView(ctlDao.findCommandByRequestId(idem), idem);
    }

    /**
     * A05 按 requestId 查指令回执。
     *
     * <p>先按「写入是否满 {@value #ACK_DELAY_MILLIS} 毫秒」推进终态（一条 UPDATE），再读库返回，
     * 保证响应里的 status/finishedAt/result 都是 MySQL 里的真实值。
     */
    public Map<String, Object> findCommand(String requestId) {
        String idem = CtlFrame.trim(requestId);
        Map<String, Object> row = idem.isEmpty() ? null : ctlDao.findCommandByRequestId(idem);
        if (row == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "指令不存在或已过期");
        }
        if (STATUS_PENDING.equals(CtlFrame.trim(row.get("status")))
                || "SENT".equals(CtlFrame.trim(row.get("status")))) {
            ctlDao.markCommandFinished(idem, STATUS_SUCCESS,
                    Dicts.commandStatusName(STATUS_SUCCESS), RESULT_ACKED);
            row = ctlDao.findCommandByRequestId(idem);
        }
        return commandView(row, idem);
    }

    /**
     * 把一行 {@code bff_control_log} 组装成 A04/A05 的回执形状（键序照 mock 的对象字面量）。
     */
    private Map<String, Object> commandView(Map<String, Object> row, String requestId) {
        String status = CtlFrame.trim(row.get("status"));
        boolean finished = STATUS_SUCCESS.equals(status) || "ACKED".equals(status) || "FAILED".equals(status);
        Map<String, Object> extras = extrasOf(row, requestId);

        Map<String, Object> data = new LinkedHashMap<>(20);
        data.put("requestId", CtlFrame.text(row.get("request_id")));
        // bff_control_log 没有独立的指令号列，log_no 即指令编号（前端不使用该字段，仅保留形状）
        data.put("commandId", CtlFrame.text(row.get("log_no")));
        data.put("deviceCode", CtlFrame.text(row.get("device_code")));
        data.put("deviceName", CtlFrame.text(row.get("device_name")));
        data.put("deviceType", CtlFrame.text(extras.get("deviceType")));
        data.put("plotId", CtlFrame.text(extras.get("plotId")));
        data.put("plotName", CtlFrame.text(row.get("plot_name")));
        data.put("action", CtlFrame.text(row.get("action")));
        data.put("actionName", CtlFrame.nameOf(row.get("action_name"), row.get("action"),
                CtlDicts::actionName));
        data.put("params", extras.getOrDefault("params", Map.of()));
        data.put("remark", CtlFrame.text(extras.get("remark")));
        data.put("operator", CtlFrame.text(row.get("operator")));
        data.put("status", status);
        data.put("statusName", CtlFrame.nameOf(row.get("status_name"), status, Dicts::commandStatusName));
        // 轮询次数没有落库列：按「已到终态则第 2 次查询」派生，仅用于形状对齐（前端读的是 status/statusName）
        data.put("queryCount", finished ? 2 : 1);
        data.put("createdAt", CtlFrame.text(row.get("created_at")));
        data.put("finishedAt", CtlFrame.text(row.get("finished_at")));
        data.put("result", CtlFrame.text(row.get("result")));
        return data;
    }

    /**
     * 取一条指令的 params/remark/deviceType/plotId：<b>以库里的 4 列为准</b>。
     *
     * <p>只有拿到的是加列之前写的历史行（4 列同时为 {@code NULL}）时，才退回进程内缓存，
     * 保证老数据在同一进程内仍能回显。
     */
    private Map<String, Object> extrasOf(Map<String, Object> row, String requestId) {
        // deviceType/plotId 一律取查询结果：SQL 里已经 COALESCE 过，历史行退回设备表的联表值，
        // 所以这两列不依赖缓存，重启后照样有值。
        Map<String, Object> extras = new LinkedHashMap<>(6);
        extras.put("deviceType", CtlFrame.text(row.get("device_type")));
        extras.put("plotId", CtlFrame.text(row.get("plot_id")));

        Object rawParams = row.get("params_json");
        Object rawRemark = row.get("log_remark");
        if (rawParams != null || rawRemark != null) {
            extras.put("params", parseParams(rawParams));
            extras.put("remark", CtlFrame.text(rawRemark));
            return extras;
        }
        // 加列之前写的历史行（4 列为 NULL）：params/remark 库里确实没有，只能退回进程内副本
        Map<String, Object> legacy = commandExtras.getOrDefault(requestId, Map.of());
        extras.put("params", legacy.getOrDefault("params", Map.of()));
        extras.put("remark", CtlFrame.text(legacy.get("remark")));
        return extras;
    }

    /** 按落库列宽截断（VARCHAR 超长会让 INSERT 直接失败，截断只是保住下发链路） */
    private static String clamp(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    /** params → 列里的 JSON 文本；缺省写 {@code {}}，与 mock 的 {@code body.params || {}} 对齐 */
    private static String paramsJson(Object params) {
        if (params == null) {
            return "{}";
        }
        try {
            return JSON.writeValueAsString(params);
        } catch (Exception e) {
            throw new BizException(BizException.CODE_PARAM, "params 无法序列化：" + e.getMessage());
        }
    }

    /** 列里的 JSON 文本 → 回显用的 params 对象；解析不了就当空对象，不因一条历史数据把回执打挂 */
    private static Object parseParams(Object rawJson) {
        if (rawJson == null) {
            return Map.of();
        }
        String text = String.valueOf(rawJson).trim();
        if (text.isEmpty()) {
            return Map.of();
        }
        try {
            Object parsed = JSON.readValue(text, Object.class);
            return parsed == null ? Map.of() : parsed;
        } catch (Exception e) {
            log.warn("params_json 解析失败，按空对象回显：{}", e.getMessage());
            return Map.of();
        }
    }

    // ------------------------------------------------------------------ 策略

    /** A08 策略分页列表 */
    public FrontPage<Map<String, Object>> listStrategies(String keyword, String plotId, String metric,
                                                         String enabled, Integer page, Integer size) {
        PageArgs p = PageArgs.of(page, size);
        long total = ctlDao.countStrategies(keyword, plotId, metric, enabled);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : ctlDao.findStrategies(keyword, plotId, metric, enabled, p.getOffset(), p.getLimit());
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(strategyView(row));
        }
        return FrontPage.of(list, total, p.getPage(), p.getSize());
    }

    /** A08 新增策略 */
    public Map<String, Object> createStrategy(Map<String, Object> body) {
        Map<String, Object> payload = body == null ? Map.of() : body;
        String name = CtlFrame.trim(payload.get("name"));
        String plotId = CtlFrame.trim(payload.get("plotId"));
        String metric = CtlFrame.trim(payload.get("metric"));
        Double threshold = CtlFrame.dbl(payload.get("threshold"));
        if (name.isEmpty() || plotId.isEmpty() || metric.isEmpty() || threshold == null) {
            throw new BizException(BizException.CODE_PARAM, "策略名称、地块、监测指标与阈值不能为空");
        }
        Map<String, Object> plot = ctlDao.findPlot(plotId);
        if (plot == null) {
            throw BizException.notFound("地块 " + plotId);
        }

        long bizId = ctlDao.nextStrategyBizId();
        String resolvedMetric = metric;
        String metricName = CtlFrame.trim(payload.get("metricName"));
        if (metricName.isEmpty()) {
            metricName = CtlDicts.metricName(resolvedMetric);
        }
        String action = CtlFrame.trim(payload.get("action"));
        if (action.isEmpty()) {
            action = "OPEN_FAN";
        }
        String actionName = CtlFrame.trim(payload.get("actionName"));
        if (actionName.isEmpty()) {
            actionName = CtlDicts.strategyActionName(action);
        }
        String level = CtlFrame.trim(payload.get("level"));
        if (level.isEmpty()) {
            level = "MAJOR";
        }

        Map<String, Object> row = new LinkedHashMap<>(20);
        row.put("bizId", String.valueOf(bizId));
        row.put("strategyNo", "STG-2026-" + String.format("%03d", bizId));
        row.put("name", name);
        row.put("plotId", CtlFrame.trim(plot.get("biz_id")));
        row.put("plotName", CtlFrame.text(plot.get("name")));
        row.put("deviceType", defaultIfBlank(CtlFrame.trim(payload.get("deviceType")), "TH"));
        row.put("metric", resolvedMetric);
        row.put("metricName", metricName);
        row.put("operator", defaultIfBlank(CtlFrame.trim(payload.get("operator")), ">"));
        row.put("threshold", Math.round(threshold));
        row.put("duration", CtlFrame.lng(payload.get("duration"), 5L));
        row.put("action", action);
        row.put("actionName", actionName);
        row.put("level", level);
        row.put("enabled", !Boolean.FALSE.equals(asBoolean(payload.get("enabled"))));
        row.put("priority", CtlFrame.lng(payload.get("priority"), 5L));
        ctlDao.insertStrategy(row);

        log.info("BFF 新增控制策略 bizId={} name={} metric={}", bizId, name, resolvedMetric);
        return strategyView(ctlDao.findStrategy(String.valueOf(bizId)));
    }

    /** A08 修改策略：只改调用方传了的列，未传列保持库值 */
    public Map<String, Object> updateStrategy(String bizId, Map<String, Object> body) {
        String id = CtlFrame.trim(bizId);
        Map<String, Object> current = id.isEmpty() ? null : ctlDao.findStrategy(id);
        if (current == null) {
            throw BizException.notFound("策略 " + id);
        }
        requireAdmin();

        Map<String, Object> payload = body == null ? Map.of() : body;
        Map<String, Object> columns = new LinkedHashMap<>(16);

        if (payload.get("name") != null) {
            columns.put("name", CtlFrame.trim(payload.get("name")));
        }
        if (payload.get("metric") != null) {
            String metric = CtlFrame.trim(payload.get("metric"));
            columns.put("metric", metric);
            // 只改指标码时同步派生中文名，否则库里会留下「co2 + 空气温度」这种自相矛盾的行
            if (payload.get("metricName") == null) {
                columns.put("metric_name", CtlDicts.metricName(metric));
            }
        }
        if (payload.get("metricName") != null) {
            columns.put("metric_name", CtlFrame.trim(payload.get("metricName")));
        }
        if (payload.get("operator") != null) {
            columns.put("operator", CtlFrame.trim(payload.get("operator")));
        }
        if (payload.get("duration") != null) {
            columns.put("duration", CtlFrame.lng(payload.get("duration"), 5L));
        }
        if (payload.get("action") != null) {
            String action = CtlFrame.trim(payload.get("action"));
            columns.put("action", action);
            if (payload.get("actionName") == null) {
                columns.put("action_name", CtlDicts.strategyActionName(action));
            }
        }
        if (payload.get("actionName") != null) {
            columns.put("action_name", CtlFrame.trim(payload.get("actionName")));
        }
        if (payload.get("level") != null) {
            columns.put("level", CtlFrame.trim(payload.get("level")));
        }
        if (payload.get("priority") != null) {
            columns.put("priority", CtlFrame.lng(payload.get("priority"), 5L));
        }
        if (payload.get("deviceType") != null) {
            columns.put("device_type", CtlFrame.trim(payload.get("deviceType")));
        }
        if (payload.get("enabled") != null) {
            Boolean enabled = asBoolean(payload.get("enabled"));
            columns.put("enabled", Boolean.FALSE.equals(enabled) ? 0 : 1);
        }
        if (payload.get("plotId") != null) {
            String plotId = CtlFrame.trim(payload.get("plotId"));
            Map<String, Object> plot = ctlDao.findPlot(plotId);
            if (plot == null) {
                throw BizException.notFound("地块 " + plotId);
            }
            columns.put("plot_id", CtlFrame.trim(plot.get("biz_id")));
            columns.put("plot_name", CtlFrame.text(plot.get("name")));
        }
        if (payload.get("threshold") != null) {
            Double threshold = CtlFrame.dbl(payload.get("threshold"));
            if (threshold == null) {
                throw new BizException(BizException.CODE_PARAM, "阈值必须为数字");
            }
            columns.put("threshold", Math.round(threshold));
        }
        // 注意：mock 的可编辑字段里有 remark，但 bff_strategy 没有 remark 列（见 reports/db-bff.md 第 1 节），
        // 落库无处存放，这里显式忽略；响应与 spec.json A08 的 18 个键一致，也不含 remark。

        ctlDao.updateStrategy(id, columns);
        log.info("BFF 修改控制策略 bizId={} 变更列={}", id, columns.keySet());
        return strategyView(ctlDao.findStrategy(id));
    }

    /** 策略行 → A08 的 18 键形状（键序照 spec.json） */
    private Map<String, Object> strategyView(Map<String, Object> row) {
        Map<String, Object> data = new LinkedHashMap<>(20);
        data.put("id", CtlFrame.id(row.get("biz_id")));
        data.put("strategyNo", CtlFrame.text(row.get("strategy_no")));
        data.put("name", CtlFrame.text(row.get("name")));
        data.put("plotId", CtlFrame.text(row.get("plot_id")));
        data.put("plotName", CtlFrame.text(row.get("plot_name")));
        data.put("deviceType", CtlFrame.text(row.get("device_type")));
        data.put("metric", CtlFrame.text(row.get("metric")));
        data.put("metricName", CtlFrame.nameOf(row.get("metric_name"), row.get("metric"),
                CtlDicts::metricName));
        data.put("operator", CtlFrame.text(row.get("operator")));
        data.put("threshold", CtlFrame.lng(row.get("threshold")));
        data.put("duration", CtlFrame.lng(row.get("duration")));
        data.put("action", CtlFrame.text(row.get("action")));
        data.put("actionName", CtlFrame.nameOf(row.get("action_name"), row.get("action"),
                CtlDicts::strategyActionName));
        data.put("level", CtlFrame.text(row.get("level")));
        data.put("enabled", CtlFrame.bool(row.get("enabled")));
        data.put("priority", CtlFrame.lng(row.get("priority")));
        data.put("createdAt", CtlFrame.text(row.get("created_at")));
        data.put("updatedAt", CtlFrame.text(row.get("updated_at")));
        return data;
    }

    // ------------------------------------------------------------------ 日志

    /** A09 控制日志分页列表（不含安全锁哨兵行） */
    public FrontPage<Map<String, Object>> listLogs(String keyword, String deviceCode, String status,
                                                   String operator, String from, String to,
                                                   Integer page, Integer size) {
        PageArgs p = PageArgs.of(page, size);
        long total = ctlDao.countLogs(keyword, deviceCode, status, operator, from, to);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : ctlDao.findLogs(keyword, deviceCode, status, operator, from, to,
                p.getOffset(), p.getLimit());
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> data = new LinkedHashMap<>(18);
            data.put("id", CtlFrame.id(row.get("biz_id")));
            data.put("logNo", CtlFrame.text(row.get("log_no")));
            data.put("requestId", CtlFrame.text(row.get("request_id")));
            data.put("deviceCode", CtlFrame.text(row.get("device_code")));
            data.put("deviceName", CtlFrame.text(row.get("device_name")));
            data.put("plotName", CtlFrame.text(row.get("plot_name")));
            data.put("action", CtlFrame.text(row.get("action")));
            data.put("actionName", CtlFrame.nameOf(row.get("action_name"), row.get("action"),
                    CtlDicts::actionName));
            data.put("operator", CtlFrame.text(row.get("operator")));
            data.put("source", CtlFrame.text(row.get("source")));
            data.put("sourceName", CtlFrame.nameOf(row.get("source_name"), row.get("source"),
                    CtlDicts::sourceName));
            data.put("status", CtlFrame.text(row.get("status")));
            data.put("statusName", CtlFrame.nameOf(row.get("status_name"), row.get("status"),
                    Dicts::logStatusName));
            data.put("result", CtlFrame.text(row.get("result")));
            data.put("createdAt", CtlFrame.text(row.get("created_at")));
            data.put("finishedAt", CtlFrame.text(row.get("finished_at")));
            list.add(data);
        }
        return FrontPage.of(list, total, p.getPage(), p.getSize());
    }

    // ------------------------------------------------------------------ 安全锁

    /** A30 读取安全锁：{@code {safetyLock, updatedAt}} */
    public Map<String, Object> safetyLock() {
        Map<String, Object> latest = ctlDao.findLatestLockRecord();
        Map<String, Object> data = new LinkedHashMap<>(3);
        if (latest == null) {
            // 从未切换过：状态确定是「未锁」，但库里没有对应时间戳，
            // 用当前时间作为「此刻的状态为准」，避免返回空串让前端基准文本落空。
            data.put("safetyLock", false);
            data.put("updatedAt", LocalDateTime.now().format(STAMP));
            return data;
        }
        data.put("safetyLock", CtlDicts.LOCK_ON.equals(CtlFrame.trim(latest.get("action"))));
        data.put("updatedAt", CtlFrame.text(latest.get("created_at")));
        return data;
    }

    /** A30 切换安全锁：追加一条哨兵记录，写后读回同一状态 */
    public Map<String, Object> updateSafetyLock(Map<String, Object> body) {
        boolean locked = body != null && truthy(body.get("locked"));
        String action = locked ? CtlDicts.LOCK_ON : CtlDicts.LOCK_OFF;
        String operator = operatorName();

        long bizId = ctlDao.nextLogBizId();
        String day = LocalDate.now().format(DAY);
        Map<String, Object> row = new LinkedHashMap<>(16);
        row.put("bizId", String.valueOf(bizId));
        row.put("logNo", "CL-" + day + "-" + String.format("%03d", bizId));
        // 哨兵行的 requestId 必须与前端幂等号空间隔离，避免占用真实指令的编号
        row.put("requestId", "LOCK-" + System.currentTimeMillis());
        row.put("deviceCode", "");
        row.put("deviceName", "安全锁");
        row.put("plotName", "");
        row.put("action", action);
        row.put("actionName", CtlDicts.lockActionName(action));
        row.put("operator", operator);
        row.put("source", SOURCE_MANUAL);
        row.put("sourceName", CtlDicts.sourceName(SOURCE_MANUAL));
        row.put("status", STATUS_SUCCESS);
        row.put("statusName", Dicts.commandStatusName(STATUS_SUCCESS));
        row.put("result", locked ? "安全锁已开启，远程控制已锁定" : "安全锁已解除，恢复远程控制");
        ctlDao.insertLog(row);

        Map<String, Object> latest = ctlDao.findLatestLockRecord();
        Map<String, Object> data = new LinkedHashMap<>(3);
        data.put("safetyLock", locked);
        data.put("updatedAt", latest == null ? LocalDateTime.now().format(STAMP)
                : CtlFrame.text(latest.get("created_at")));
        data.put("operator", operator);
        log.info("BFF 安全锁切换 locked={} operator={}", locked, operator);
        return data;
    }

    /** 下发前的锁校验：与 A30 读同一份数据 */
    private boolean isLocked() {
        Map<String, Object> latest = ctlDao.findLatestLockRecord();
        return latest != null && CtlDicts.LOCK_ON.equals(CtlFrame.trim(latest.get("action")));
    }

    // ------------------------------------------------------------------ 内部

    /** 当前操作人显示名：优先 sys_user.real_name，缺省退回登录账号 */
    private String operatorName() {
        String realName = ctlDao.findRealName(UserContext.userId());
        if (realName != null && !realName.trim().isEmpty()) {
            return realName.trim();
        }
        String username = UserContext.username();
        return username == null || username.trim().isEmpty() ? "系统" : username.trim();
    }

    /** 策略维护仅限管理员（与 mock 一致：roleCode=ADMIN 或拥有通配权限码 *） */
    private void requireAdmin() {
        String roleCode = UserContext.roleCode();
        boolean admin = FrontPerms.ROLE_ADMIN.equals(roleCode)
                || FrontPerms.permsOf(roleCode).contains(FrontPerms.WILDCARD);
        if (!admin) {
            throw new BizException(BizException.CODE_FORBIDDEN, "策略维护仅限管理员");
        }
    }

    private static String defaultIfBlank(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    /** form/JSON 里的布尔：true / "true" / 1 / "1" 都算真 */
    private static Boolean asBoolean(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean flag) {
            return flag;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        return truthy(value);
    }

    /** 宽松真值判断：用于 locked 这类「只有 true 才算开」的入参 */
    private static boolean truthy(Object value) {
        if (value instanceof Boolean flag) {
            return flag;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        String text = value == null ? "" : value.toString().trim();
        return "true".equalsIgnoreCase(text) || "1".equals(text) || "Y".equalsIgnoreCase(text);
    }
}
