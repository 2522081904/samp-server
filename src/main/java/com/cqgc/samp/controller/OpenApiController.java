package com.cqgc.samp.controller;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.TracePushRequest;
import com.cqgc.samp.service.OpenTraceService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 开放接口控制器：API-26 第三方追溯数据上报。
 * 签名基于“原始请求体”计算，因此这里接收 String 后再反序列化，避免框架重排 JSON 导致验签失败。
 */
@RestController
@RequestMapping("/openapi/v1")
@RequiredArgsConstructor
public class OpenApiController {

    private final OpenTraceService openTraceService;
    private final ObjectMapper objectMapper;

    /** API-26 POST /openapi/v1/trace/push */
    @PostMapping("/trace/push")
    public Result<OpenTraceService.PushResult> push(
            @RequestHeader(value = "X-App-Key", required = false) String appKey,
            @RequestHeader(value = "X-Sign", required = false) String sign,
            @RequestBody(required = false) String rawBody) {
        if (rawBody == null || rawBody.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "batchNo 缺失或事件数组为空");
        }
        TracePushRequest request;
        try {
            request = objectMapper.readValue(rawBody, TracePushRequest.class);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "batchNo 缺失或事件数组为空");
        }
        if (request.getBatchNo() == null || request.getBatchNo().trim().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "batchNo 缺失或事件数组为空");
        }
        return Result.ok("上报成功", openTraceService.push(appKey, sign, rawBody, request));
    }
}
