package com.cqgc.samp.service;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.dto.UserCreateRequest;
import com.cqgc.samp.dto.UserQuery;
import com.cqgc.samp.dto.UserVO;

/**
 * 用户管理服务（API-25 列表 / 新增）。
 */
public interface UserService {

    PageResult<UserVO> list(UserQuery query);

    UserVO create(UserCreateRequest request);
}
