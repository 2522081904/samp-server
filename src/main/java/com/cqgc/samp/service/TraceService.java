package com.cqgc.samp.service;

import com.cqgc.samp.dto.HarvestBatchRequest;
import com.cqgc.samp.dto.InspectReportRequest;
import com.cqgc.samp.dto.SimpleIdVO;
import com.cqgc.samp.dto.TraceCodeCreateRequest;
import com.cqgc.samp.dto.TraceQueryVO;

import java.util.List;

/**
 * 采收与溯源服务（API-15 批次、API-16 溯源码、API-17 公开查询、API-18 检测报告）。
 */
public interface TraceService {

    SimpleIdVO createBatch(HarvestBatchRequest request);

    List<String> createCodes(TraceCodeCreateRequest request, String requestId);

    TraceQueryVO query(String code);

    SimpleIdVO createInspect(InspectReportRequest request);
}
