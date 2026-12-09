package com.cqgc.samp.web.iot;

import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.FrontResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 物联网感知模块的 BFF 端点（前缀 {@code /api/bff/v1/iot}）。
 *
 * <p>所有查询参数都是可选的并且按「空串视为未传」处理（与前端 {@code queryValue()} 一致），
 * 所以用 {@code required = false} + 服务层判空，避免 {@code ?type=} 之类请求直接 400。
 * 参数缺失/取值非法由 {@code FrontExceptionAdvice} 转成 HTTP 200 + {@code {code,message}}，
 * 这里不写 try-catch。
 */
@RestController("bffIotController")
@RequestMapping("/api/bff/v1/iot")
@RequiredArgsConstructor
public class IotController {

    private final IotService iotService;

    /** A03 设备台账：keyword/type/status/plotId/category + page/size */
    @GetMapping("/devices")
    public FrontResult<FrontPage<Map<String, Object>>> devices(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "plotId", required = false) String plotId,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        return FrontResult.ok(iotService.listDevices(keyword, type, status, plotId, category, page, size));
    }

    /** A03b 设备详情：台账字段 + metrics + recentAlarms + recentCommands */
    @GetMapping("/devices/{code}")
    public FrontResult<Map<String, Object>> deviceDetail(@PathVariable("code") String code) {
        return FrontResult.ok(iotService.deviceDetail(code));
    }

    /** A06 地块实时环境：{plotId,plotName,crop,areaMu,updatedAt,metrics,devices} */
    @GetMapping("/realtime")
    public FrontResult<Map<String, Object>> realtime(
            @RequestParam(value = "plotId", required = false) String plotId) {
        return FrontResult.ok(iotService.realtime(plotId));
    }

    /** A07 设备历史时序：deviceCode 必填，interval 仅 30/60/120/240 */
    @GetMapping("/history")
    public FrontResult<Map<String, Object>> history(
            @RequestParam(value = "deviceCode", required = false) String deviceCode,
            @RequestParam(value = "interval", required = false) String interval,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to) {
        return FrontResult.ok(iotService.history(deviceCode, interval, from, to));
    }
}
