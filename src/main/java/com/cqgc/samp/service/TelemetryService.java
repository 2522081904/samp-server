package com.cqgc.samp.service;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.dto.TelemetryBatchRequest;
import com.cqgc.samp.dto.TelemetryBatchVO;
import com.cqgc.samp.dto.TelemetryHistoryVO;
import com.cqgc.samp.dto.TelemetryLatestVO;
import com.cqgc.samp.dto.TelemetryQuery;

import java.util.List;

/**
 * 遥测服务（API-05、API-06、API-07）。
 */
public interface TelemetryService {

    TelemetryBatchVO batchReport(TelemetryBatchRequest request, String requestId);

    List<TelemetryLatestVO> latest(Long plotId);

    PageResult<TelemetryHistoryVO> history(TelemetryQuery query);
}
