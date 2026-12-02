package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.PermissionChecker;
import com.cqgc.samp.dto.ShipRequest;
import com.cqgc.samp.entity.OrdOrder;
import com.cqgc.samp.mapper.AlarmOrderMapper;
import com.cqgc.samp.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 产销订单服务实现：仅允许 PAID → SHIPPED 的状态迁移，重复发货返回 40901。
 */
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final AlarmOrderMapper alarmOrderMapper;
    private final PermissionChecker permissionChecker;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShipResult ship(Long orderId, ShipRequest request, String requestId) {
        OrdOrder order = alarmOrderMapper.findOrderById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "订单不存在：" + orderId);
        }
        permissionChecker.require("btn:trade:ship");
        if ("SHIPPED".equalsIgnoreCase(order.getStatus())) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT, "订单已发货，请勿重复提交");
        }
        if (!"PAID".equalsIgnoreCase(order.getStatus())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID,
                    "参数校验失败：orderId: 订单当前状态为 " + order.getStatus() + "，仅已支付订单可发货");
        }
        LocalDateTime now = LocalDateTime.now();
        int affected = alarmOrderMapper.shipOrder(orderId, now, request.getExpressNo());
        if (affected == 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT, "订单已发货，请勿重复提交");
        }
        return new ShipResult(orderId, order.getOrderNo(), "SHIPPED", request.getExpressNo(), now);
    }
}
