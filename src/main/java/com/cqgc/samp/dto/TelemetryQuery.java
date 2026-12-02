package com.cqgc.samp.dto;

import com.cqgc.samp.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 历史数据查询条件（API-07）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class TelemetryQuery extends PageQuery {

    private Long deviceId;
    private Long plotId;
    private String metricCode;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
}
