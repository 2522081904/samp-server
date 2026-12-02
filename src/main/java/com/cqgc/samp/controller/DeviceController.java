package com.cqgc.samp.controller;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.DeviceQuery;
import com.cqgc.samp.dto.DeviceVO;
import com.cqgc.samp.service.DeviceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 设备控制器：API-03 设备列表。
 */
@RestController
@RequestMapping("/api/v1/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService deviceService;

    /** API-03 GET /api/v1/devices */
    @GetMapping
    public Result<PageResult<DeviceVO>> list(@Valid DeviceQuery query) {
        return Result.ok(deviceService.list(query));
    }

    /** 设备详情（列表页跳转用，契约外补充） */
    @GetMapping("/{id}")
    public Result<DeviceVO> detail(@PathVariable("id") Long id) {
        return Result.ok(deviceService.detail(id));
    }
}
