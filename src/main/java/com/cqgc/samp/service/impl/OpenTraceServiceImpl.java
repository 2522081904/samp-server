package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.dto.TracePushRequest;
import com.cqgc.samp.entity.SysOpenApp;
import com.cqgc.samp.entity.TrcPushReceipt;
import com.cqgc.samp.mapper.SysAuthMapper;
import com.cqgc.samp.mapper.TraceMapper;
import com.cqgc.samp.service.OpenTraceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Formatter;

/**
 * 开放接口服务实现。
 * 验签：HMAC-SHA256(原始请求体, appSecret) 转十六进制小写，与 X-Sign 常量时间比较。
 * 去重：同一 appKey + batchNo 已有回执时返回首次回执号并抛 40901，不重复落库。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OpenTraceServiceImpl implements OpenTraceService {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final DateTimeFormatter DAY_CODE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final SysAuthMapper authMapper;
    private final TraceMapper traceMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PushResult push(String appKey, String sign, String rawBody, TracePushRequest request) {
        SysOpenApp app = appKey == null ? null : authMapper.findOpenApp(appKey);
        if (app == null || app.getStatus() == null || app.getStatus() != 1) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "AppKey 无效或签名校验失败");
        }
        if (sign == null || sign.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "AppKey 无效或签名校验失败");
        }
        String expected = hmacHex(rawBody == null ? "" : rawBody, app.getAppSecret());
        if (!constantTimeEquals(expected, sign.trim().toLowerCase())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "AppKey 无效或签名校验失败");
        }
        if (request.getEvents() == null || request.getEvents().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "batchNo 缺失或事件数组为空");
        }
        TrcPushReceipt exists = traceMapper.findReceipt(appKey, request.getBatchNo());
        if (exists != null) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT,
                    "同一批次重复上报，首次回执号：" + exists.getReceiptNo());
        }
        TrcPushReceipt receipt = new TrcPushReceipt();
        receipt.setReceiptNo(nextReceiptNo());
        receipt.setAppKey(appKey);
        receipt.setBatchNo(request.getBatchNo());
        receipt.setReceivedCount(request.getEvents().size());
        receipt.setBodyHash(expected.substring(0, 16));
        traceMapper.insertReceipt(receipt);
        return new PushResult(receipt.getReceiptNo(), receipt.getReceivedCount());
    }

    private String nextReceiptNo() {
        String day = LocalDate.now().format(DAY_CODE);
        for (int i = 1; i <= 9999; i++) {
            String no = "RC" + day + String.format("%03d", i);
            if (traceMapper.existsReceiptNo(no) == 0) {
                return no;
            }
        }
        throw new BusinessException(ErrorCode.SERVER_ERROR, "回执号生成失败，当日序号已用尽");
    }

    private String hmacHex(String body, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            byte[] bytes = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
            try (Formatter formatter = new Formatter()) {
                for (byte b : bytes) {
                    formatter.format("%02x", b);
                }
                return formatter.toString();
            }
        } catch (Exception e) {
            log.error("开放接口签名计算失败", e);
            throw new BusinessException(ErrorCode.SERVER_ERROR, "签名计算失败");
        }
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }
}
