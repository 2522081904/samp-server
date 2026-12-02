package com.cqgc.samp.service;

import com.cqgc.samp.dto.CheckinRequest;
import com.cqgc.samp.dto.FarmPlanCreateRequest;
import com.cqgc.samp.dto.SimpleIdVO;

/**
 * 农事服务（API-11 计划、API-12 工单打卡）。
 */
public interface FarmService {

    SimpleIdVO createPlan(FarmPlanCreateRequest request);

    SimpleIdVO checkin(Long orderId, CheckinRequest request);
}
