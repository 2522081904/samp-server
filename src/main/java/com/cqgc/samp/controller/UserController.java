package com.cqgc.samp.controller;

import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.common.Result;
import com.cqgc.samp.dto.UserCreateRequest;
import com.cqgc.samp.dto.UserQuery;
import com.cqgc.samp.dto.UserVO;
import com.cqgc.samp.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户管理控制器：API-25 GET / POST /api/v1/users。
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /** API-25-1 GET /api/v1/users */
    @GetMapping
    public Result<PageResult<UserVO>> list(@Valid UserQuery query) {
        return Result.ok(userService.list(query));
    }

    /** API-25-2 POST /api/v1/users */
    @PostMapping
    public Result<UserVO> create(@Valid @RequestBody UserCreateRequest request) {
        return Result.ok("新增成功", userService.create(request));
    }
}
