package com.cqgc.samp.web.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 页面路径 → 权限码映射，逐字照抄 {@code agri-web/src/constants/permissions.js}
 * 的 {@code MENU_PERMISSION_CODES}（29 条）。
 *
 * <p>用于 /auth/me 过滤菜单。表中没有的路径视为「无需权限」，一律放行。
 */
public final class FrontPermsConstants {

    private static final Map<String, String> MENU_PERMISSION_CODES;

    static {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("/iot/env", "iot:env:view");
        map.put("/iot/history", "iot:history:view");
        map.put("/iot/devices", "iot:device:list");
        map.put("/iot/devices/detail", "iot:device:detail");
        map.put("/iot/patrol", "iot:patrol:view");
        map.put("/iot/video", "iot:video:view");
        map.put("/iot/control", "iot:control");
        map.put("/iot/strategy", "iot:strategy:view");
        map.put("/iot/control/log", "ctl:log:view");
        map.put("/analysis/overview", "analysis:overview:view");
        map.put("/reports", "report:view");
        map.put("/analysis/ai", "ai:view");
        map.put("/gis/map", "gis:map:view");
        map.put("/gis/stats", "gis:stats:view");
        map.put("/farm/plans", "farm:plan:view");
        map.put("/farm/tasks", "farm:task:view");
        map.put("/farm/inputs", "farm:input:view");
        map.put("/farm/inputs/ledger", "farm:ledger:view");
        map.put("/farm/inputs/inventory", "farm:inventory:view");
        map.put("/farm/harvest", "farm:harvest:view");
        map.put("/trace/batches", "trace:batch:view");
        map.put("/trace/edit", "trace:edit");
        map.put("/trace/lab", "trace:lab:view");
        map.put("/iot/alerts", "alarm:view");
        map.put("/iot/alerts/handle", "alarm:handle");
        map.put("/commerce/orders", "trade:order:view");
        map.put("/commerce/products", "trade:goods:view");
        map.put("/system/users", "system:user:view");
        map.put("/system/perm", "system:perm:view");
        MENU_PERMISSION_CODES = Collections.unmodifiableMap(map);
    }

    private FrontPermsConstants() {
    }

    /** 路径 → 权限码；无映射返回 null（表示无需权限） */
    public static String menuPermissionCode(String path) {
        return path == null ? null : MENU_PERMISSION_CODES.get(path);
    }

    /** 只读视图，供测试/审计核对条数 */
    public static Map<String, String> all() {
        return MENU_PERMISSION_CODES;
    }
}
