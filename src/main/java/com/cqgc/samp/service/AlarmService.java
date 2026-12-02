package com.cqgc.samp.service;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.dto.AlarmHandleRequest;
import com.cqgc.samp.dto.AlarmQuery;
import com.cqgc.samp.dto.AlarmVO;

import java.time.LocalDateTime;

/**
 * 告警服务（API-19 列表、API-20 处置）。
 */
public interface AlarmService {

    PageResult<AlarmVO> list(AlarmQuery query);

    AlarmHandleResult handle(Long alarmId, AlarmHandleRequest request);

    /**
     * 处置结果。
     */
    class AlarmHandleResult {
        private Long alarmId;
        private String alarmNo;
        private String status;
        private LocalDateTime handleAt;

        public AlarmHandleResult() {
        }

        public AlarmHandleResult(Long alarmId, String alarmNo, String status, LocalDateTime handleAt) {
            this.alarmId = alarmId;
            this.alarmNo = alarmNo;
            this.status = status;
            this.handleAt = handleAt;
        }

        public Long getAlarmId() {
            return alarmId;
        }

        public String getAlarmNo() {
            return alarmNo;
        }

        public String getStatus() {
            return status;
        }

        public LocalDateTime getHandleAt() {
            return handleAt;
        }
    }
}
