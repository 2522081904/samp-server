package com.cqgc.samp.web.alarm;

import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 告警中心 BFF 端点（5 条），对应前端 {@code agri-web/src/views/alert/**}
 * 与 {@code api/modules/alarm.js}，契约见 {@code weekwork/wk5/spec.json} A19 / A19b / A20。
 *
 * <p><b>路由顺序</b>：{@code /statistics} 必须能被当成字面量路径匹配，
 * 否则 {@code /alarms/{id}} 会把它吃掉（mock 里同样要求把 statistics 放在 /:id 之前）。
 * Spring 的路径匹配对字面量优先于模板变量，两条并存时 {@code /alarms/statistics}
 * 会命中本类里的 statistics 方法；这里仍把它写在前面，保持与 mock 一致的阅读顺序。
 */
@Slf4j
@RestController("bffAlarmController")
@RequestMapping("/api/bff/v1/alarms")
@RequiredArgsConstructor
public class AlarmController {

    private final AlarmService alarmService;

    /**
     * A19b 告警统计（放在 {@code /{id}} 之前）。
     *
     * <p>返回 {@code {total, pendingCount, criticalCount, byLevel, byStatus, byPlot}}，
     * 三个 {@code by*} 都是 {@code [{name, value}]}。
     */
    @GetMapping("/statistics")
    public FrontResult<Map<String, Object>> statistics() {
        return FrontResult.ok(alarmService.statistics());
    }

    /** A19 告警分页列表：level / status / type / deviceCode / plotId / 时间区间 / keyword 全部下推 SQL */
    @GetMapping
    public FrontResult<FrontPage<Map<String, Object>>> listAlarms(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "level", required = false) String level,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "deviceCode", required = false) String deviceCode,
            @RequestParam(value = "plotId", required = false) String plotId,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        return FrontResult.ok(alarmService.listAlarms(keyword, level, status, type, deviceCode, plotId,
                from, to, page, size));
    }

    /** A19 告警详情：告警全字段 + {@code plot} 子对象 */
    @GetMapping("/{id}")
    public FrontResult<Map<String, Object>> findAlarm(@PathVariable("id") String id) {
        return FrontResult.ok(alarmService.findAlarm(id));
    }

    /** A20 处置告警（CONFIRMED / RESOLVED / IGNORED），返回写后回查结果 */
    @PostMapping("/{id}/handle")
    public FrontResult<Map<String, Object>> handleAlarm(
            @PathVariable("id") String id,
            @RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("告警已处置", alarmService.handleAlarm(id, body));
    }

    /** POST /alarms 人工上报告警 */
    @PostMapping
    public FrontResult<Map<String, Object>> createAlarm(
            @RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("告警已上报", alarmService.createAlarm(body));
    }
}
