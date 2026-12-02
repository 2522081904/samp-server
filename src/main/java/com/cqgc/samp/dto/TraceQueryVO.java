package com.cqgc.samp.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 溯源查询响应（API-17）：{batchNo, plotName, crop, inspections[{item,result}], traceEvents[{date,action}]}。
 * 按 CHG-03 已移除生产者姓名与联系方式。
 */
@Data
public class TraceQueryVO {

    private String batchNo;
    private String plotName;
    private String crop;
    private List<Inspection> inspections;
    private List<TraceEvent> traceEvents;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Inspection {
        private String item;
        private String result;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TraceEvent {
        private String date;
        private String action;
    }
}
