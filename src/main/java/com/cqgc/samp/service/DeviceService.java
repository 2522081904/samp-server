package com.cqgc.samp.service;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.dto.DeviceQuery;
import com.cqgc.samp.dto.DeviceVO;

/**
 * 设备服务（API-03）。
 */
public interface DeviceService {

    PageResult<DeviceVO> list(DeviceQuery query);

    DeviceVO detail(Long deviceId);
}
