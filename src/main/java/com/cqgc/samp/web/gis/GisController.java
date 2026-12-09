package com.cqgc.samp.web.gis;

import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * GIS 地理信息模块的 BFF 端点（前缀 {@code /api/bff/v1/gis}）。
 *
 * <p>{@code POST /plots/{id}/boundary} 的请求体只读取 {@code boundary} 字段，
 * 多余字段忽略（前端可能带上 center/areaMu 之类的回显数据）。
 */
@RestController("bffGisController")
@RequestMapping("/api/bff/v1/gis")
@RequiredArgsConstructor
public class GisController {

    private final GisService gisService;

    /** A10 地块列表：keyword/crop/greenhouse + page/size */
    @GetMapping("/plots")
    public FrontResult<FrontPage<Map<String, Object>>> plots(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "crop", required = false) String crop,
            @RequestParam(value = "greenhouse", required = false) String greenhouse,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        return FrontResult.ok(gisService.listPlots(keyword, crop, greenhouse, page, size));
    }

    /** A10b 地块边界读取 */
    @GetMapping("/plots/{id}/boundary")
    public FrontResult<Map<String, Object>> boundary(@PathVariable("id") String id) {
        return FrontResult.ok(gisService.boundary(id));
    }

    /** A10 地块边界更新：写库后回读返回，message 固定「地块边界已更新」 */
    @PostMapping("/plots/{id}/boundary")
    public FrontResult<Map<String, Object>> updateBoundary(
            @PathVariable("id") String id,
            @RequestBody(required = false) Map<String, Object> body) {
        Object boundary = body == null ? null : body.get("boundary");
        return FrontResult.ok("地块边界已更新", gisService.updateBoundary(id, boundary));
    }

    /** A28 空间统计 */
    @GetMapping("/statistics")
    public FrontResult<Map<String, Object>> statistics() {
        return FrontResult.ok(gisService.statistics());
    }
}
