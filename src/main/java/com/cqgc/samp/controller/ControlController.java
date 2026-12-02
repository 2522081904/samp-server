package com.cqgc.samp.controller;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.CommandRequest;
import com.cqgc.samp.dto.CommandResultVO;
import com.cqgc.samp.dto.ControlLogQuery;
import com.cqgc.samp.dto.ControlLogVO;
import com.cqgc.samp.dto.StrategyCreateRequest;
import com.cqgc.samp.dto.StrategyVO;
import com.cqgc.samp.service.ControlService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 控制与策略控制器：API-04 设备控制、API-08 策略、API-09 控制日志。
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ControlController {

    private final ControlService controlService;

    /** API-04 POST /api/v1/devices/{id}/commands */
    @PostMapping("/devices/{id}/commands")
    public Result<CommandResultVO> command(@PathVariable("id") Long id,
                                           @Valid @RequestBody CommandRequest request,
                                           @RequestHeader(value = "X-Request-Id", required = false) String requestId) {
        return Result.ok("指令已下发", controlService.command(id, request, requestId));
    }

    /** API-08 POST /api/v1/strategies */
    @PostMapping("/strategies")
    public Result<StrategyVO> createStrategy(@Valid @RequestBody StrategyCreateRequest request) {
        return Result.ok("新增成功", controlService.createStrategy(request));
    }

    /** API-09 GET /api/v1/control/logs */
    @GetMapping("/control/logs")
    public Result<PageResult<ControlLogVO>> logs(@Valid ControlLogQuery query) {
        return Result.ok(controlService.logs(query));
    }
}
