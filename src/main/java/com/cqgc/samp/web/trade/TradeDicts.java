package com.cqgc.samp.web.trade;

import com.cqgc.samp.web.common.Dicts;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 产销对接模块的私有小字典。
 *
 * <p>基座 {@link Dicts} 的 {@code GOODS_STATUS_NAMES} 只有 {@code ON=在售 / OFF=已下架}，
 * 而 {@code bff_goods.status} 实际存的是 {@code ON_SALE / OFF_SHELF}。为了让列表里的
 * {@code statusName} 与 mock 期间一致（在售/已下架），这里补一份映射，
 * 未命中时才回落到 {@link Dicts}，再未命中才原样返回码值。
 */
public final class TradeDicts {

    /** 商品状态补充字典（DB 口径） */
    private static final Map<String, String> GOODS_STATUS_NAMES;

    static {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("ON_SALE", "在售");
        map.put("OFF_SHELF", "已下架");
        map.put("ON", "在售");
        map.put("OFF", "已下架");
        GOODS_STATUS_NAMES = Map.copyOf(map);
    }

    private TradeDicts() {
    }

    /** 商品状态码 → 中文名；未命中回落基座字典，再未命中返回原码 */
    public static String goodsStatusName(String code) {
        if (code == null) {
            return null;
        }
        String key = code.trim().toUpperCase();
        String name = GOODS_STATUS_NAMES.get(key);
        if (name != null) {
            return name;
        }
        String fallback = Dicts.goodsStatusName(code);
        return fallback == null ? code : fallback;
    }

    /**
     * 字典优先 + 库内冗余列兜底：字典能翻译（返回值不等于原码）就用字典，
     * 否则用库里存的 name 列，最后退回原码。
     */
    public static String preferDict(String dictValue, String code, String stored) {
        if (dictValue != null && (code == null || !dictValue.equals(code))) {
            return dictValue;
        }
        if (stored != null && !stored.isEmpty()) {
            return stored;
        }
        return code == null ? "" : code;
    }
}
