package com.cqgc.samp.common.interceptor;

import com.cqgc.samp.common.Result;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 溯源码查询限流：默认 30 次/分钟/码，超限返回 42901。
 * 单机内存计数（本期不引入 Redis）。
 */
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final ObjectMapper objectMapper;

    @Value("${samp.rate-limit.trace-per-minute:30}")
    private int limitPerMinute;

    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String uri = request.getRequestURI();
        String prefix = "/api/v1/trace/";
        if (!uri.startsWith(prefix)) {
            return true;
        }
        String code = uri.substring(prefix.length());
        if (code.isEmpty() || code.contains("/")) {
            return true;
        }
        long now = System.currentTimeMillis();
        long windowStart = now - 60_000L;
        Deque<Long> dq = windows.computeIfAbsent(code, k -> new ArrayDeque<>());
        synchronized (dq) {
            while (!dq.isEmpty() && dq.peekFirst() < windowStart) {
                dq.pollFirst();
            }
            if (dq.size() >= limitPerMinute) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.getWriter().write(objectMapper.writeValueAsString(
                        Result.fail(42901, "查询过于频繁，限 " + limitPerMinute + " 次/分钟，请稍后再试")));
                return false;
            }
            dq.addLast(now);
        }
        return true;
    }
}
