package com.cqgc.samp.web.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 枚举 → 中文名字典。
 *
 * <p>本类的中文名 <b>逐字照抄</b> {@code agri-web/src/mock/db.js} 里的常量，
 * 保证切换真实后端后页面文案与 mock 期间完全一致。未命中的 code 原样返回，
 * 让前端至少能看到原始值而不是空白。
 */
public final class Dicts {

    private Dicts() {
    }

    // ---------------------------------------------------------------- 设备

    /** DEVICE_TYPES：设备类型码 → 中文名 */
    private static final Map<String, String> DEVICE_TYPE_NAMES;

    /** DEVICE_TYPES：设备类型码 → 分类（SENSOR/CAMERA/ACTUATOR） */
    private static final Map<String, String> DEVICE_TYPE_CATEGORY;

    /** CATEGORY_NAMES：设备分类码 → 中文名 */
    private static final Map<String, String> CATEGORY_NAMES;

    /** DEVICE_STATUS_NAMES：设备状态码 → 中文名 */
    private static final Map<String, String> DEVICE_STATUS_NAMES;

    static {
        Map<String, String> typeNames = new LinkedHashMap<>();
        Map<String, String> typeCategory = new LinkedHashMap<>();
        putDeviceType(typeNames, typeCategory, "TH", "温湿度传感器", "SENSOR");
        putDeviceType(typeNames, typeCategory, "LUX", "光照传感器", "SENSOR");
        putDeviceType(typeNames, typeCategory, "CO2", "CO₂浓度传感器", "SENSOR");
        putDeviceType(typeNames, typeCategory, "SM", "土壤墒情仪", "SENSOR");
        putDeviceType(typeNames, typeCategory, "WS", "小型气象站", "SENSOR");
        putDeviceType(typeNames, typeCategory, "CAM", "高清球机", "CAMERA");
        putDeviceType(typeNames, typeCategory, "VALVE", "灌溉电磁阀", "ACTUATOR");
        putDeviceType(typeNames, typeCategory, "FAN", "环流风机", "ACTUATOR");
        putDeviceType(typeNames, typeCategory, "LIGHT", "补光灯", "ACTUATOR");
        putDeviceType(typeNames, typeCategory, "CURTAIN", "卷帘", "ACTUATOR");
        DEVICE_TYPE_NAMES = Collections.unmodifiableMap(typeNames);
        DEVICE_TYPE_CATEGORY = Collections.unmodifiableMap(typeCategory);

        Map<String, String> categories = new LinkedHashMap<>();
        categories.put("SENSOR", "传感器");
        categories.put("CAMERA", "视频设备");
        categories.put("ACTUATOR", "执行设备");
        CATEGORY_NAMES = Collections.unmodifiableMap(categories);

        Map<String, String> deviceStatus = new LinkedHashMap<>();
        deviceStatus.put("ONLINE", "在线");
        deviceStatus.put("OFFLINE", "离线");
        deviceStatus.put("FAULT", "故障");
        DEVICE_STATUS_NAMES = Collections.unmodifiableMap(deviceStatus);
    }

    private static void putDeviceType(Map<String, String> names, Map<String, String> categories,
                                      String code, String name, String category) {
        names.put(code, name);
        categories.put(code, category);
    }

    /** 设备类型 → 中文名，如 TH → 温湿度传感器 */
    public static String deviceTypeName(String type) {
        return lookup(DEVICE_TYPE_NAMES, type);
    }

    /** 设备类型 → 设备分类，如 TH → SENSOR */
    public static String deviceCategory(String type) {
        return lookup(DEVICE_TYPE_CATEGORY, type);
    }

    /** 设备分类 → 中文名，如 SENSOR → 传感器 */
    public static String deviceCategoryName(String category) {
        return lookup(CATEGORY_NAMES, category);
    }

    /** 设备状态 → 中文名，如 ONLINE → 在线 */
    public static String deviceStatusName(String status) {
        return lookup(DEVICE_STATUS_NAMES, status);
    }

    // ---------------------------------------------------------------- 告警

    /** ALARM_LEVEL_NAMES */
    private static final Map<String, String> ALARM_LEVEL_NAMES = Map.of(
            "CRITICAL", "严重",
            "MAJOR", "重要",
            "MINOR", "次要");

    /** ALARM_STATUS_NAMES */
    private static final Map<String, String> ALARM_STATUS_NAMES = Map.of(
            "PENDING", "待处置",
            "CONFIRMED", "已确认",
            "RESOLVED", "已处置",
            "IGNORED", "已忽略");

    /** ALARM_TEMPLATES[].typeName：告警类型码 → 中文名 */
    private static final Map<String, String> ALARM_TYPE_NAMES = Map.of(
            "TEMPERATURE_HIGH", "温度超上限",
            "HUMIDITY_HIGH", "湿度过高",
            "SOIL_DRY", "土壤缺水",
            "CO2_LOW", "CO₂ 偏低",
            "DEVICE_OFFLINE", "设备离线",
            "LIGHT_LOW", "光照不足",
            "VALVE_FAULT", "执行器故障");

    public static String alarmLevelName(String level) {
        return lookup(ALARM_LEVEL_NAMES, level);
    }

    public static String alarmStatusName(String status) {
        return lookup(ALARM_STATUS_NAMES, status);
    }

    public static String alarmTypeName(String type) {
        return lookup(ALARM_TYPE_NAMES, type);
    }

    // ---------------------------------------------------------------- 农事

    /** PLAN_STATUS_NAMES */
    private static final Map<String, String> PLAN_STATUS_NAMES = Map.of(
            "DRAFT", "草稿",
            "DISPATCHED", "已派单",
            "DOING", "执行中",
            "DONE", "已完成",
            "CANCELLED", "已取消");

    /** TASK_STATUS_NAMES */
    private static final Map<String, String> TASK_STATUS_NAMES = Map.of(
            "PENDING", "待执行",
            "DOING", "进行中",
            "DONE", "已完成",
            "CANCELLED", "已取消",
            "OVERDUE", "已逾期");

    /** SUPPLY_CATEGORY_NAMES */
    private static final Map<String, String> SUPPLY_CATEGORY_NAMES = Map.of(
            "FERTILIZER", "肥料",
            "PESTICIDE", "农药",
            "SEED", "种子种苗",
            "OTHER", "其他物资");

    /** 库存状态（mock handlers/supply.js stockStatus） */
    private static final Map<String, String> STOCK_STATUS_NAMES = Map.of(
            "OUT", "已缺货",
            "LOW", "库存偏低",
            "NORMAL", "正常");

    /** HARVEST_STATUS_NAMES */
    private static final Map<String, String> HARVEST_STATUS_NAMES = Map.of(
            "PENDING", "待检",
            "INSPECTING", "检测中",
            "QUALIFIED", "检测合格",
            "REJECTED", "检测不合格");

    /** INSPECTION_CONCLUSION_NAMES */
    private static final Map<String, String> INSPECTION_CONCLUSION_NAMES = Map.of(
            "PASS", "合格",
            "FAIL", "不合格");

    public static String planStatusName(String status) {
        return lookup(PLAN_STATUS_NAMES, status);
    }

    public static String taskStatusName(String status) {
        return lookup(TASK_STATUS_NAMES, status);
    }

    public static String supplyCategoryName(String category) {
        return lookup(SUPPLY_CATEGORY_NAMES, category);
    }

    /** 农资库存状态，如 LOW → 库存偏低 */
    public static String stockStatusName(String status) {
        return lookup(STOCK_STATUS_NAMES, status);
    }

    public static String harvestStatusName(String status) {
        return lookup(HARVEST_STATUS_NAMES, status);
    }

    public static String inspectionConclusionName(String conclusion) {
        return lookup(INSPECTION_CONCLUSION_NAMES, conclusion);
    }

    // ---------------------------------------------------------------- 产销

    /** GOODS_CATEGORY_NAMES */
    private static final Map<String, String> GOODS_CATEGORY_NAMES = Map.of(
            "VEGETABLE", "蔬菜",
            "FRUIT", "水果",
            "GRAIN", "粮油",
            "MEDICINE", "中药材");

    /** ORDER_STATUS_NAMES */
    private static final Map<String, String> ORDER_STATUS_NAMES = Map.of(
            "PENDING", "待付款",
            "PAID", "待发货",
            "SHIPPED", "已发货",
            "DONE", "已完成",
            "CANCELLED", "已取消");

    /** 商品上下架状态（mock db.js goodsList） */
    private static final Map<String, String> GOODS_STATUS_NAMES = Map.of(
            "ON", "在售",
            "OFF", "已下架");

    /** 客户等级（mock db.js customers） */
    private static final Map<String, String> CUSTOMER_LEVEL_NAMES = Map.of(
            "VIP", "重点客户",
            "NORMAL", "普通客户");

    public static String goodsCategoryName(String category) {
        return lookup(GOODS_CATEGORY_NAMES, category);
    }

    public static String orderStatusName(String status) {
        return lookup(ORDER_STATUS_NAMES, status);
    }

    /** 商品状态：ON → 在售，OFF → 已下架 */
    public static String goodsStatusName(String status) {
        return lookup(GOODS_STATUS_NAMES, status);
    }

    public static String customerLevelName(String level) {
        return lookup(CUSTOMER_LEVEL_NAMES, level);
    }

    // ---------------------------------------------------------------- 分析与报表

    /** REPORT_TYPE_NAMES */
    private static final Map<String, String> REPORT_TYPE_NAMES = Map.of(
            "YIELD", "产量分析",
            "INPUT", "投入品分析",
            "ALARM", "告警分析",
            "TRACE", "溯源分析",
            "TRADE", "产销分析");

    /** DIAGNOSIS_TYPE_NAMES */
    private static final Map<String, String> DIAGNOSIS_TYPE_NAMES = Map.of(
            "GROWTH", "长势分析",
            "PEST", "虫害识别",
            "DISEASE", "病害识别");

    /** 诊断状态（mock db.js aiDiagnoses 固定 DONE） */
    private static final Map<String, String> DIAGNOSIS_STATUS_NAMES = Map.of(
            "PENDING", "排队中",
            "RUNNING", "识别中",
            "DONE", "已完成",
            "FAILED", "识别失败");

    /** 报表状态（mock db.js reports 固定 READY） */
    private static final Map<String, String> REPORT_STATUS_NAMES = Map.of(
            "GENERATING", "生成中",
            "READY", "已生成",
            "FAILED", "生成失败");

    public static String reportTypeName(String type) {
        return lookup(REPORT_TYPE_NAMES, type);
    }

    public static String reportStatusName(String status) {
        return lookup(REPORT_STATUS_NAMES, status);
    }

    public static String diagnosisTypeName(String type) {
        return lookup(DIAGNOSIS_TYPE_NAMES, type);
    }

    public static String diagnosisStatusName(String status) {
        return lookup(DIAGNOSIS_STATUS_NAMES, status);
    }

    // ---------------------------------------------------------------- 控制

    /** 指令状态：mock handlers/ctl.js 的「下发中 / 执行成功」，以及 DB 的 SENT/ACKED/FAILED */
    private static final Map<String, String> COMMAND_STATUS_NAMES = Map.of(
            "PENDING", "下发中",
            "SENT", "下发中",
            "ACKED", "执行成功",
            "SUCCESS", "执行成功",
            "FAILED", "执行失败");

    /** 控制日志执行结果（mock db.js controlLogs） */
    private static final Map<String, String> LOG_STATUS_NAMES = Map.of(
            "SUCCESS", "执行成功",
            "FAILED", "执行失败");

    public static String commandStatusName(String status) {
        return lookup(COMMAND_STATUS_NAMES, status);
    }

    public static String logStatusName(String status) {
        return lookup(LOG_STATUS_NAMES, status);
    }

    // ---------------------------------------------------------------- 用户与角色

    /** 用户状态：mock 用 ENABLED/DISABLED，DB 用 1/0，两种入参都认 */
    private static final Map<String, String> USER_STATUS_NAMES = Map.of(
            "ENABLED", "正常",
            "DISABLED", "已停用",
            "1", "正常",
            "0", "已停用");

    /** 角色码 → 中文名（与 mock db.js roles[].name 一致） */
    private static final Map<String, String> ROLE_NAMES = Map.of(
            "ADMIN", "超级管理员",
            "OPS", "运维工程师",
            "FARMER", "基地农户",
            "SUPERVISOR", "质量监管员");

    public static String userStatusName(String status) {
        return lookup(USER_STATUS_NAMES, status);
    }

    /** 角色码 → 中文名，如 ADMIN → 超级管理员 */
    public static String roleCodeName(String roleCode) {
        return lookup(ROLE_NAMES, roleCode);
    }

    // ---------------------------------------------------------------- 溯源

    /** 溯源码/批次有效状态（mock db.js traceCodes、handlers/trace.js） */
    private static final Map<String, String> TRACE_STATUS_NAMES = Map.of(
            "VALID", "有效",
            "VOID", "已作废");

    public static String traceStatusName(String status) {
        return lookup(TRACE_STATUS_NAMES, status);
    }

    // ---------------------------------------------------------------- 内部

    /**
     * 查表，未命中或入参为空时原样返回（前端至少能看到原始值）。
     */
    private static String lookup(Map<String, String> dict, String code) {
        if (code == null) {
            return null;
        }
        String trimmed = code.trim();
        if (trimmed.isEmpty()) {
            return code;
        }
        String name = dict.get(trimmed);
        return name == null ? code : name;
    }
}
