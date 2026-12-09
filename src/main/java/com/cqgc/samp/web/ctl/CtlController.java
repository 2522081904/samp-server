package com.cqgc.samp.web.ctl;

import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 远程智能控制 BFF 端点（8 条），对应前端 {@code agri-web/src/views/iot/ControlPanel.vue}
 * 与 {@code views/iot/StrategyList.vue}，契约见 {@code weekwork/wk5/spec.json} A08 / A09 / A30。
 *
 * <p><b>显式 bean 名必填</b>：legacy 已有若干 {@code *Controller}，
 * 不写 {@code @RestController("bffCtlController")} 会在同名类上撞
 * {@code ConflictingBeanDefinitionException}（基座 {@code bffAuthController} 同理）。
 *
 * <p>所有方法返回 {@code FrontResult}，失败一律 {@code throw BizException}，
 * 由基座 {@code FrontExceptionAdvice} 统一转成 HTTP 200 + {@code {code,message}}，
 * controller 里不出现 {@code ResponseEntity}，也不用 legacy 的 {@code Result}。
 */
@Slf4j
@RestController("bffCtlController")
@RequestMapping("/api/bff/v1/ctl")
@RequiredArgsConstructor
public class CtlController {

    private final CtlService ctlService;

    // ------------------------------------------------------------------ 指令

    /**
     * A04 下发控制指令。
     *
     * <p>幂等号走请求头 {@code X-Request-Id}：前端 {@code api/modules/ctl.js} 每次下发都带一个 uuid，
     * 重试/双击时复用同一个号，服务端据此拒重（40901）。
     * 基座的 {@code IdempotentInterceptor} 只守 legacy 的 4 条写接口，
     * {@code /api/bff/v1/ctl/commands} 不在其中，所以幂等在这里自己做（查 request_id 是否已存在）。
     */
    @PostMapping("/commands")
    public FrontResult<Map<String, Object>> sendCommand(
            @RequestHeader(value = "X-Request-Id", required = false) String requestId,
            @RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("指令已受理，正在下发", ctlService.sendCommand(requestId, body));
    }

    /** A05 按 requestId 查指令回执（前端 800ms 轮询一次，最多 3 次） */
    @GetMapping("/commands/{requestId}")
    public FrontResult<Map<String, Object>> findCommand(@PathVariable("requestId") String requestId) {
        return FrontResult.ok(ctlService.findCommand(requestId));
    }

    // ------------------------------------------------------------------ 策略

    /** A08 策略分页列表：keyword / plotId / metric / enabled 全部下推到 SQL */
    @GetMapping("/strategies")
    public FrontResult<FrontPage<Map<String, Object>>> listStrategies(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "plotId", required = false) String plotId,
            @RequestParam(value = "metric", required = false) String metric,
            @RequestParam(value = "enabled", required = false) String enabled,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        return FrontResult.ok(ctlService.listStrategies(keyword, plotId, metric, enabled, page, size));
    }

    /** A08 新增策略 */
    @PostMapping("/strategies")
    public FrontResult<Map<String, Object>> createStrategy(
            @RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("策略创建成功", ctlService.createStrategy(body));
    }

    /**
     * A08 修改策略。
     *
     * <p>路径参数是前端列表里的 {@code id}，全库统一取 {@code biz_id} 而不是自增主键
     * （见 MODULE-BRIEF「数据层约定」）。管理员以外的人调用 → 40301。
     */
    @PutMapping("/strategies/{id}")
    public FrontResult<Map<String, Object>> updateStrategy(
            @PathVariable("id") String id,
            @RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("策略已更新", ctlService.updateStrategy(id, body));
    }

    // ------------------------------------------------------------------ 日志

    /** A09 控制日志分页列表：keyword / deviceCode / status / operator / 时间区间，倒序 */
    @GetMapping("/logs")
    public FrontResult<FrontPage<Map<String, Object>>> listLogs(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "deviceCode", required = false) String deviceCode,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "operator", required = false) String operator,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        return FrontResult.ok(ctlService.listLogs(keyword, deviceCode, status, operator, from, to, page, size));
    }

    // ------------------------------------------------------------------ 安全锁

    /** A30 读安全锁：{@code {safetyLock, updatedAt}} */
    @GetMapping("/safety-lock")
    public FrontResult<Map<String, Object>> safetyLock() {
        return FrontResult.ok(ctlService.safetyLock());
    }

    /** A30 切换安全锁：写一条哨兵记录，返回写后读回的状态 */
    @PostMapping("/safety-lock")
    public FrontResult<Map<String, Object>> updateSafetyLock(
            @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> data = ctlService.updateSafetyLock(body);
        boolean locked = Boolean.TRUE.equals(data.get("safetyLock"));
        return FrontResult.ok(locked ? "安全锁已开启" : "安全锁已解除", data);
    }
}
