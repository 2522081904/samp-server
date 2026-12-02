package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.common.PermissionChecker;
import com.cqgc.samp.dto.UserCreateRequest;
import com.cqgc.samp.dto.UserQuery;
import com.cqgc.samp.dto.UserVO;
import com.cqgc.samp.entity.SysUser;
import com.cqgc.samp.mapper.SysAuthMapper;
import com.cqgc.samp.mapper.SysUserMapper;
import com.cqgc.samp.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户管理服务实现：列表不含密码字段，新增时 BCrypt 加密并绑定角色。
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final SysUserMapper userMapper;
    private final SysAuthMapper authMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final PermissionChecker permissionChecker;

    @Override
    public PageResult<UserVO> list(UserQuery query) {
        permissionChecker.require("btn:system:user:query");
        List<UserVO> records = userMapper.listUserPage(emptyToNull(query.getRoleCode()),
                emptyToNull(query.getKeyword()), query.getOffset(), query.getSizeSafe());
        long total = userMapper.countUserPage(emptyToNull(query.getRoleCode()), emptyToNull(query.getKeyword()));
        return PageResult.of(records, total, query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO create(UserCreateRequest request) {
        permissionChecker.require("btn:system:user:add");
        String tenantCode = request.getTenantCode() == null || request.getTenantCode().trim().isEmpty()
                ? "T0001" : request.getTenantCode().trim();
        Long tenantId = authMapper.findTenantIdByCode(tenantCode);
        if (tenantId == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "租户不存在：" + tenantCode);
        }
        if (userMapper.countByUsername(request.getUsername(), tenantId) > 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT, "登录账号已存在：" + request.getUsername());
        }
        Long roleId = authMapper.findRoleIdByCode(request.getRoleCode());
        if (roleId == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "角色不存在：" + request.getRoleCode());
        }
        SysUser user = new SysUser();
        user.setTenantId(tenantId);
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        userMapper.insert(user);
        authMapper.insertUserRole(user.getId(), roleId);

        UserVO vo = new UserVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setRoleCode(request.getRoleCode());
        vo.setStatus(1);
        vo.setCreateTime(LocalDateTime.now());
        return vo;
    }

    private String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
