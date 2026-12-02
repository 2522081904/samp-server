package com.cqgc.samp.service;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.dto.CommandRequest;
import com.cqgc.samp.dto.CommandResultVO;
import com.cqgc.samp.dto.ControlLogQuery;
import com.cqgc.samp.dto.ControlLogVO;
import com.cqgc.samp.dto.StrategyCreateRequest;
import com.cqgc.samp.dto.StrategyVO;

/**
 * 控制与策略服务（API-04、API-08、API-09）。
 */
public interface ControlService {

    CommandResultVO command(Long deviceId, CommandRequest request, String requestId);

    StrategyVO createStrategy(StrategyCreateRequest request);

    PageResult<ControlLogVO> logs(ControlLogQuery query);
}
