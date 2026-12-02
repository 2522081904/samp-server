package com.cqgc.samp.controller;

import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.CheckinRequest;
import com.cqgc.samp.dto.FarmPlanCreateRequest;
import com.cqgc.samp.dto.SimpleIdVO;
import com.cqgc.samp.service.FarmService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 农事控制器：API-11 农事计划、API-12 工单打卡。
 */
@RestController
@RequestMapping("/api/v1/farm")
@RequiredArgsConstructor
public class FarmController {

    private final FarmService farmService;

    /** API-11 POST /api/v1/farm/plans */
    @PostMapping("/plans")
    public Result<SimpleIdVO> createPlan(@Valid @RequestBody FarmPlanCreateRequest request) {
        return Result.ok("计划创建成功", farmService.createPlan(request));
    }

    /** API-12 POST /api/v1/farm/orders/{id}/checkin */
    @PostMapping("/orders/{id}/checkin")
    public Result<SimpleIdVO> checkin(@PathVariable("id") Long id, @Valid @RequestBody CheckinRequest request) {
        return Result.ok("打卡成功", farmService.checkin(id, request));
    }
}
