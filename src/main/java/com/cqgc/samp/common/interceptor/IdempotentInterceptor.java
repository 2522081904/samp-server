package com.cqgc.samp.common.interceptor;

import com.cqgc.samp.common.Result;
import com.cqgc.samp.mapper.SysRequestLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * 幂等拦截器：读取 X-Request-Id，24 小时窗口内同键重复提交返回 40901。
 * 覆盖 API-04、API-05、API-16、API-23。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotentInterceptor implements HandlerInterceptor {

    /** 需要幂等保护的 方法 + 路径（Ant 风格简化匹配） */
    private static final Set<String> GUARDED = Set.of(
            "POST /api/v1/telemetry/batch",
            "POST /api/v1/trace/codes",
            "PUT /api/v1/orders/*/ship",
            "POST /api/v1/devices/*/commands"
    );

    private static final String ATTR_KEY = "__idem_request_id__";

    private final SysRequestLogMapper requestLogMapper;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!guarded(request)) {
            return true;
        }
        String requestId = request.getHeader("X-Request-Id");
        if (requestId == null || requestId.trim().isEmpty()) {
            writeError(response, 40001, "缺少必填请求头 X-Request-Id", HttpStatus.BAD_REQUEST);
            return false;
        }
        requestId = requestId.trim();
        if (requestId.length() > 64) {
            writeError(response, 40001, "X-Request-Id 长度不能超过 64", HttpStatus.BAD_REQUEST);
            return false;
        }
        if (requestLogMapper.countRecent(requestId, 24) > 0) {
            log.warn("重复提交 requestId={} uri={}", requestId, request.getRequestURI());
            writeError(response, 40901, "重复提交，请勿重试", HttpStatus.CONFLICT);
            return false;
        }
        try {
            requestLogMapper.insert(requestId, request.getRequestURI());
        } catch (DuplicateKeyException e) {
            writeError(response, 40901, "重复提交，请勿重试", HttpStatus.CONFLICT);
            return false;
        }
        request.setAttribute(ATTR_KEY, requestId);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        Object rid = request.getAttribute(ATTR_KEY);
        if (rid == null) {
            return;
        }
        // 业务未成功（5xx / 4xx 业务拒绝）时释放幂等键，允许调用方修正后重试
        if (ex != null || response.getStatus() >= 400) {
            requestLogMapper.deleteByRequestId((String) rid);
        }
    }

    private boolean guarded(HttpServletRequest request) {
        String key = request.getMethod().toUpperCase() + " " + request.getRequestURI();
        for (String pattern : GUARDED) {
            if (match(pattern, key)) {
                return true;
            }
        }
        return false;
    }

    private boolean match(String pattern, String key) {
        String[] ps = pattern.split(" ");
        String[] ks = key.split(" ");
        if (ps.length != 2 || ks.length != 2 || !ps[0].equals(ks[0])) {
            return false;
        }
        String[] pa = ps[1].split("/");
        String[] ka = ks[1].split("/");
        if (pa.length != ka.length) {
            return false;
        }
        for (int i = 0; i < pa.length; i++) {
            if ("*".equals(pa[i])) {
                continue;
            }
            if (!pa[i].equals(ka[i])) {
                return false;
            }
        }
        return true;
    }

    private void writeError(HttpServletResponse response, int code, String message, HttpStatus status)
            throws Exception {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, message)));
    }
}
