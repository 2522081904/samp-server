package com.cqgc.samp.web.farm;

import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 采收批次 BFF 端点（harvest），与 agri-web/src/api/modules/harvest.js 逐字对齐。
 */
@RestController("bffHarvestController")
@RequestMapping("/api/bff/v1/harvest")
@RequiredArgsConstructor
public class HarvestController {

    private final HarvestService harvestService;

    /** A16 采收批次列表 */
    @GetMapping("/batches")
    public FrontResult<FrontPage<Map<String, Object>>> batches(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String plotId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return FrontResult.ok(harvestService.listBatches(keyword, status, plotId, from, to, page, size));
    }

    /** 新建采收批次 */
    @PostMapping("/batches")
    public FrontResult<Map<String, Object>> createBatch(@RequestBody(required = false) Map<String, Object> body) {
        return FrontResult.ok("采收批次已创建", harvestService.createBatch(body == null ? Map.of() : body));
    }
}
