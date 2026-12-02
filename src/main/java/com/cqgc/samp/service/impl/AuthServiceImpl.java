package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.JwtUtil;
import com.cqgc.samp.dto.LoginRequest;
import com.cqgc.samp.dto.LoginResponse;
import com.cqgc.samp.dto.ProfileVO;
import com.cqgc.samp.entity.SysPermission;
import com.cqgc.samp.entity.SysUser;
import com.cqgc.samp.mapper.SysAuthMapper;
import com.cqgc.samp.mapper.SysPermissionMapper;
import com.cqgc.samp.mapper.SysUserMapper;
import com.cqgc.samp.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 认证服务实现。BCrypt 校验密码，连续失败 5 次锁定 15 分钟（42301）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final int MAX_FAIL = 5;
    private static final int LOCK_MINUTES = 15;

    private final SysUserMapper userMapper;
    private final SysAuthMapper authMapper;
    private final SysPermissionMapper permissionMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public LoginResponse login(LoginRequest request, String clientIp) {
        SysUser user = userMapper.findByUsernameAndTenant(request.getUsername(), request.getTenantCode());
        if (user == null) {
            log.warn("登录失败，账号不存在 username={} tenant={} ip={}",
                    request.getUsername(), request.getTenantCode(), clientIp);
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED, "账号已停用");
        }
        if (user.getLockUntil() != null && user.getLockUntil().isAfter(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SAFETY_LOCKED,
                    "账号已锁定，请于 " + user.getLockUntil() + " 后重试");
        }
        if (!encoder.matches(request.getPassword(), user.getPassword())) {
            userMapper.increaseFailCount(user.getId());
            SysUser fresh = userMapper.findById(user.getId());
            int fails = fresh == null || fresh.getLoginFailCount() == null ? 0 : fresh.getLoginFailCount();
            if (fails >= MAX_FAIL) {
                userMapper.lockAccount(user.getId(), LOCK_MINUTES);
                log.warn("账号连续登录失败达阈值被锁定 userId={} fails={}", user.getId(), fails);
                throw new BusinessException(ErrorCode.SAFETY_LOCKED,
                        "账号连续登录失败 " + fails + " 次，已锁定 " + LOCK_MINUTES + " 分钟");
            }
            throw new BusinessException(ErrorCode.LOGIN_FAILED,
                    "账号或密码错误，还可尝试 " + (MAX_FAIL - fails) + " 次");
        }
        userMapper.markLoginSuccess(user.getId());
        String roleCode = authMapper.findRoleCodeByUserId(user.getId());
        if (roleCode == null) {
            roleCode = "FARMER";
        }
        String token = jwtUtil.issue(user.getId(), user.getUsername(), roleCode);
        LoginResponse resp = new LoginResponse();
        resp.setToken(token);
        resp.setExpiresIn(jwtUtil.getExpireSeconds());
        resp.setUserInfo(new LoginResponse.UserInfo(user.getId(), user.getUsername(), roleCode));
        log.info("登录成功 userId={} username={} role={} ip={}", user.getId(), user.getUsername(), roleCode, clientIp);
        return resp;
    }

    @Override
    public ProfileVO profile(Long userId) {
        SysUser user = userMapper.findById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户不存在或已注销");
        }
        ProfileVO vo = new ProfileVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());

        Map<String, Object> role = authMapper.findRoleByUserId(userId);
        if (role != null) {
            Object rc = role.get("roleCode");
            Object rn = role.get("roleName");
            vo.setRoleCode(rc == null ? null : rc.toString());
            vo.setRoleName(rn == null ? null : rn.toString());
        }
        Map<String, Object> tenant = authMapper.findTenantByUserId(userId);
        if (tenant != null) {
            Object tc = tenant.get("tenantCode");
            Object tn = tenant.get("tenantName");
            vo.setTenantCode(tc == null ? null : tc.toString());
            vo.setTenantName(tn == null ? null : tn.toString());
        }

        List<String> perms = permissionMapper.listPermCodesByUserId(userId);
        vo.setPermissions(perms);
        vo.setPermissionTree(buildTree(permissionMapper.listAll(), perms));
        return vo;
    }

    /** 按用户权限码裁剪全部菜单权限，组装父子树（按钮权限不进树，只在 permissions 列表里）。 */
    private List<ProfileVO.PermNode> buildTree(List<SysPermission> all, List<String> granted) {
        Map<Long, ProfileVO.PermNode> nodeMap = new LinkedHashMap<>();
        Map<Long, Long> parentMap = new LinkedHashMap<>();
        for (SysPermission p : all) {
            if (!"MENU".equals(p.getPermType())) {
                continue;
            }
            if (!granted.contains(p.getPermCode())) {
                continue;
            }
            ProfileVO.PermNode node = new ProfileVO.PermNode();
            node.setPermId(p.getId());
            node.setPermCode(p.getPermCode());
            node.setPermName(p.getPermName());
            node.setPermType(p.getPermType());
            node.setPath(p.getPath());
            node.setChildren(new ArrayList<>());
            nodeMap.put(p.getId(), node);
            parentMap.put(p.getId(), p.getParentId());
        }
        List<ProfileVO.PermNode> roots = new ArrayList<>();
        for (Map.Entry<Long, ProfileVO.PermNode> e : nodeMap.entrySet()) {
            Long parentId = parentMap.get(e.getKey());
            ProfileVO.PermNode parent = parentId == null ? null : nodeMap.get(parentId);
            if (parent == null) {
                roots.add(e.getValue());
            } else {
                parent.getChildren().add(e.getValue());
            }
        }
        return roots;
    }
}
