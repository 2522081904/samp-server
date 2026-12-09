package com.cqgc.samp.web.support;

import com.cqgc.samp.web.common.FrontPermsConstants;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单树，逐字照抄 {@code agri-web/src/mock/db.js} 的 {@code MENU_GROUPS}
 * （9 组 / 30 个页面）与 {@code agri-web/src/constants/permissions.js} 的
 * {@code MENU_PERMISSION_CODES}。
 *
 * <p>过滤规则同 mock 的 {@code filterMenuGroups}：条目没有对应权限码的放行，
 * 有权限码但当前用户不具备的剔除；组内条目全被剔除后整组丢弃。
 */
public final class FrontMenus {

    /** 一个菜单条目 */
    public record Item(String path, String title, String pageId) {
    }

    /** 一个菜单组 */
    public record Group(String title, List<Item> items) {
    }

    private static final List<Group> MENU_GROUPS = buildGroups();

    private FrontMenus() {
    }

    private static List<Group> buildGroups() {
        List<Group> groups = new ArrayList<>();

        groups.add(new Group("物联网感知监测", List.of(
                new Item("/iot/env", "环境数据监测", "P002"),
                new Item("/iot/history", "历史数据与趋势", "P004"),
                new Item("/iot/devices", "设备总览", "P005"),
                new Item("/iot/devices/detail", "设备详情", "P003"),
                new Item("/iot/patrol", "设备巡检与离线排查", "P006"),
                new Item("/iot/video", "视频监控", "P013"))));

        groups.add(new Group("远程智能控制", List.of(
                new Item("/iot/control", "远程控制", "P007"),
                new Item("/iot/strategy", "策略联动配置", "P008"),
                new Item("/iot/control/log", "控制日志", "P009"))));

        groups.add(new Group("数据中心与AI分析", List.of(
                new Item("/analysis/overview", "数据分析总览", "P010"),
                new Item("/reports", "报表中心", "P011"),
                new Item("/analysis/ai", "长势与病虫害识别", "P012"))));

        groups.add(new Group("GIS地理信息", List.of(
                new Item("/gis/map", "GIS 一张图", "P014"),
                new Item("/gis/stats", "空间统计与图层", "P024"))));

        groups.add(new Group("生产农事管理", List.of(
                new Item("/farm/plans", "农事计划管理", "P015"),
                new Item("/farm/tasks", "农事工单与打卡", "P016"),
                new Item("/farm/inputs", "农资档案与领用", "P017"),
                new Item("/farm/inputs/ledger", "出库与投入品台账", "P018"),
                new Item("/farm/inputs/inventory", "库存与低库存预警", "P019"),
                new Item("/farm/harvest", "采收批次登记", "P020"))));

        groups.add(new Group("质量安全溯源", List.of(
                new Item("/trace/batches", "溯源批次与二维码", "P021"),
                new Item("/trace/edit", "溯源信息编辑与预览", "P022"),
                new Item("/trace/lab", "检测报告与送检", "P023"))));

        groups.add(new Group("告警消息中心", List.of(
                new Item("/iot/alerts", "告警列表", "P025"),
                new Item("/iot/alerts/handle", "告警处置与统计", "P026"))));

        groups.add(new Group("产销对接与订单", List.of(
                new Item("/commerce/orders", "订单管理", "P027"),
                new Item("/commerce/products", "商品与客户档案", "P028"))));

        groups.add(new Group("系统后台管理", List.of(
                new Item("/system/users", "用户与角色管理", "P029"),
                new Item("/system/perm", "权限配置与接口对接", "P030"))));

        return List.copyOf(groups);
    }

    /** 全部菜单组（未过滤），只读 */
    public static List<Group> all() {
        return MENU_GROUPS;
    }

    /**
     * 按权限码过滤菜单，返回 {@code [{title, items:[{path,title,pageId}]}]}。
     * 结构与 mock 完全一致（键顺序 title → items）。
     */
    public static List<Map<String, Object>> filter(List<String> perms) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Group group : MENU_GROUPS) {
            List<Map<String, Object>> items = new ArrayList<>();
            for (Item item : group.items()) {
                String code = FrontPermsConstants.menuPermissionCode(item.path());
                if (code == null || FrontPerms.has(perms, code)) {
                    Map<String, Object> entry = new LinkedHashMap<>(4);
                    entry.put("path", item.path());
                    entry.put("title", item.title());
                    entry.put("pageId", item.pageId());
                    items.add(entry);
                }
            }
            if (items.isEmpty()) {
                continue;
            }
            Map<String, Object> entry = new LinkedHashMap<>(4);
            entry.put("title", group.title());
            entry.put("items", items);
            result.add(entry);
        }
        return result;
    }
}
