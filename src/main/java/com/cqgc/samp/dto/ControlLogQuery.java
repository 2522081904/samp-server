package com.cqgc.samp.dto;

import com.cqgc.samp.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 控制日志查询条件（API-09）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ControlLogQuery extends PageQuery {

    private Long deviceId;
    private String result;
    private String action;
}
