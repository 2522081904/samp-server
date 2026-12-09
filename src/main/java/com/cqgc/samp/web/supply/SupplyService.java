package com.cqgc.samp.web.supply;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.PageArgs;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 投入品与库存业务逻辑。
 *
 * <p>所有出参形状以 agri-web/src/mock/handlers/supply.js 为准（前端页面按它写死），
 * 数据全部来自 bff_supply_item / bff_pesticide_log / bff_plot。
 */
@Service
@RequiredArgsConstructor
public class SupplyService {

    private static final DateTimeFormatter YMD = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter YM = DateTimeFormatter.ofPattern("yyyyMM");

    private final SupplyDao supplyDao;

    // ---------------------------------------------------------------- 库存

    /** GET /supply/stock */
    public Map<String, Object> stockPage(Integer page, Integer size, String keyword, String category,
                                         String status, String warehouse, String lowStock) {
        PageArgs args = PageArgs.of(page, size);
        boolean lowOnly = "true".equalsIgnoreCase(trim(lowStock));
        List<Map<String, Object>> rows = supplyDao.listStock(keyword, category, status, warehouse, lowOnly,
                args.getOffset(), args.getLimit());
        long total = supplyDao.countStock(keyword, category, status, warehouse, lowOnly);
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(stockRow(row));
        }
        return page(list, total, args);
    }

    /** 库存表的一行 → 前端字段（顺序照 spec A14）。 */
    public Map<String, Object> stockRow(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", FrontRows.idOf(row.get("biz_id")));
        out.put("code", FrontRows.text(row.get("code")));
        out.put("name", FrontRows.text(row.get("name")));
        out.put("category", FrontRows.text(row.get("category")));
        out.put("categoryName", FrontRows.text(row.get("category_name")));
        out.put("spec", FrontRows.text(row.get("spec")));
        out.put("unit", FrontRows.text(row.get("unit")));
        out.put("quantity", FrontRows.intOrNull(row.get("quantity")));
        out.put("safetyStock", FrontRows.intOrNull(row.get("safety_stock")));
        out.put("price", FrontRows.dec(row.get("price")));
        out.put("supplier", FrontRows.text(row.get("supplier")));
        out.put("warehouse", FrontRows.text(row.get("warehouse")));
        out.put("status", FrontRows.text(row.get("status")));
        out.put("statusName", FrontRows.text(row.get("status_name")));
        out.put("expiryDate", FrontRows.date(row.get("expiry_date")));
        out.put("updatedAt", FrontRows.dateTime(row.get("updated_at")));
        return out;
    }

    /**
     * POST /supply/stock —— 出入库。
     *
     * <p>只改 bff_supply_item 的 quantity 与 status/status_name，没有流水表可落，
     * 所以返回体里的 log 是本次操作的回执对象（与 mock 形状一致），不持久化。
     */
    public Map<String, Object> changeStock(Map<String, Object> body) {
        String itemKey = trim(firstString(body, "itemId", "code"));
        if (itemKey.isEmpty()) {
            throw BizException.param("缺少农资 itemId");
        }
        String type = trim(firstString(body, "type")).toUpperCase();
        if (!"IN".equals(type) && !"OUT".equals(type)) {
            throw BizException.param("出入库类型仅支持 IN / OUT");
        }
        long quantity = parsePositiveQty(firstString(body, "quantity"));

        Map<String, Object> item = supplyDao.findStockItem(itemKey);
        if (item == null) {
            throw BizException.notFound("农资 " + itemKey);
        }
        long id = ((Number) item.get("id")).longValue();
        long before = item.get("quantity") == null ? 0L : ((Number) item.get("quantity")).longValue();
        String unit = FrontRows.text(item.get("unit"));

        if ("OUT".equals(type) && before < quantity) {
            throw new BizException(40901, "出库数量超过当前库存（现存 " + before + unit + "）");
        }

        int affected = "IN".equals(type)
                ? supplyDao.increaseQuantity(id, quantity)
                : supplyDao.decreaseQuantity(id, quantity);
        if (affected <= 0) {
            // 并发下被别人先扣走，等价于库存不足
            throw new BizException(40901, "出库数量超过当前库存（现存 " + before + unit + "）");
        }

        long after = "IN".equals(type) ? before + quantity : before - quantity;
        Map<String, Object> statusOf = stockStatus(after, intOf(item.get("safety_stock")));
        supplyDao.updateStatus(id, (String) statusOf.get("status"), (String) statusOf.get("statusName"));

        Map<String, Object> updated = supplyDao.findStockItemById(id);
        LocalDateTime now = LocalDateTime.now();
        String operator = trim(firstString(body, "operator"));
        if (operator.isEmpty()) {
            operator = FrontRows.text(UserContext.username());
        }
        Map<String, Object> log = new LinkedHashMap<>();
        // 出入库流水表不在本次 bff_* 表清单内，log 为响应内即时凭证，仅用于前端提示。
        long logSeq = Math.floorMod(System.currentTimeMillis(), 1_000_000L);
        log.put("id", logSeq);
        log.put("logNo", "SL-" + now.format(YM) + "-" + String.format("%04d", logSeq % 10000));
        log.put("itemId", FrontRows.idOf(item.get("biz_id")));
        log.put("itemCode", FrontRows.text(item.get("code")));
        log.put("itemName", FrontRows.text(item.get("name")));
        log.put("type", type);
        log.put("typeName", "IN".equals(type) ? "入库" : "出库");
        log.put("quantity", quantity);
        log.put("unit", unit);
        log.put("beforeQuantity", before);
        log.put("afterQuantity", after);
        log.put("operator", operator);
        log.put("remark", trim(firstString(body, "remark")));
        log.put("createdAt", now.format(FrontRows.DATETIME_FMT));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", stockRow(updated));
        out.put("log", log);
        return out;
    }

    /** 库存状态：与 mock supply.js 的 stockStatus 完全一致。 */
    private Map<String, Object> stockStatus(long quantity, int safetyStock) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (quantity <= 0) {
            out.put("status", "OUT");
            out.put("statusName", "已缺货");
        } else if (quantity <= safetyStock) {
            out.put("status", "LOW");
            out.put("statusName", "库存偏低");
        } else {
            out.put("status", "NORMAL");
            out.put("statusName", "正常");
        }
        return out;
    }

    /** GET /supply/statistics */
    public Map<String, Object> statistics() {
        Map<String, Object> summary = supplyDao.stockSummary();
        List<Map<String, Object>> byCategory = new ArrayList<>();
        for (Map<String, Object> row : supplyDao.stockByCategory()) {
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("name", FrontRows.text(row.get("category_name")));
            one.put("quantity", FrontRows.intOrNull(row.get("quantity")));
            one.put("itemCount", FrontRows.intOrNull(row.get("item_count")));
            byCategory.add(one);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("itemCount", intOf(summary.get("item_count")));
        out.put("totalValue", FrontRows.dec(summary.get("total_value")));
        out.put("lowStockCount", intOf(summary.get("low_stock_count")));
        out.put("byCategory", byCategory);
        return out;
    }

    // ------------------------------------------------------------ 用药台账

    /** GET /supply/pesticide-logs */
    public Map<String, Object> pesticideLogs(Integer page, Integer size, String keyword, String plotId,
                                             String pesticideName, String from, String to) {
        PageArgs args = PageArgs.of(page, size);
        List<Map<String, Object>> rows = supplyDao.listPesticideLogs(keyword, plotId, pesticideName,
                FrontRows.sqlDateTime(FrontRows.parseDateTime(from)),
                FrontRows.sqlDateTime(FrontRows.parseDateTime(to)),
                args.getOffset(), args.getLimit());
        long total = supplyDao.countPesticideLogs(keyword, plotId, pesticideName,
                FrontRows.sqlDateTime(FrontRows.parseDateTime(from)),
                FrontRows.sqlDateTime(FrontRows.parseDateTime(to)));
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(pesticideRow(row));
        }
        return page(list, total, args);
    }

    /** 用药台账的一行 → 前端字段（顺序照 spec A15）。 */
    public Map<String, Object> pesticideRow(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", FrontRows.idOf(row.get("biz_id")));
        out.put("logNo", FrontRows.text(row.get("log_no")));
        out.put("pesticideName", FrontRows.text(row.get("pesticide_name")));
        out.put("activeIngredient", FrontRows.text(row.get("active_ingredient")));
        out.put("formulation", FrontRows.text(row.get("formulation")));
        out.put("dilution", FrontRows.text(row.get("dilution")));
        out.put("dose", FrontRows.dec(row.get("dose")));
        out.put("unit", FrontRows.text(row.get("unit")));
        out.put("plotId", FrontRows.text(row.get("plot_id")));
        out.put("plotName", FrontRows.text(row.get("plot_name")));
        out.put("crop", FrontRows.text(row.get("crop")));
        out.put("appliedAt", FrontRows.dateTime(row.get("applied_at")));
        out.put("operator", FrontRows.text(row.get("operator")));
        out.put("deviceCode", FrontRows.text(row.get("device_code")));
        out.put("safeIntervalDays", FrontRows.intOrNull(row.get("safe_interval_days")));
        out.put("withdrawEndDate", FrontRows.date(row.get("withdraw_end_date")));
        out.put("remark", FrontRows.text(row.get("remark")));
        out.put("createdAt", FrontRows.dateTime(row.get("created_at")));
        return out;
    }

    /** POST /supply/pesticide-logs —— 新建用药记录。 */
    public Map<String, Object> createPesticideLog(Map<String, Object> body) {
        String pesticideName = trim(firstString(body, "pesticideName"));
        String plotKey = trim(firstString(body, "plotId"));
        String appliedAtText = trim(firstString(body, "appliedAt"));
        if (pesticideName.isEmpty() || plotKey.isEmpty() || appliedAtText.isEmpty()) {
            throw BizException.param("农药名称、地块与施用时间不能为空");
        }
        LocalDateTime appliedAt = FrontRows.parseDateTime(appliedAtText);
        if (appliedAt == null) {
            throw BizException.param("施用时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
        BigDecimal dose = parsePositiveDose(firstString(body, "dose"));

        Map<String, Object> plot = supplyDao.findPlot(plotKey);
        if (plot == null) {
            throw BizException.notFound("地块 " + plotKey);
        }

        int safeIntervalDays = intOrDefault(firstString(body, "safeIntervalDays"), 3);
        long bizId = supplyDao.nextPesticideLogBizId();
        String logNo = "PS-" + appliedAt.format(YMD) + "-" + String.format("%03d", bizId);
        String operator = trim(firstString(body, "operator"));
        if (operator.isEmpty()) {
            operator = FrontRows.text(UserContext.username());
        }
        String unit = trim(firstString(body, "unit"));
        if (unit.isEmpty()) {
            unit = "ml/亩";
        }
        LocalDate withdrawEnd = appliedAt.toLocalDate().plusDays(safeIntervalDays);

        supplyDao.insertPesticideLog(bizId, logNo, pesticideName,
                trim(firstString(body, "activeIngredient")),
                trim(firstString(body, "formulation")),
                trim(firstString(body, "dilution")),
                dose.doubleValue(), unit,
                FrontRows.text(plot.get("biz_id")),
                FrontRows.text(plot.get("name")),
                FrontRows.text(plot.get("crop")),
                appliedAt.format(FrontRows.DATETIME_FMT),
                operator,
                trim(firstString(body, "deviceCode")),
                safeIntervalDays,
                FrontRows.sqlDate(withdrawEnd),
                trim(firstString(body, "remark")));

        Map<String, Object> saved = supplyDao.findPesticideLogById(String.valueOf(bizId));
        return pesticideRow(saved);
    }

    // ---------------------------------------------------------------- 工具

    private Map<String, Object> page(List<Map<String, Object>> list, long total, PageArgs args) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("page", args.getPage());
        out.put("size", args.getSize());
        out.put("total", total);
        out.put("list", list);
        return out;
    }

    private static String firstString(Map<String, Object> body, String... keys) {
        if (body == null) {
            return "";
        }
        for (String key : keys) {
            Object v = body.get(key);
            if (v != null) {
                String text = v.toString().trim();
                if (!text.isEmpty()) {
                    return text;
                }
            }
        }
        return "";
    }

    private static long parsePositiveQty(String raw) {
        if (raw.isEmpty()) {
            throw BizException.param("出入库数量必须大于 0");
        }
        try {
            BigDecimal v = new BigDecimal(raw);
            if (v.signum() <= 0) {
                throw BizException.param("出入库数量必须大于 0");
            }
            return v.longValue();
        } catch (NumberFormatException e) {
            throw BizException.param("出入库数量必须大于 0");
        }
    }

    private static BigDecimal parsePositiveDose(String raw) {
        if (raw.isEmpty()) {
            throw BizException.param("施用量必须大于 0");
        }
        try {
            BigDecimal v = new BigDecimal(raw);
            if (v.signum() <= 0) {
                throw BizException.param("施用量必须大于 0");
            }
            return v;
        } catch (NumberFormatException e) {
            throw BizException.param("施用量必须大于 0");
        }
    }

    private static int intOrDefault(String raw, int fallback) {
        if (raw.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int intOf(Object value) {
        Integer v = FrontRows.intOrNull(value);
        return v == null ? 0 : v;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    /** 供 trace 模块复用的分类名（未命中时原样返回 key）。 */
    static String categoryName(String category) {
        return Dicts.supplyCategoryName(category);
    }
}
