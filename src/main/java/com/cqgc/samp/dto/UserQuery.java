package com.cqgc.samp.dto;

import com.cqgc.samp.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户列表查询条件（API-25 GET）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserQuery extends PageQuery {

    private String roleCode;
    private String keyword;
}
