package com.cqgc.samp.controller;

import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.ShipRequest;
import com.cqgc.samp.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 产销订单控制器：API-23 订单发货。
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /** API-23 PUT /api/v1/orders/{id}/ship */
    @PutMapping("/{id}/ship")
    public Result<OrderService.ShipResult> ship(@PathVariable("id") Long id,
                                                @Valid @RequestBody ShipRequest request,
                                                @RequestHeader(value = "X-Request-Id", required = false) String requestId) {
        return Result.ok("发货成功", orderService.ship(id, request, requestId));
    }
}
