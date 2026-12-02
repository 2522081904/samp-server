package com.cqgc.samp.controller;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.AlarmHandleRequest;
import com.cqgc.samp.dto.AlarmQuery;
import com.cqgc.samp.dto.AlarmVO;
import com.cqgc.samp.service.AlarmService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 告警控制器：API-19 列表、API-20 处置。
 */
@RestController
@RequestMapping("/api/v1/alarms")
@RequiredArgsConstructor
public class AlarmController {

    private final AlarmService alarmService;

    /** API-19 GET /api/v1/alarms */
    @GetMapping
    public Result<PageResult<AlarmVO>> list(@Valid AlarmQuery query) {
        return Result.ok(alarmService.list(query));
    }

    /** API-20 POST /api/v1/alarms/{id}/handle */
    @PostMapping("/{id}/handle")
    public Result<AlarmService.AlarmHandleResult> handle(@PathVariable("id") Long id,
                                                         @Valid @RequestBody AlarmHandleRequest request) {
        return Result.ok("处置成功", alarmService.handle(id, request));
    }
}
