package com.cqgc.samp.web.support;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 前端权限码推导。
 *
 * <p><b>为什么按角色码硬映射，而不是读 {@code sys_permission}：</b>
 * 数据库那张表的 {@code perm_code} 是 {@code menu:iot} 的另一套口径，
 * 与前端 29 个 {@code iot:env:view} 形式的码完全不交集。前端菜单和按钮
 * 全靠 {@code agri-web/src/constants/permissions.js} 这套码判定，所以这里
 * 逐字照抄 {@code agri-web/src/mock/db.js} 的 {@code roles[].perms}，
 * 保证 admin 之外的角色切换后看到的东西与 mock 期间一致。
 */
public final class FrontPerms {

    /** 管理员的通配权限码，前端 isSuperAdmin 判据 */
    public static final String WILDCARD = "*";

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_OPS = "OPS";
    public static final String ROLE_FARMER = "FARMER";
    public static final String ROLE_SUPERVISOR = "SUPERVISOR";

    /** 角色码 → 权限码列表（顺序与 mock db.js 一致） */
    private static final Map<String, List<String>> ROLE_PERMS;

    static {
        Map<String, List<String>> map = new LinkedHashMap<>();

        map.put(ROLE_ADMIN, List.of(WILDCARD));

        map.put(ROLE_OPS, List.of(
                "iot:env:view",
                "iot:device:list",
                "iot:device:detail",
                "iot:patrol:view",
                "iot:video:view",
                "iot:control",
                "ctl:log:view",
                "alarm:view",
                "alarm:handle",
                "iot:device:edit",
                "iot:control:execute",
                "iot:video:control"));

        map.put(ROLE_FARMER, List.of(
                "iot:env:view",
                "iot:history:view",
                "iot:device:detail",
                "iot:control",
                "alarm:view",
                "analysis:overview:view",
                "ai:view",
                "gis:map:view",
                "gis:stats:view",
                "farm:task:view",
                "farm:input:view",
                "farm:inventory:view",
                "farm:harvest:view",
                "trace:batch:view",
                "trace:edit",
                "trace:lab:view",
                "farm:record:write",
                "harvest:write",
                "trace:write"));

        map.put(ROLE_SUPERVISOR, List.of(
                "iot:env:view",
                "iot:device:detail",
                "alarm:view",
                "farm:ledger:view",
                "trace:edit",
                "trace:lab:view",
                "inspection:write",
                "trace:write"));

        ROLE_PERMS = Collections.unmodifiableMap(map);
    }

    private FrontPerms() {
    }

    /**
     * 角色码 → 前端权限码列表。未知角色（含 null）返回空列表，不抛异常，
     * 让菜单过滤自然退化成「什么都没有」而不是 500。
     */
    public static List<String> permsOf(String roleCode) {
        if (roleCode == null) {
            return new ArrayList<>();
        }
        List<String> perms = ROLE_PERMS.get(roleCode.trim().toUpperCase());
        return perms == null ? new ArrayList<>() : new ArrayList<>(perms);
    }

    /** 是否管理员（拥有通配权限） */
    public static boolean isAdmin(String roleCode) {
        return roleCode != null && ROLE_ADMIN.equalsIgnoreCase(roleCode.trim());
    }

    /**
     * 权限判定：管理员全放行，其余看列表里是否含该码。
     */
    public static boolean has(List<String> perms, String code) {
        if (code == null) {
            return true;
        }
        if (perms == null) {
            return false;
        }
        return perms.contains(WILDCARD) || perms.contains(code);
    }
}
