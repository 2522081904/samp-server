package com.cqgc.samp.web.farm;

import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 生产农事 BFF 端点（farm），与 agri-web/src/api/modules/farm.js 逐字对齐。
 *
 * <p>bean 名显式声明为 bffFarmController，避免与 legacy FarmController 冲突。</p>
 */
@RestController("bffFarmController")
@RequestMapping("/api/bff/v1/farm")
@RequiredArgsConstructor
public class FarmController {

    private final FarmService farmService;

    /** A11 农事计划列表 */
    @GetMapping("/plans")
    public FrontResult<FrontPage<Map<String, Object>>> plans(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String plotId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return FrontResult.ok(farmService.listPlans(keyword, status, plotId, from, to, page, size));
    }

    /** 新建农事计划 */
    @PostMapping("/plans")
    public FrontResult<Map<String, Object>> createPlan(@RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("农事计划已创建", farmService.createPlan(body == null ? Map.of() : body));
    }

    /** 计划派单：计划置为已派单 + 按 workers 生成工单 */
    @PostMapping("/plans/{id}/dispatch")
    public FrontResult<Map<String, Object>> dispatch(@PathVariable String id,
                                                     @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> data = farmService.dispatchPlan(id, body == null ? Map.of() : body);
        int count = farmService.lastDispatchCount(data);
        return FrontResult.ok("已派发 " + count + " 条工单", data);
    }

    /** A13 农事工单列表 */
    @GetMapping("/tasks")
    public FrontResult<FrontPage<Map<String, Object>>> tasks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String plotId,
            @RequestParam(required = false) String assignee,
            @RequestParam(required = false) String planId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return FrontResult.ok(farmService.listTasks(keyword, status, plotId, assignee, planId, from, to, page, size));
    }

    /** 变更工单状态 */
    @PostMapping("/tasks/{id}/status")
    public FrontResult<Map<String, Object>> updateTaskStatus(@PathVariable String id,
                                                             @RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("工单状态已更新", farmService.updateTaskStatus(id, body == null ? Map.of() : body));
    }

    /** A12 农事记录列表 */
    @GetMapping("/records")
    public FrontResult<FrontPage<Map<String, Object>>> records(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String plotId,
            @RequestParam(required = false) String operator,
            @RequestParam(required = false) String taskId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return FrontResult.ok(farmService.listRecords(keyword, plotId, operator, taskId, from, to, page, size));
    }

    /** 新建农事打卡记录 */
    @PostMapping("/records")
    public FrontResult<Map<String, Object>> createRecord(@RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("打卡成功", farmService.createRecord(body == null ? Map.of() : body));
    }
}
