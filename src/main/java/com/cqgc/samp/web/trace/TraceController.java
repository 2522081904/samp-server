package com.cqgc.samp.web.trace;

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
 * 质量安全溯源前端契约接口（溯源批次、溯源码、检测报告、扫码公开档案）。
 *
 * <p>路径与 agri-web/src/api/modules/trace.js 逐字对齐。
 */
@Slf4j
@RestController("bffTraceController")
@RequestMapping("/api/bff/v1/trace")
@RequiredArgsConstructor
public class TraceController {

    private final TraceService traceService;

    /** 溯源码列表。 */
    @GetMapping("/codes")
    public FrontResult<Map<String, Object>> codes(@RequestParam(required = false) Integer page,
                                                  @RequestParam(required = false) Integer size,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String batchId,
                                                  @RequestParam(required = false) String batchNo,
                                                  @RequestParam(required = false) String printed) {
        return FrontResult.ok(traceService.codePage(page, size, keyword, status, batchId, batchNo, printed));
    }

    /** 批量生成溯源码（count 个）。 */
    @PostMapping("/codes")
    public FrontResult<Map<String, Object>> generateCodes(@RequestBody Map<String, Object> body) {
        Map<String, Object> data = traceService.generateCodes(body);
        return FrontResult.ok("已生成 " + data.get("count") + " 个溯源码", data);
    }

    /** 扫码公开溯源档案（免登录，拦截器白名单已放行）。 */
    @GetMapping("/public/{code}")
    public FrontResult<Map<String, Object>> publicTrace(@PathVariable("code") String code) {
        return FrontResult.ok(traceService.publicTrace(code));
    }

    /** 检测报告列表。 */
    @GetMapping("/inspections")
    public FrontResult<Map<String, Object>> inspections(@RequestParam(required = false) Integer page,
                                                        @RequestParam(required = false) Integer size,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String conclusion,
                                                        @RequestParam(required = false) String batchId,
                                                        @RequestParam(required = false) String batchNo,
                                                        @RequestParam(required = false) String from,
                                                        @RequestParam(required = false) String to) {
        return FrontResult.ok(
                traceService.inspectionPage(page, size, keyword, conclusion, batchId, batchNo, from, to));
    }

    /** 登记检测报告。 */
    @PostMapping("/inspections")
    public FrontResult<Map<String, Object>> createInspection(@RequestBody Map<String, Object> body) {
        return FrontResult.ok("检测报告已登记", traceService.createInspection(body));
    }

    /** 检测报告详情（含 inspectItems 数组）。 */
    @GetMapping("/inspections/{id}")
    public FrontResult<Map<String, Object>> inspectionDetail(@PathVariable("id") String id) {
        return FrontResult.ok(traceService.inspectionDetail(id));
    }

    /** 按批次号查该批次的全部溯源码。 */
    @GetMapping("/batches/{batchNo}/codes")
    public FrontResult<Map<String, Object>> batchCodes(@PathVariable("batchNo") String batchNo) {
        return FrontResult.ok(traceService.codesOfBatch(batchNo));
    }
}
