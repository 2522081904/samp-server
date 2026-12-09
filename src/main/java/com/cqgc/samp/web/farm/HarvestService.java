package com.cqgc.samp.web.farm;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.PageArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 采收批次业务逻辑，契约对齐 agri-web/src/mock/handlers/harvest.js。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HarvestService {

    private final HarvestDao harvestDao;
    private final FarmDao farmDao;

    public FrontPage<Map<String, Object>> listBatches(String keyword, String status, String plotId,
                                                      String from, String to, Integer page, Integer size) {
        PageArgs paging = PageArgs.of(page, size);
        FrontSql filter = new FrontSql()
                .eqUpper("status", status)
                .eq("plot_id", plotId)
                .range("harvest_date", from, to, false)
                .keyword(keyword, "batch_no", "plot_name", "crop", "variety", "operator");
        long total = harvestDao.count(filter);
        List<Map<String, Object>> list = total == 0
                ? new ArrayList<>()
                : harvestDao.list(filter, paging.getLimit(), paging.getOffset());
        return FrontPage.of(list, total, paging.getPage(), paging.getSize());
    }

    @Transactional
    public Map<String, Object> createBatch(Map<String, Object> body) {
        String plotId = FrontFmt.trimToNull(body.get("plotId"));
        String harvestDateText = FrontFmt.trimToNull(body.get("harvestDate"));
        if (plotId == null || harvestDateText == null) {
            throw BizException.param("地块与采收日期不能为空");
        }
        LocalDate harvestDate = FrontFmt.toDate(harvestDateText);
        if (harvestDate == null) {
            throw BizException.param("采收日期格式不正确，应为 yyyy-MM-dd");
        }
        BigDecimal quantityKg = null;
        Object rawQuantity = body.get("quantityKg");
        if (rawQuantity != null && !String.valueOf(rawQuantity).isBlank()) {
            try {
                quantityKg = new BigDecimal(String.valueOf(rawQuantity).trim());
            } catch (NumberFormatException e) {
                throw BizException.param("采收数量必须大于 0");
            }
        }
        if (quantityKg == null || quantityKg.signum() <= 0) {
            throw BizException.param("采收数量必须大于 0");
        }
        Map<String, Object> plot = farmDao.findPlot(plotId);
        if (plot == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "地块 " + plotId + " 不存在");
        }
        String providedNo = FrontFmt.trimToNull(body.get("batchNo"));
        if (providedNo != null && harvestDao.existsBatchNo(providedNo)) {
            throw new BizException(40901, "批次编号 " + providedNo + " 已存在");
        }

        long id = farmDao.nextId("bff_harvest_batch");
        String dateCode = harvestDate.toString().replace("-", "");
        String batchNo = providedNo != null ? providedNo : "HB-" + dateCode + "-" + FrontFmt.pad3(id);
        String operator = FrontFmt.trimToNull(body.get("operator"));
        if (operator == null) {
            String name = UserContext.username();
            operator = (name == null || name.isBlank()) ? "系统管理员" : name;
        }

        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("bizId", String.valueOf(id));
        batch.put("batchNo", batchNo);
        batch.put("plotId", FrontFmt.str(plot.get("code")));
        batch.put("plotName", FrontFmt.str(plot.get("name")));
        batch.put("crop", FrontFmt.str(plot.get("crop")));
        batch.put("variety", FrontFmt.str(plot.get("variety")));
        batch.put("harvestDate", harvestDate.toString());
        batch.put("quantityKg", quantityKg);
        batch.put("grade", defaultValue(body.get("grade"), "一级"));
        batch.put("unitPrice", FrontFmt.num(FarmService.decimalOrZero(body.get("unitPrice"))));
        batch.put("operator", operator);
        batch.put("status", "PENDING");
        batch.put("statusName", Dicts.harvestStatusName("PENDING"));
        batch.put("traceCodeCount", 0L);
        batch.put("remark", defaultValue(body.get("remark"), ""));
        batch.put("createdAt", FrontFmt.nowText());
        harvestDao.insert(batch);

        Map<String, Object> created = harvestDao.findByBizId(String.valueOf(id));
        if (created == null) {
            throw new BizException(BizException.CODE_SERVER, "采收批次保存后回查失败");
        }
        return created;
    }

    private static String defaultValue(Object value, String fallback) {
        String s = FrontFmt.trimToNull(value);
        return s == null ? fallback : s;
    }
}
