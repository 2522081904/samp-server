package com.cqgc.samp.controller;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.TelemetryBatchRequest;
import com.cqgc.samp.dto.TelemetryBatchVO;
import com.cqgc.samp.dto.TelemetryHistoryVO;
import com.cqgc.samp.dto.TelemetryLatestVO;
import com.cqgc.samp.dto.TelemetryQuery;
import com.cqgc.samp.service.TelemetryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 遥测控制器：API-05 上报、API-06 最新值、API-07 历史。
 */
@RestController
@RequestMapping("/api/v1/telemetry")
@RequiredArgsConstructor
public class TelemetryController {

    private final TelemetryService telemetryService;

    /** API-05 POST /api/v1/telemetry/batch */
    @PostMapping("/batch")
    public Result<TelemetryBatchVO> batch(@Valid @RequestBody TelemetryBatchRequest request,
                                          @RequestHeader(value = "X-Request-Id", required = false) String requestId) {
        return Result.ok("上报成功", telemetryService.batchReport(request, requestId));
    }

    /** API-06 GET /api/v1/telemetry/latest */
    @GetMapping("/latest")
    public Result<List<TelemetryLatestVO>> latest(@RequestParam(value = "plotId", required = false) Long plotId) {
        return Result.ok(telemetryService.latest(plotId));
    }

    /** API-07 GET /api/v1/telemetry/history */
    @GetMapping("/history")
    public Result<PageResult<TelemetryHistoryVO>> history(@Valid TelemetryQuery query) {
        return Result.ok(telemetryService.history(query));
    }
}
