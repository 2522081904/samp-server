package com.cqgc.samp.web.ctl;

import java.util.Map;

/**
 * ctl 模块私有字典。
 *
 * <p><b>为什么不放进基座 {@code com.cqgc.samp.web.common.Dicts}：</b>
 * 那是六个模块共享的契约类，本轮任何改动都会波及其他 5 个 agent 与主仓。
 * 这里只补 ctl 自己用得上、而 {@code Dicts} 确实没有的码表
 * （指令动作、控制来源、策略动作、监测指标、安全锁动作），
 * 文案逐字对齐 {@code agri-web/src/mock/handlers/ctl.js:30-37} 与
 * {@code weekwork/wk5/spec.json} A09 快照里已有的中文名。
 *
 * <p>未命中的 code 原样返回，与 {@code Dicts.lookup} 的行为保持一致。
 */
final class CtlDicts {

    private CtlDicts() {
    }

    /** 指令动作：ON / OFF / OPEN / CLOSE / SET_MODE / RESTART（mock ACTION_NAMES） */
    private static final Map<String, String> ACTION_NAMES = Map.of(
            "ON", "开机",
            "OFF", "停机",
            "OPEN", "开启",
            "CLOSE", "关闭",
            "SET_MODE", "切换模式",
            "RESTART", "重启");

    /** 控制来源：策略联动 / 人工下发（spec A09 sourceName） */
    private static final Map<String, String> SOURCE_NAMES = Map.of(
            "STRATEGY", "策略联动",
            "MANUAL", "人工下发");

    /** 策略联动动作（bff_strategy.action 的取值域） */
    private static final Map<String, String> STRATEGY_ACTION_NAMES = Map.of(
            "OPEN_FAN", "开启风机",
            "OPEN_HEATER", "开启加温",
            "OPEN_VALVE", "开启灌溉",
            "OPEN_LIGHT", "开启补光",
            "OPEN_CO2", "开启补气",
            "SEND_ALARM", "仅推送告警");

    /** 监测指标（bff_strategy.metric 的取值域，中文名取自策略表的 metric_name） */
    private static final Map<String, String> METRIC_NAMES = Map.of(
            "temperature", "空气温度",
            "humidity", "空气湿度",
            "soilMoisture", "土壤含水率",
            "light", "光照强度",
            "co2", "CO₂ 浓度");

    /** 安全锁动作：哨兵记录里 action 列的取值域 */
    static final String LOCK_ON = "LOCK_ON";
    static final String LOCK_OFF = "LOCK_OFF";

    private static final Map<String, String> LOCK_ACTION_NAMES = Map.of(
            LOCK_ON, "安全锁开启",
            LOCK_OFF, "安全锁解除");

    /** 指令动作 → 中文名 */
    static String actionName(String action) {
        return lookup(ACTION_NAMES, action);
    }

    /** 指令动作是否白名单内（下发前的合法性校验） */
    static boolean isActionAllowed(String action) {
        return action != null && ACTION_NAMES.containsKey(action.trim());
    }

    /** 控制来源 → 中文名 */
    static String sourceName(String source) {
        return lookup(SOURCE_NAMES, source);
    }

    /**
     * 策略动作 → 中文名。
     *
     * <p>先查策略域动作表（{@code OPEN_FAN} 这类种子码），未命中再落到指令动作表
     * （{@code ON/OFF/OPEN/CLOSE/SET_MODE}）——前端
     * {@code agri-web/src/views/iot/StrategyConfig.vue:245 actionsForType()}
     * 提交的正是后者，两套码在 {@code bff_strategy.action} 里并存，这里都认。
     */
    static String strategyActionName(String action) {
        String name = lookup(STRATEGY_ACTION_NAMES, action);
        if (name != null && !name.equals(action == null ? null : action.trim())) {
            return name;
        }
        return lookup(ACTION_NAMES, action);
    }

    /** 监测指标 → 中文名 */
    static String metricName(String metric) {
        return lookup(METRIC_NAMES, metric);
    }

    /** 安全锁动作 → 中文名 */
    static String lockActionName(String action) {
        return lookup(LOCK_ACTION_NAMES, action);
    }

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
