package com.cqgc.samp.dto;

import lombok.Data;

import java.util.List;

/**
 * 当前用户信息（API-02），含权限列表与权限树。
 */
@Data
public class ProfileVO {

    private Long userId;
    private String username;
    private String realName;
    private String roleCode;
    private String roleName;
    private String tenantCode;
    private String tenantName;
    private String phone;
    private String email;
    private List<String> permissions;
    private List<PermNode> permissionTree;

    @Data
    public static class PermNode {
        private Long permId;
        private String permCode;
        private String permName;
        private String permType;
        private String path;
        private List<PermNode> children;
    }
}
