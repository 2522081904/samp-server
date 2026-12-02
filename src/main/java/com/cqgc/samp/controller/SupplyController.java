package com.cqgc.samp.controller;

import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.OutboundRequest;
import com.cqgc.samp.dto.PesticideRecordRequest;
import com.cqgc.samp.dto.SimpleIdVO;
import com.cqgc.samp.service.SupplyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 农资与农药控制器：API-13 出库、API-14 农药使用登记。
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SupplyController {

    private final SupplyService supplyService;

    /** API-13 POST /api/v1/supplies/outbound */
    @PostMapping("/supplies/outbound")
    public Result<SimpleIdVO> outbound(@Valid @RequestBody OutboundRequest request) {
        return Result.ok("出库成功", supplyService.outbound(request));
    }

    /** API-14 POST /api/v1/pesticide/records */
    @PostMapping("/pesticide/records")
    public Result<SimpleIdVO> pesticide(@Valid @RequestBody PesticideRecordRequest request) {
        return Result.ok("登记成功", supplyService.pesticide(request));
    }
}
