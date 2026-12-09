package com.cqgc.samp.web.alarm;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.PageArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 告警中心业务服务：列表/详情/处置/统计/新建。
 *
 * <p>契约来源：{@code agri-web/src/mock/handlers/alarm.js}（A19 / A19b / A20）
 * 与 {@code weekwork/wk5/spec.json} 对应条目；数据全部来自 MySQL {@code bff_alarm}，
 * 列表的过滤与分页在 {@link AlarmDao} 里下推到 SQL。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlarmService {

    private static final String STATUS_PENDING = "PENDING";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    /** byPlot 只取前 8 个地块（与 mock 的 slice(0, 8) 一致，前端饼图/条形图放不下更多） */
    private static final int PLOT_TOP = 8;

    private final AlarmDao alarmDao;

    // ------------------------------------------------------------------ 列表 / 详情

    /** A19 告警分页列表 */
    public FrontPage<Map<String, Object>> listAlarms(String keyword, String level, String status, String type,
                                                     String deviceCode, String plotId, String from, String to,
                                                     Integer page, Integer size) {
        PageArgs p = PageArgs.of(page, size);
        long total = alarmDao.countAlarms(keyword, level, status, type, deviceCode, plotId, from, to);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : alarmDao.findAlarms(keyword, level, status, type, deviceCode, plotId, from, to,
                p.getOffset(), p.getLimit());
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(alarmView(row));
        }
        return FrontPage.of(list, total, p.getPage(), p.getSize());
    }

    /**
     * A19 告警详情：告警全字段 + {@code plot} 子对象。
     *
     * <p>{@code plot} 在 {@code AlertDetail.vue} 里用于展示地块归属（作物、负责人、是否温室）；
     * 地块已被删除时返回 null 而不是报错——告警本身仍然有效。
     */
    public Map<String, Object> findAlarm(String id) {
        String bizId = AlarmFrame.trim(id);
        Map<String, Object> row = bizId.isEmpty() ? null : alarmDao.findAlarm(bizId);
        if (row == null) {
            throw BizException.notFound("告警 " + id);
        }
        Map<String, Object> data = alarmView(row);
        data.put("plot", plotView(alarmDao.findPlot(AlarmFrame.trim(row.get("plot_id")))));
        return data;
    }

    private Map<String, Object> plotView(Map<String, Object> plot) {
        if (plot == null) {
            return null;
        }
        Map<String, Object> node = new LinkedHashMap<>(6);
        node.put("plotId", AlarmFrame.text(plot.get("biz_id")));
        node.put("plotName", AlarmFrame.text(plot.get("name")));
        node.put("crop", AlarmFrame.text(plot.get("crop")));
        node.put("manager", AlarmFrame.text(plot.get("manager")));
        node.put("greenhouse", AlarmFrame.bool(plot.get("greenhouse")));
        return node;
    }

    /** 告警行 → A19 的 20 键形状（键序照 spec.json） */
    private Map<String, Object> alarmView(Map<String, Object> row) {
        String level = AlarmFrame.trim(row.get("level"));
        String type = AlarmFrame.trim(row.get("type"));
        String status = AlarmFrame.trim(row.get("status"));

        Map<String, Object> data = new LinkedHashMap<>(24);
        data.put("id", AlarmFrame.id(row.get("biz_id")));
        data.put("alarmNo", AlarmFrame.text(row.get("alarm_no")));
        data.put("level", level);
        data.put("levelName", storedOr(row.get("level_name"), level, Dicts::alarmLevelName));
        data.put("type", type);
        data.put("typeName", storedOr(row.get("type_name"), type, AlarmDicts::typeNameOrCode));
        data.put("content", AlarmFrame.text(row.get("content")));
        data.put("deviceCode", AlarmFrame.text(row.get("device_code")));
        data.put("deviceName", AlarmFrame.text(row.get("device_name")));
        data.put("plotId", AlarmFrame.text(row.get("plot_id")));
        data.put("plotName", AlarmFrame.text(row.get("plot_name")));
        data.put("metric", AlarmFrame.text(row.get("metric")));
        data.put("triggerValue", AlarmFrame.dbl(row.get("trigger_value")));
        data.put("threshold", AlarmFrame.lng(row.get("threshold")));
        data.put("unit", AlarmFrame.text(row.get("unit")));
        data.put("status", status);
        data.put("statusName", storedOr(row.get("status_name"), status, Dicts::alarmStatusName));
        data.put("createdAt", AlarmFrame.text(row.get("created_at")));
        data.put("handledBy", AlarmFrame.text(row.get("handled_by")));
        // handled_at 有 3 行为 NULL：契约要求输出空串而不是 null/ISO 文本
        data.put("handledAt", AlarmFrame.text(row.get("handled_at")));
        data.put("handleRemark", AlarmFrame.text(row.get("handle_remark")));
        return data;
    }

    /**
     * 中文名三选一：库里的冗余列优先（种子是权威快照），为空时按 code 派生，字典也没有就原样返回 code。
     */
    private static String storedOr(Object stored, String code,
                                   java.util.function.Function<String, String> dict) {
        String text = AlarmFrame.trim(stored);
        if (!text.isEmpty()) {
            return text;
        }
        if (code == null || code.isEmpty()) {
            return "";
        }
        String derived = dict.apply(code);
        return derived == null ? code : derived;
    }

    // ------------------------------------------------------------------ 处置

    /**
     * A20 处置告警：更新 status / status_name / handled_by / handled_at / handle_remark。
     *
     * <p>写后回查走同一张表（返回体就是库里最新一行），而不是把入参拼回去——
     * 这样接口返回值天然可验证，也能反映 {@code handled_at} 的库端 NOW()。
     */
    public Map<String, Object> handleAlarm(String id, Map<String, Object> body) {
        String bizId = AlarmFrame.trim(id);
        Map<String, Object> current = bizId.isEmpty() ? null : alarmDao.findAlarm(bizId);
        if (current == null) {
            throw BizException.notFound("告警 " + id);
        }
        Map<String, Object> payload = body == null ? Map.of() : body;
        String status = AlarmFrame.trim(payload.get("status")).toUpperCase();
        if (!AlarmDicts.isHandleStatus(status)) {
            throw new BizException(BizException.CODE_PARAM, "处置状态仅支持 CONFIRMED / RESOLVED / IGNORED");
        }
        String currentStatus = AlarmFrame.trim(current.get("status"));
        if (AlarmDicts.isFinal(currentStatus)) {
            throw new BizException(40901, "该告警已处置，请勿重复提交");
        }

        String handler = AlarmFrame.trim(payload.get("handler"));
        if (handler.isEmpty()) {
            handler = operatorName();
        }
        String remark = AlarmFrame.trim(payload.get("remark"));
        if (remark.isEmpty()) {
            remark = AlarmFrame.trim(payload.get("handleRemark"));
        }

        int updated = alarmDao.handleAlarm(bizId, status, Dicts.alarmStatusName(status), handler, remark);
        if (updated == 0) {
            // 并发兜底：读到未终结、写时已被他人抢先处置
            throw new BizException(40901, "该告警已处置，请勿重复提交");
        }
        log.info("BFF 告警处置 bizId={} status={} handler={}", bizId, status, handler);
        return alarmView(alarmDao.findAlarm(bizId));
    }

    // ------------------------------------------------------------------ 统计

    /**
     * A19b 告警统计。
     *
     * <p>口径说明：
     * <ul>
     *   <li>{@code total / pendingCount / criticalCount} 一次聚合查询取回，避免三次扫表；</li>
     *   <li>{@code byLevel} / {@code byStatus} 按<b>等级/状态的固有次序</b>输出，
     *       不是按数量倒序——spec.json 快照里 CRITICAL(18) 排在 MAJOR(26) 前面，
     *       图表按严重度排列才读得懂；</li>
     *   <li>{@code byPlot} 按数量倒序取前 8 个地块。</li>
     * </ul>
     */
    public Map<String, Object> statistics() {
        Map<String, Object> summary = alarmDao.summary();
        long total = summary.get("total") == null ? 0L : ((Number) summary.get("total")).longValue();
        long pending = summary.get("pending_count") == null ? 0L
                : ((Number) summary.get("pending_count")).longValue();
        long critical = summary.get("critical_count") == null ? 0L
                : ((Number) summary.get("critical_count")).longValue();

        Map<String, Object> data = new LinkedHashMap<>(8);
        data.put("total", total);
        data.put("pendingCount", pending);
        data.put("criticalCount", critical);
        data.put("byLevel", ordered(alarmDao::countBy, "level", AlarmDicts.LEVEL_ORDER));
        data.put("byStatus", ordered(alarmDao::countBy, "status", AlarmDicts.STATUS_ORDER));
        data.put("byPlot", plotTop());
        return data;
    }

    /**
     * 把 {@code GROUP BY} 的结果按给定次序展开成 {@code [{name, value}]}。
     *
     * <p>库里存在但不在固定次序里的码（将来新增的等级/状态）追加在末尾，
     * 保证「所有行都计入统计」，不会因为漏配次序就凭空少一个分类。
     */
    private List<Map<String, Object>> ordered(java.util.function.Function<String, List<Map<String, Object>>> counter,
                                              String column, List<String> order) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Map<String, Object> row : counter.apply(column)) {
            String name = AlarmFrame.trim(row.get("name"));
            Object value = row.get("value");
            if (name.isEmpty() || !(value instanceof Number number)) {
                continue;
            }
            counts.put(name, number.longValue());
        }
        List<Map<String, Object>> list = new ArrayList<>(counts.size());
        for (String code : order) {
            Long count = counts.remove(code);
            if (count != null && count > 0) {
                list.add(pair(code, count));
            }
        }
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            if (entry.getValue() != null && entry.getValue() > 0) {
                list.add(pair(entry.getKey(), entry.getValue()));
            }
        }
        return list;
    }

    /** 按地块聚类，数量倒序，取前 {@value #PLOT_TOP} 个 */
    private List<Map<String, Object>> plotTop() {
        List<Map<String, Object>> counts = new ArrayList<>();
        for (Map<String, Object> row : alarmDao.countBy("plot_name")) {
            String name = AlarmFrame.trim(row.get("name"));
            Object value = row.get("value");
            if (name.isEmpty() || !(value instanceof Number number)) {
                continue;
            }
            counts.add(pair(name, number.longValue()));
        }
        counts.sort((left, right) -> Long.compare(asLong(right.get("value")), asLong(left.get("value"))));
        return counts.size() <= PLOT_TOP ? counts : new ArrayList<>(counts.subList(0, PLOT_TOP));
    }

    private static Map<String, Object> pair(String name, long value) {
        Map<String, Object> node = new LinkedHashMap<>(2);
        node.put("name", name);
        node.put("value", value);
        return node;
    }

    private static long asLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    // ------------------------------------------------------------------ 新建

    /**
     * POST /alarms 人工上报。
     *
     * <p>默认值：{@code level=MINOR}、{@code type=MANUAL}（人工上报，见 {@link AlarmDicts}）、
     * {@code status=PENDING}；中文名一律按基座 {@code Dicts} 派生后<b>同时落库</b>
     * （列表页直接展示 level_name/type_name，不再做二次翻译）。
     *
     * <p>与 mock 的一处刻意差异：mock 把 MINOR 的 levelName 写成「提示」，
     * 而种子表与 {@code Dicts.alarmLevelName} 都是「次要」，这里统一取字典值，
     * 否则同一个 MINOR 在列表里会出现两种中文名。
     */
    public Map<String, Object> createAlarm(Map<String, Object> body) {
        Map<String, Object> payload = body == null ? Map.of() : body;
        String content = AlarmFrame.trim(payload.get("content"));
        String plotId = AlarmFrame.trim(payload.get("plotId"));
        if (content.isEmpty() || plotId.isEmpty()) {
            throw new BizException(BizException.CODE_PARAM, "告警内容与地块不能为空");
        }
        Map<String, Object> plot = alarmDao.findPlot(plotId);
        if (plot == null) {
            throw BizException.notFound("地块 " + plotId);
        }

        String level = upperOr(payload.get("level"), "MINOR");
        String type = upperOr(payload.get("type"), "MANUAL");
        long bizId = alarmDao.nextBizId();
        Map<String, Object> device = null;
        String deviceCode = AlarmFrame.trim(payload.get("deviceCode"));
        if (!deviceCode.isEmpty()) {
            device = alarmDao.findDevice(deviceCode);
            if (device == null) {
                throw BizException.notFound("设备 " + deviceCode);
            }
        }

        Map<String, Object> row = new LinkedHashMap<>(20);
        row.put("bizId", String.valueOf(bizId));
        row.put("alarmNo", "ALM-" + LocalDate.now().format(DAY) + "-" + String.format("%03d", bizId));
        row.put("level", level);
        row.put("levelName", Dicts.alarmLevelName(level));
        row.put("type", type);
        row.put("typeName", AlarmDicts.typeNameOrCode(type));
        row.put("content", content);
        row.put("deviceCode", device == null ? "" : deviceCode);
        row.put("deviceName", device == null ? "" : AlarmFrame.text(device.get("name")));
        row.put("plotId", AlarmFrame.text(plot.get("biz_id")));
        row.put("plotName", AlarmFrame.text(plot.get("name")));
        row.put("metric", AlarmFrame.trim(payload.get("metric")));
        row.put("triggerValue", AlarmFrame.dbl(payload.get("triggerValue")));
        row.put("threshold", AlarmFrame.lng(payload.get("threshold")));
        row.put("unit", AlarmFrame.trim(payload.get("unit")));
        row.put("status", STATUS_PENDING);
        row.put("statusName", Dicts.alarmStatusName(STATUS_PENDING));
        row.put("handledBy", "");
        row.put("handleRemark", "");
        alarmDao.insertAlarm(row);

        log.info("BFF 告警已上报 bizId={} level={} type={} plot={}", bizId, level, type, row.get("plotId"));
        return alarmView(alarmDao.findAlarm(String.valueOf(bizId)));
    }

    // ------------------------------------------------------------------ 内部

    private static String upperOr(Object value, String fallback) {
        String text = AlarmFrame.trim(value);
        return text.isEmpty() ? fallback : text.toUpperCase();
    }

    /** 当前操作人显示名：优先 sys_user.real_name，缺省退回登录账号 */
    private String operatorName() {
        String realName = alarmDao.findRealName(UserContext.userId());
        if (realName != null && !realName.trim().isEmpty()) {
            return realName.trim();
        }
        String username = UserContext.username();
        return username == null || username.trim().isEmpty() ? "系统" : username.trim();
    }
}
