package com.cqgc.samp.web.gis;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.PageArgs;
import com.cqgc.samp.web.common.Rows;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GIS 地理信息模块的业务逻辑：地块列表、边界读写、空间统计。
 *
 * <p>地块编号对外统一用 {@code code}（= {@code PLOT-0N}），与前端 mock 的 {@code plot.id} 一致；
 * 库里的自增主键 {@code id} 不出现在响应里。
 */
@Service
@RequiredArgsConstructor
public class GisService {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final GisDao gisDao;

    /** A10 地块列表（keyword / crop / greenhouse + 分页） */
    public FrontPage<Map<String, Object>> listPlots(String keyword, String crop, String greenhouse,
                                                   Integer pageParam, Integer sizeParam) {
        PageArgs page = PageArgs.of(pageParam, sizeParam);
        List<Map<String, Object>> rows = gisDao.listPlots(
                keyword, crop, greenhouse, page.getOffset(), page.getLimit());
        long total = gisDao.countPlots(keyword, crop, greenhouse);
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            list.add(GisView.plot(row));
        }
        return FrontPage.of(list, total, page.getPage(), page.getSize());
    }

    /** A10b 地块边界读取 */
    public Map<String, Object> boundary(String id) {
        Map<String, Object> row = requirePlot(id);
        return GisView.boundary(row);
    }

    /**
     * A10 地块边界更新：校验 → 重算面积与中心点 → 落库 → 回读返回。
     *
     * <p>回读而不是直接把入参拼成响应，是为了让「写成功了但库没变」这类问题在接口层就暴露：
     * 返回体里的 {@code updatedAt}/{@code updatedBy}/{@code areaMu} 全部来自数据库的当前值。
     */
    public Map<String, Object> updateBoundary(String id, Object boundaryValue) {
        Map<String, Object> row = requirePlot(id);
        String code = Rows.getString(row, "code");

        String invalid = Geo.validateBoundary(boundaryValue);
        if (invalid != null) {
            throw BizException.param(invalid);
        }
        List<List<Double>> boundary = Geo.normalizeBoundary(boundaryValue);
        List<Double> center = Geo.center(boundary);
        double areaMu = Geo.round(Geo.polygonAreaMu(boundary), 2);
        String updateTime = LocalDateTime.now().format(STAMP);
        String updatedBy = resolveOperator();

        int affected = gisDao.updateBoundary(code, Geo.toJson(boundary), Geo.toJson(center),
                areaMu, updateTime, updatedBy);
        if (affected <= 0) {
            throw new BizException(BizException.CODE_NOT_FOUND, "地块 " + id + " 不存在");
        }
        return GisView.boundary(requirePlot(code));
    }

    /** A28 空间统计：地块数、总面积、按作物、按设施/露地 */
    public Map<String, Object> statistics() {
        List<Map<String, Object>> rows = gisDao.listAllForStat();
        int plotCount = rows.size();
        double totalAreaMu = 0;
        Map<String, Map<String, Object>> byCrop = new LinkedHashMap<>();
        int greenhouseCount = 0;
        int openFieldCount = 0;

        for (Map<String, Object> row : rows) {
            String crop = Rows.getString(row, "crop");
            double areaMu = number(Rows.get(row, "area_mu"));
            totalAreaMu += areaMu;

            Map<String, Object> bucket = byCrop.computeIfAbsent(crop, key -> {
                Map<String, Object> created = new LinkedHashMap<>(8);
                created.put("name", key);
                created.put("areaMu", 0.0);
                created.put("plotCount", 0);
                return created;
            });
            bucket.put("areaMu", Geo.round(number(bucket.get("areaMu")) + areaMu, 2));
            bucket.put("plotCount", ((Integer) bucket.get("plotCount")) + 1);

            if (com.cqgc.samp.web.iot.Fields.bool(Rows.get(row, "greenhouse"))) {
                greenhouseCount++;
            } else {
                openFieldCount++;
            }
        }

        List<Map<String, Object>> cropList = new ArrayList<>(byCrop.values());
        cropList.sort((left, right) -> Double.compare(
                number(right.get("areaMu")), number(left.get("areaMu"))));

        List<Map<String, Object>> byGreenhouse = new ArrayList<>(2);
        byGreenhouse.add(namedCount("设施温室", greenhouseCount));
        byGreenhouse.add(namedCount("露地种植", openFieldCount));

        Map<String, Object> data = new LinkedHashMap<>(8);
        data.put("plotCount", plotCount);
        data.put("totalAreaMu", Geo.round(totalAreaMu, 2));
        data.put("byCrop", cropList);
        data.put("byGreenhouse", byGreenhouse);
        return data;
    }

    // ---------------------------------------------------------------- 内部

    /** 地块不存在统一 40401（文案形如「地块 PLOT-99 不存在」） */
    private Map<String, Object> requirePlot(String id) {
        String key = id == null ? "" : id.trim();
        Map<String, Object> row = gisDao.findPlot(key);
        if (row == null) {
            // 与 mock 的文案一致（「地块 X 不存在」），不用 notFound() 的默认拼接
            throw new BizException(BizException.CODE_NOT_FOUND, "地块 " + key + " 不存在");
        }
        return row;
    }

    /** 更新人写真实姓名；账号在库里查不到时退回登录名，不抛错 */
    private String resolveOperator() {
        String username = UserContext.username();
        String realName = gisDao.findRealName(username);
        return realName == null || realName.isBlank() ? username : realName;
    }

    private static Map<String, Object> namedCount(String name, int value) {
        Map<String, Object> item = new LinkedHashMap<>(4);
        item.put("name", name);
        item.put("value", value);
        return item;
    }

    private static double number(Object value) {
        if (value instanceof Number num) {
            return num.doubleValue();
        }
        if (value == null) {
            return 0.0;
        }
        try {
            return Double.parseDouble(value.toString().trim());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
}
