package com.cqgc.samp.service;

import com.cqgc.samp.dto.ShipRequest;

import java.time.LocalDateTime;

/**
 * 产销订单服务（API-23 订单发货）。
 */
public interface OrderService {

    ShipResult ship(Long orderId, ShipRequest request, String requestId);

    /**
     * 发货结果。
     */
    class ShipResult {
        private Long orderId;
        private String orderNo;
        private String status;
        private String expressNo;
        private LocalDateTime shipAt;

        public ShipResult() {
        }

        public ShipResult(Long orderId, String orderNo, String status, String expressNo, LocalDateTime shipAt) {
            this.orderId = orderId;
            this.orderNo = orderNo;
            this.status = status;
            this.expressNo = expressNo;
            this.shipAt = shipAt;
        }

        public Long getOrderId() {
            return orderId;
        }

        public String getOrderNo() {
            return orderNo;
        }

        public String getStatus() {
            return status;
        }

        public String getExpressNo() {
            return expressNo;
        }

        public LocalDateTime getShipAt() {
            return shipAt;
        }
    }
}
