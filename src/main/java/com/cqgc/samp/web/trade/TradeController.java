package com.cqgc.samp.web.trade;

import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import com.cqgc.samp.common.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 产销对接 BFF 端点（9 条）。
 *
 * <p>bean 名显式指定为 {@code bffTradeController}，避免与 legacy 的同名 Controller
 * （{@code com.cqgc.samp.controller.OrderController} 等）冲突。
 * 所有路径统一挂在 {@code /api/bff/v1/trade} 下，前端 {@code src/api/trade.js} 直接可用。
 */
@Slf4j
@RestController("bffTradeController")
@RequestMapping("/api/bff/v1/trade")
@RequiredArgsConstructor
public class TradeController {

    private final TradeService tradeService;

    // ---------------------------------------------------------------- 订单

    /** GET /trade/orders?keyword=&status=&customerId=&from=&to=&page=&size= */
    @GetMapping("/orders")
    public FrontResult<FrontPage<Map<String, Object>>> listOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        requireLogin();
        return FrontResult.ok(tradeService.listOrders(keyword, status, customerId, from, to, page, size));
    }

    /** POST /trade/orders：items 为数组，落 bff_order.items_json */
    @PostMapping("/orders")
    public FrontResult<Map<String, Object>> createOrder(@RequestBody(required = false) OrderBody body) {
        requireLogin();
        OrderBody safe = body == null ? new OrderBody(null, null, null, null) : body;
        Map<String, Object> order = tradeService.createOrder(safe.customerId(), safe.items(),
                safe.payMethod(), safe.remark());
        return FrontResult.ok("订单已创建", order);
    }

    /** GET /trade/orders/{id}：items 由 items_json 还原为数组 */
    @GetMapping("/orders/{id}")
    public FrontResult<Map<String, Object>> getOrder(@PathVariable String id) {
        requireLogin();
        return FrontResult.ok(tradeService.getOrder(id));
    }

    /** POST /trade/orders/{id}/pay：仅 PENDING 可收款，重复调用返回 40901 */
    @PostMapping("/orders/{id}/pay")
    public FrontResult<Map<String, Object>> payOrder(@PathVariable String id) {
        requireLogin();
        return FrontResult.ok("收款已确认", tradeService.payOrder(id));
    }

    /** POST /trade/orders/{id}/ship：仅 PAID 可发货，运单号缺省 SF+主键10位 */
    @PostMapping("/orders/{id}/ship")
    public FrontResult<Map<String, Object>> shipOrder(@PathVariable String id,
                                                      @RequestBody(required = false) ShipBody body) {
        requireLogin();
        String logisticsNo = body == null ? null : body.logisticsNo();
        return FrontResult.ok("发货成功", tradeService.shipOrder(id, logisticsNo));
    }

    // ---------------------------------------------------------------- 商品

    /** GET /trade/goods?keyword=&category=&status=&page=&size= */
    @GetMapping("/goods")
    public FrontResult<FrontPage<Map<String, Object>>> listGoods(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        requireLogin();
        return FrontResult.ok(tradeService.listGoods(keyword, category, status, page, size));
    }

    /** POST /trade/goods：仅管理员 */
    @PostMapping("/goods")
    public FrontResult<Map<String, Object>> createGoods(@RequestBody(required = false) GoodsBody body) {
        requireLogin();
        GoodsBody safe = body == null ? new GoodsBody(null, null, null, null, null, null, null, null) : body;
        Map<String, Object> goods = tradeService.createGoods(safe.name(), safe.price(), safe.category(),
                safe.categoryName(), safe.spec(), safe.unit(), safe.stock(), safe.status());
        return FrontResult.ok("商品已创建", goods);
    }

    // ---------------------------------------------------------------- 客户

    /** GET /trade/customers?keyword=&level=&page=&size= */
    @GetMapping("/customers")
    public FrontResult<FrontPage<Map<String, Object>>> listCustomers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        requireLogin();
        return FrontResult.ok(tradeService.listCustomers(keyword, level, page, size));
    }

    /** POST /trade/customers：登录即可建档 */
    @PostMapping("/customers")
    public FrontResult<Map<String, Object>> createCustomer(
            @RequestBody(required = false) CustomerBody body) {
        requireLogin();
        CustomerBody safe = body == null
                ? new CustomerBody(null, null, null, null, null, null) : body;
        Map<String, Object> customer = tradeService.createCustomer(safe.name(), safe.contact(),
                safe.phone(), safe.address(), safe.level(), safe.levelName());
        return FrontResult.ok("客户已建档", customer);
    }

    // ---------------------------------------------------------------- 工具

    private void requireLogin() {
        if (UserContext.userId() == null) {
            throw new BizException(BizException.CODE_UNAUTHORIZED, "未登录或令牌已过期");
        }
    }

    /** POST /trade/orders 请求体 */
    public record OrderBody(String customerId, List<TradeService.OrderItemInput> items,
                            String payMethod, String remark) {
    }

    /** POST /trade/orders/{id}/ship 请求体 */
    public record ShipBody(String logisticsNo) {
    }

    /** POST /trade/goods 请求体 */
    public record GoodsBody(String name, BigDecimal price, String category, String categoryName,
                            String spec, String unit, Integer stock, String status) {
    }

    /** POST /trade/customers 请求体 */
    public record CustomerBody(String name, String contact, String phone, String address,
                               String level, String levelName) {
    }
}
