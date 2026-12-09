package com.cqgc.samp.web.trade;

import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.PageArgs;
import com.cqgc.samp.web.common.Rows;
import com.cqgc.samp.common.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 产销对接业务服务。
 *
 * <p>契约来源：{@code agri-web/src/mock/handlers/trade.js}。所有错误码 / 文案 / 默认值
 * 都按 mock 分支一一对应，前端不改一行即可切换。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TradeService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_YMD = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final TradeDao tradeDao;

    // ================================================================ 订单

    /** GET /trade/orders：status / customerId 精确，keyword 跨 4 列，from/to 按 createdAt 闭区间 */
    public FrontPage<Map<String, Object>> listOrders(String keyword, String status, String customerId,
                                                     String from, String to, Integer page, Integer size) {
        PageArgs args = PageArgs.of(page, size);
        long total = tradeDao.countOrders(status, customerId, keyword, from, to);
        List<Map<String, Object>> rows = total == 0
                ? new ArrayList<>()
                : tradeDao.listOrders(status, customerId, keyword, from, to, args.getOffset(), args.getSize());
        return FrontPage.of(toOrderViews(rows), total, args.getPage(), args.getSize());
    }

    /** GET /trade/orders/{id} */
    public Map<String, Object> getOrder(String id) {
        return toOrderView(requireOrder(id));
    }

    /** POST /trade/orders：明细逐项校验商品与数量，金额全部由后端按库内单价重算 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOrder(String customerId, List<OrderItemInput> items,
                                           String payMethod, String remark) {
        if (isBlank(customerId)) {
            throw new BizException(BizException.CODE_PARAM, "缺少客户 customerId");
        }
        Map<String, Object> customer = tradeDao.findCustomerByKey(customerId);
        if (customer == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "客户 " + customerId.trim() + " 不存在");
        }
        if (items == null || items.isEmpty()) {
            throw new BizException(BizException.CODE_PARAM, "订单明细不能为空");
        }

        long customerPk = Rows.getLong(customer, "id");
        List<Map<String, Object>> itemList = new ArrayList<>(items.size());
        long totalAmount = 0L;
        for (OrderItemInput raw : items) {
            String goodsKey = raw == null ? null : firstNonBlank(raw.goodsId(), raw.code());
            Map<String, Object> goods = tradeDao.findGoodsByKey(goodsKey);
            if (goods == null) {
                throw new BizException(BizException.CODE_NOT_FOUND,
                        "商品 " + (goodsKey == null ? "" : goodsKey) + " 不存在");
            }
            long quantity = raw.quantity() == null ? 0L : raw.quantity().longValue();
            String goodsName = Rows.getString(goods, "name");
            if (quantity <= 0) {
                throw new BizException(BizException.CODE_PARAM,
                        "商品 " + goodsName + " 的订购数量必须大于 0");
            }
            Long priceValue = Rows.getLong(goods, "price");
            long unitPrice = priceValue == null ? 0L : priceValue;
            long amount = unitPrice * quantity;
            totalAmount += amount;

            Map<String, Object> item = new LinkedHashMap<>(8);
            item.put("goodsId", Rows.getLong(goods, "id"));
            item.put("goodsName", goodsName);
            item.put("spec", nullToEmpty(Rows.getString(goods, "spec")));
            item.put("unit", nullToEmpty(Rows.getString(goods, "unit")));
            item.put("quantity", quantity);
            item.put("unitPrice", unitPrice);
            item.put("amount", amount);
            itemList.add(item);
        }

        String itemsJson = toJson(itemList);
        String method = isBlank(payMethod) ? "WECHAT" : payMethod.trim();
        String remarkText = remark == null ? "" : remark;

        long newId = tradeDao.insertOrder(customerPk,
                nullToEmpty(Rows.getString(customer, "name")),
                nullToEmpty(Rows.getString(customer, "contact")),
                nullToEmpty(Rows.getString(customer, "phone")),
                nullToEmpty(Rows.getString(customer, "address")),
                itemsJson, totalAmount, method, remarkText, "");

        // 单号依赖主键：SO-yyyyMMdd-<三位补零>
        String orderNo = "SO-" + LocalDate.now().format(COMPACT_DATE) + "-" + padStart(newId, 3);
        tradeDao.updateOrderIdentifiers(newId, String.valueOf(newId), orderNo);
        tradeDao.bumpCustomerAfterOrder(customerPk, totalAmount);

        return toOrderView(tradeDao.findOrderById(newId));
    }

    /** POST /trade/orders/{id}/pay：只允许 PENDING，重复收款按 mock 返回 40901 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> payOrder(String id) {
        Map<String, Object> order = requireOrder(id);
        String status = Rows.getString(order, "status");
        if (!"PENDING".equals(status)) {
            throw new BizException(40901, "当前订单不是待付款状态，不能重复收款");
        }
        long pk = Rows.getLong(order, "id");
        tradeDao.markOrderPaid(pk, Dicts.orderStatusName("PAID"));
        return toOrderView(tradeDao.findOrderById(pk));
    }

    /** POST /trade/orders/{id}/ship：只允许 PAID，运单号缺省按 SF + 主键 10 位补零 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> shipOrder(String id, String logisticsNo) {
        Map<String, Object> order = requireOrder(id);
        String status = Rows.getString(order, "status");
        if (!"PAID".equals(status)) {
            throw new BizException(40901, "当前订单未收款，不能发货");
        }
        long pk = Rows.getLong(order, "id");
        String no = isBlank(logisticsNo) ? "SF" + padStart(pk, 10) : logisticsNo.trim();
        tradeDao.markOrderShipped(pk, Dicts.orderStatusName("SHIPPED"), no);
        return toOrderView(tradeDao.findOrderById(pk));
    }

    // ================================================================ 商品

    public FrontPage<Map<String, Object>> listGoods(String keyword, String category, String status,
                                                    Integer page, Integer size) {
        PageArgs args = PageArgs.of(page, size);
        long total = tradeDao.countGoods(category, status, keyword);
        List<Map<String, Object>> rows = total == 0
                ? new ArrayList<>()
                : tradeDao.listGoods(category, status, keyword, args.getOffset(), args.getSize());
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(toGoodsView(row));
        }
        return FrontPage.of(list, total, args.getPage(), args.getSize());
    }

    /** POST /trade/goods：仅管理员；编码 SP-2026-<三位补零>，默认在售 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createGoods(String name, BigDecimal price, String category,
                                           String categoryName, String spec, String unit,
                                           Integer stock, String status) {
        requireAdmin();
        boolean priceOk = price != null && price.compareTo(BigDecimal.ZERO) > 0;
        if (isBlank(name) || !priceOk) {
            throw new BizException(BizException.CODE_PARAM, "商品名称与销售单价不能为空");
        }
        long priceValue = price.setScale(0, RoundingMode.HALF_UP).longValue();
        String categoryCode = isBlank(category) ? "VEGETABLE" : category.trim();
        String categoryLabel = isBlank(categoryName)
                ? Dicts.goodsCategoryName(categoryCode) : categoryName.trim();
        if (categoryLabel == null || categoryLabel.equals(categoryCode)) {
            categoryLabel = "蔬菜";
        }
        String specText = isBlank(spec) ? "5kg/箱" : spec.trim();
        String unitText = isBlank(unit) ? "箱" : unit.trim();
        String statusCode = isBlank(status) ? "ON_SALE" : status.trim();
        String statusLabel = TradeDicts.goodsStatusName(statusCode);
        long stockValue = stock == null ? 0L : stock.longValue();

        long newId = tradeDao.insertGoods(name.trim(), categoryCode, categoryLabel, specText, unitText,
                priceValue, stockValue, statusCode, statusLabel, "");
        String code = "SP-2026-" + padStart(newId, 3);
        tradeDao.updateGoodsIdentifiers(newId, String.valueOf(newId), code);
        return toGoodsView(tradeDao.findGoodsById(newId));
    }

    // ================================================================ 客户

    public FrontPage<Map<String, Object>> listCustomers(String keyword, String level,
                                                        Integer page, Integer size) {
        PageArgs args = PageArgs.of(page, size);
        long total = tradeDao.countCustomers(level, keyword);
        List<Map<String, Object>> rows = total == 0
                ? new ArrayList<>()
                : tradeDao.listCustomers(level, keyword, args.getOffset(), args.getSize());
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(toCustomerView(row));
        }
        return FrontPage.of(list, total, args.getPage(), args.getSize());
    }

    /** POST /trade/customers：登录即可建档；重名按 mock 返回 40901 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCustomer(String name, String contact, String phone,
                                              String address, String level, String levelName) {
        requireLogin();
        if (isBlank(name) || isBlank(contact) || isBlank(phone)) {
            throw new BizException(BizException.CODE_PARAM, "客户名称、联系人与联系电话不能为空");
        }
        String customerName = name.trim();
        if (tradeDao.findCustomerByName(customerName) != null) {
            throw new BizException(40901, "客户 " + customerName + " 已存在，请勿重复建档");
        }
        String levelCode = isBlank(level) ? "NORMAL" : level.trim();
        String levelLabel = isBlank(levelName) ? Dicts.customerLevelName(levelCode) : levelName.trim();
        if (levelLabel == null || levelLabel.equals(levelCode)) {
            levelLabel = "普通客户";
        }
        long newId = tradeDao.insertCustomer(customerName, contact.trim(), phone.trim(),
                address == null ? "" : address, levelCode, levelLabel, "");
        tradeDao.updateCustomerIdentifiers(newId, String.valueOf(newId), "CUS-2026-" + padStart(newId, 3));
        return toCustomerView(tradeDao.findCustomerByKey(String.valueOf(newId)));
    }

    // ================================================================ 视图转换

    private List<Map<String, Object>> toOrderViews(List<Map<String, Object>> rows) {
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(toOrderView(row));
        }
        return list;
    }

    /** 订单行 → 契约形状（键序与 mock 一致，空时间输出 "" 而非 null） */
    private Map<String, Object> toOrderView(Map<String, Object> row) {
        Map<String, Object> front = Rows.toFront(row);
        Map<String, Object> out = new LinkedHashMap<>(20);
        out.put("id", front.get("id"));
        out.put("orderNo", nullToEmpty(asString(front.get("orderNo"))));
        out.put("customerId", front.get("customerId"));
        out.put("customerName", nullToEmpty(asString(front.get("customerName"))));
        out.put("contact", nullToEmpty(asString(front.get("contact"))));
        out.put("phone", nullToEmpty(asString(front.get("phone"))));
        out.put("address", nullToEmpty(asString(front.get("address"))));
        Object items = front.get("items");
        out.put("items", items instanceof List ? items : new ArrayList<>());
        out.put("totalAmount", front.get("totalAmount"));
        String status = asString(front.get("status"));
        out.put("status", status);
        out.put("statusName", TradeDicts.preferDict(Dicts.orderStatusName(status), status,
                asString(front.get("statusName"))));
        out.put("payMethod", nullToEmpty(asString(front.get("payMethod"))));
        out.put("createdAt", dateTimeText(front.get("createdAt")));
        out.put("paidAt", dateTimeText(front.get("paidAt")));
        out.put("shippedAt", dateTimeText(front.get("shippedAt")));
        out.put("logisticsNo", nullToEmpty(asString(front.get("logisticsNo"))));
        out.put("remark", nullToEmpty(asString(front.get("remark"))));
        return out;
    }

    private Map<String, Object> toGoodsView(Map<String, Object> row) {
        Map<String, Object> front = Rows.toFront(row);
        Map<String, Object> out = new LinkedHashMap<>(16);
        out.put("id", front.get("id"));
        out.put("code", nullToEmpty(asString(front.get("code"))));
        out.put("name", nullToEmpty(asString(front.get("name"))));
        String category = asString(front.get("category"));
        out.put("category", category);
        out.put("categoryName", TradeDicts.preferDict(Dicts.goodsCategoryName(category), category,
                asString(front.get("categoryName"))));
        out.put("spec", nullToEmpty(asString(front.get("spec"))));
        out.put("unit", nullToEmpty(asString(front.get("unit"))));
        out.put("price", front.get("price"));
        out.put("stock", front.get("stock"));
        String status = asString(front.get("status"));
        out.put("status", status);
        out.put("statusName", TradeDicts.preferDict(TradeDicts.goodsStatusName(status), status,
                asString(front.get("statusName"))));
        out.put("salesCount", front.get("salesCount"));
        out.put("createdAt", dateTimeText(front.get("createdAt")));
        return out;
    }

    private Map<String, Object> toCustomerView(Map<String, Object> row) {
        Map<String, Object> front = Rows.toFront(row);
        Map<String, Object> out = new LinkedHashMap<>(16);
        out.put("id", front.get("id"));
        out.put("code", nullToEmpty(asString(front.get("code"))));
        out.put("name", nullToEmpty(asString(front.get("name"))));
        out.put("contact", nullToEmpty(asString(front.get("contact"))));
        out.put("phone", nullToEmpty(asString(front.get("phone"))));
        out.put("address", nullToEmpty(asString(front.get("address"))));
        String level = asString(front.get("level"));
        out.put("level", level);
        out.put("levelName", TradeDicts.preferDict(Dicts.customerLevelName(level), level,
                asString(front.get("levelName"))));
        out.put("orderCount", front.get("orderCount"));
        out.put("totalAmount", normalizeAmount(front.get("totalAmount")));
        out.put("status", nullToEmpty(asString(front.get("status"))));
        out.put("createdAt", dateTimeText(front.get("createdAt")));
        return out;
    }

    // ================================================================ 工具

    private Map<String, Object> requireOrder(String id) {
        Map<String, Object> row = tradeDao.findOrderById(parseId(id, "订单"));
        if (row == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "订单 " + id + " 不存在");
        }
        return row;
    }

    private long parseId(String raw, String what) {
        if (isBlank(raw)) {
            throw new BizException(BizException.CODE_NOT_FOUND, what + " " + raw + " 不存在");
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw new BizException(BizException.CODE_NOT_FOUND, what + " " + raw + " 不存在");
        }
    }

    private void requireLogin() {
        if (UserContext.userId() == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或令牌已过期");
        }
    }

    private void requireAdmin() {
        requireLogin();
        String roleCode = UserContext.roleCode();
        boolean admin = com.cqgc.samp.web.support.FrontPerms.ROLE_ADMIN.equalsIgnoreCase(roleCode)
                || com.cqgc.samp.web.support.FrontPerms.permsOf(roleCode)
                        .contains(com.cqgc.samp.web.support.FrontPerms.WILDCARD);
        if (!admin) {
            throw new BizException(BizException.CODE_FORBIDDEN, "该操作仅限管理员");
        }
    }

    /** BigDecimal(18,6) → 去掉无意义尾零的标量，保证 8600.000000 输出 8600 */
    static Object normalizeAmount(Object value) {
        if (!(value instanceof BigDecimal decimal)) {
            return value;
        }
        BigDecimal stripped = decimal.stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0, RoundingMode.UNNECESSARY);
        }
        return stripped;
    }

    /** 时间列 → "yyyy-MM-dd HH:mm:ss"，null 输出空串（契约要求） */
    static String dateTimeText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATE_TIME);
        }
        if (value instanceof LocalDate date) {
            return date.format(DATE_YMD);
        }
        String text = value.toString();
        return text.indexOf('T') >= 0 ? text.replace('T', ' ') : text;
    }

    private String toJson(Object value) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(value);
        } catch (Exception e) {
            throw new BizException(BizException.CODE_SERVER, "订单明细序列化失败");
        }
    }

    private static String padStart(long value, int width) {
        String text = String.valueOf(value);
        StringBuilder sb = new StringBuilder();
        for (int i = text.length(); i < width; i++) {
            sb.append('0');
        }
        return sb.append(text).toString();
    }

    private static String firstNonBlank(String first, String second) {
        if (!isBlank(first)) {
            return first.trim();
        }
        return isBlank(second) ? null : second.trim();
    }

    private static String asString(Object value) {
        return value == null ? null : value.toString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /** 下单明细入参（goodsId 兼容数字/字符串，code 为备选键） */
    public record OrderItemInput(String goodsId, String code, Integer quantity) {
    }
}
