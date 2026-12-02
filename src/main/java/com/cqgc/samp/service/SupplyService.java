package com.cqgc.samp.service;

import com.cqgc.samp.dto.OutboundRequest;
import com.cqgc.samp.dto.PesticideRecordRequest;
import com.cqgc.samp.dto.SimpleIdVO;

/**
 * 农资与农药服务（API-13 出库、API-14 农药使用登记）。
 */
public interface SupplyService {

    SimpleIdVO outbound(OutboundRequest request);

    SimpleIdVO pesticide(PesticideRecordRequest request);
}
