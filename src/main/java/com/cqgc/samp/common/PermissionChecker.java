package com.cqgc.samp.common;

import com.cqgc.samp.mapper.SysPermissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 权限校验：按权限码判断当前登录用户是否可执行（ADMIN 全放行）。
 */
@Component
@RequiredArgsConstructor
public class PermissionChecker {

    private final SysPermissionMapper permissionMapper;

    public boolean has(String permCode) {
        Long userId = UserContext.userId();
        if (userId == null) {
            return false;
        }
        String role = UserContext.roleCode();
        if ("ADMIN".equals(role)) {
            return true;
        }
        List<String> perms = permissionMapper.listPermCodesByUserId(userId);
        return perms != null && perms.contains(permCode);
    }

    public void require(String permCode) {
        if (!has(permCode)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无访问权限：" + permCode);
        }
    }
}
