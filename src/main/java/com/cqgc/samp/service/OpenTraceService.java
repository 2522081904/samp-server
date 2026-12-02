package com.cqgc.samp.service;

import com.cqgc.samp.dto.TracePushRequest;

/**
 * 开放接口服务（API-26 追溯上报）：验签 + 幂等去重。
 */
public interface OpenTraceService {

    PushResult push(String appKey, String sign, String rawBody, TracePushRequest request);

    /**
     * 上报结果：{receiptNo, received}。
     */
    class PushResult {
        private String receiptNo;
        private Integer received;

        public PushResult() {
        }

        public PushResult(String receiptNo, Integer received) {
            this.receiptNo = receiptNo;
            this.received = received;
        }

        public String getReceiptNo() {
            return receiptNo;
        }

        public Integer getReceived() {
            return received;
        }
    }
}
