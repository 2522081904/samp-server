package com.cqgc.samp.controller;

import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.HarvestBatchRequest;
import com.cqgc.samp.dto.InspectReportRequest;
import com.cqgc.samp.dto.SimpleIdVO;
import com.cqgc.samp.dto.TraceCodeCreateRequest;
import com.cqgc.samp.dto.TraceQueryVO;
import com.cqgc.samp.service.TraceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 采收与溯源控制器：API-15 批次、API-16 溯源码、API-17 公开查询、API-18 检测报告。
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class TraceController {

    private final TraceService traceService;

    /** API-15 POST /api/v1/harvest/batches */
    @PostMapping("/harvest/batches")
    public Result<SimpleIdVO> createBatch(@Valid @RequestBody HarvestBatchRequest request) {
        return Result.ok("批次登记成功", traceService.createBatch(request));
    }

    /** API-16 POST /api/v1/trace/codes */
    @PostMapping("/trace/codes")
    public Result<List<String>> createCodes(@Valid @RequestBody TraceCodeCreateRequest request,
                                            @RequestHeader(value = "X-Request-Id", required = false) String requestId) {
        return Result.ok("生成成功", traceService.createCodes(request, requestId));
    }

    /** API-17 GET /api/v1/trace/{code}（匿名可访问，限流 30 次/分钟/码） */
    @GetMapping("/trace/{code}")
    public Result<TraceQueryVO> query(@PathVariable("code") String code) {
        return Result.ok("查询成功", traceService.query(code));
    }

    /** API-18 POST /api/v1/inspect/reports */
    @PostMapping("/inspect/reports")
    public Result<SimpleIdVO> createInspect(@Valid @RequestBody InspectReportRequest request) {
        return Result.ok("检测报告录入成功", traceService.createInspect(request));
    }
}
