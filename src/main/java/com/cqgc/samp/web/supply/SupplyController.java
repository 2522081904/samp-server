package com.cqgc.samp.web.supply;

import com.cqgc.samp.web.common.FrontResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 投入品与库存 BFF 端点（5 条）。
 *
 * <p>路径与 agri-web/src/api/modules/supply.js 逐字对齐：/api/bff/v1/supply/**。
 * 统一信封 FrontResult.ok(data)，失败抛 BizException 由 FrontExceptionAdvice 转 200 + code。
 */
@Slf4j
@RestController("bffSupplyController")
@RequestMapping("/api/bff/v1/supply")
@RequiredArgsConstructor
public class SupplyController {

    private final SupplyService supplyService;

    /** 库存列表：keyword/category/status/warehouse/lowStock + 分页。 */
    @GetMapping("/stock")
    public FrontResult<Map<String, Object>> stock(@RequestParam(required = false) Integer page,
                                                  @RequestParam(required = false) Integer size,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String category,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String warehouse,
                                                  @RequestParam(required = false) String lowStock) {
        return FrontResult.ok(supplyService.stockPage(page, size, keyword, category, status, warehouse, lowStock));
    }

    /** 出入库：改 bff_supply_item 的数量，返回 {item, log}。 */
    @PostMapping("/stock")
    public FrontResult<Map<String, Object>> changeStock(@RequestBody Map<String, Object> body) {
        Map<String, Object> data = supplyService.changeStock(body);
        Object type = data.get("log") == null ? null : ((Map<?, ?>) data.get("log")).get("type");
        String message = "IN".equals(type) ? "入库成功" : "出库成功";
        return FrontResult.ok(message, data);
    }

    /** 库存统计：{itemCount,totalValue,lowStockCount,byCategory}。 */
    @GetMapping("/statistics")
    public FrontResult<Map<String, Object>> statistics() {
        return FrontResult.ok(supplyService.statistics());
    }

    /** 用药台账列表。 */
    @GetMapping("/pesticide-logs")
    public FrontResult<Map<String, Object>> pesticideLogs(@RequestParam(required = false) Integer page,
                                                          @RequestParam(required = false) Integer size,
                                                          @RequestParam(required = false) String keyword,
                                                          @RequestParam(required = false) String plotId,
                                                          @RequestParam(required = false) String pesticideName,
                                                          @RequestParam(required = false) String from,
                                                          @RequestParam(required = false) String to) {
        return FrontResult.ok(supplyService.pesticideLogs(page, size, keyword, plotId, pesticideName, from, to));
    }

    /** 新建用药记录。 */
    @PostMapping("/pesticide-logs")
    public FrontResult<Map<String, Object>> createPesticideLog(@RequestBody Map<String, Object> body) {
        return FrontResult.ok("农药使用台账已登记", supplyService.createPesticideLog(body));
    }
}
