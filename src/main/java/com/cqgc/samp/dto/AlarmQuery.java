package com.cqgc.samp.dto;

import com.cqgc.samp.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 告警查询条件（API-19）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AlarmQuery extends PageQuery {

    private String status;
    private String level;
    private String targetType;
}
