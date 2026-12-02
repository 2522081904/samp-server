package com.cqgc.samp.controller;

import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.PlotVO;
import com.cqgc.samp.service.PlotService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 地块控制器：API-10 地块列表（块地图与设备串联用）。
 */
@RestController
@RequestMapping("/api/v1/plots")
@RequiredArgsConstructor
public class PlotController {

    private final PlotService plotService;

    /** API-10 GET /api/v1/plots */
    @GetMapping
    public Result<List<PlotVO>> list(@RequestParam(value = "crop", required = false) String crop,
                                     @RequestParam(value = "keyword", required = false) String keyword) {
        return Result.ok(plotService.list(crop, keyword));
    }
}
