package com.cqgc.samp.dto;

import com.cqgc.samp.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 设备列表查询条件（API-03）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DeviceQuery extends PageQuery {

    private Long plotId;
    private String status;
    private String deviceType;
    private String keyword;
}
