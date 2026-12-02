package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.dto.TelemetryBatchRequest;
import com.cqgc.samp.dto.TelemetryBatchVO;
import com.cqgc.samp.dto.TelemetryHistoryVO;
import com.cqgc.samp.dto.TelemetryLatestVO;
import com.cqgc.samp.dto.TelemetryQuery;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.IotDevice;
import com.cqgc.samp.entity.IotMetric;
import com.cqgc.samp.entity.IotTelemetry;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.mapper.IotDeviceMapper;
import com.cqgc.samp.mapper.IotMetricMapper;
import com.cqgc.samp.mapper.IotTelemetryMapper;
import com.cqgc.samp.service.TelemetryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 遥测服务实现：批量入库 + 最新值 + 历史分页。
 */
@Service
@RequiredArgsConstructor
public class TelemetryServiceImpl implements TelemetryService {

    private final IotTelemetryMapper telemetryMapper;
    private final IotDeviceMapper deviceMapper;
    private final IotMetricMapper metricMapper;
    private final FarmPlotMapper plotMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TelemetryBatchVO batchReport(TelemetryBatchRequest request, String requestId) {
        IotDevice device = deviceMapper.findById(request.getDeviceId());
        if (device == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "设备不存在：" + request.getDeviceId());
        }
        Map<String, IotMetric> metrics = metricMap();
        List<IotTelemetry> rows = new ArrayList<>();
        for (TelemetryBatchRequest.Item item : request.getItems()) {
            IotMetric metric = metrics.get(item.getMetricCode());
            if (metric == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "未知指标编码：" + item.getMetricCode());
            }
            IotTelemetry row = new IotTelemetry();
            row.setDeviceId(device.getId());
            row.setPlotId(device.getPlotId());
            row.setMetricCode(item.getMetricCode());
            row.setMetricValue(item.getValue());
            row.setUnit(metric.getUnit());
            // CHG-02：按 items[].ts 采集时间入库，缺省取服务器当前时间
            row.setCollectTime(item.getTs() == null ? LocalDateTime.now() : item.getTs());
            rows.add(row);
        }
        telemetryMapper.batchInsert(rows);
        deviceMapper.markOnline(device.getId(), LocalDateTime.now());
        return new TelemetryBatchVO(device.getId(), device.getDeviceCode(), rows.size());
    }

    @Override
    public List<TelemetryLatestVO> latest(Long plotId) {
        Map<Long, IotDevice> devices = deviceMap();
        Map<Long, String> plotNames = plotNameMap();
        List<TelemetryLatestVO> list = new ArrayList<>();
        for (IotTelemetry t : telemetryMapper.listLatest(plotId)) {
            TelemetryLatestVO vo = new TelemetryLatestVO();
            vo.setDeviceId(t.getDeviceId());
            IotDevice device = devices.get(t.getDeviceId());
            if (device != null) {
                vo.setDeviceCode(device.getDeviceCode());
                vo.setDeviceName(device.getDeviceName());
            }
            vo.setPlotId(t.getPlotId());
            vo.setPlotName(plotNames.get(t.getPlotId()));
            vo.setMetricCode(t.getMetricCode());
            vo.setMetricValue(t.getMetricValue());
            vo.setUnit(t.getUnit());
            vo.setCollectTime(t.getCollectTime());
            list.add(vo);
        }
        return list;
    }

    @Override
    public PageResult<TelemetryHistoryVO> history(TelemetryQuery query) {
        int offset = query.getOffset();
        int size = query.getSizeSafe();
        List<IotTelemetry> rows = telemetryMapper.listHistory(query.getDeviceId(), query.getPlotId(),
                query.getMetricCode(), query.getStartTime(), query.getEndTime(), offset, size);
        long total = telemetryMapper.countHistory(query.getDeviceId(), query.getPlotId(),
                query.getMetricCode(), query.getStartTime(), query.getEndTime());
        Map<Long, IotDevice> devices = deviceMap();
        Map<Long, String> plotNames = plotNameMap();
        List<TelemetryHistoryVO> records = rows.stream().map(t -> {
            TelemetryHistoryVO vo = new TelemetryHistoryVO();
            vo.setDeviceId(t.getDeviceId());
            IotDevice device = devices.get(t.getDeviceId());
            if (device != null) {
                vo.setDeviceCode(device.getDeviceCode());
                vo.setDeviceName(device.getDeviceName());
            }
            vo.setPlotId(t.getPlotId());
            vo.setPlotName(plotNames.get(t.getPlotId()));
            vo.setMetricCode(t.getMetricCode());
            vo.setMetricValue(t.getMetricValue());
            vo.setUnit(t.getUnit());
            vo.setCollectTime(t.getCollectTime());
            return vo;
        }).collect(Collectors.toList());
        return PageResult.of(records, total, query);
    }

    private Map<String, IotMetric> metricMap() {
        Map<String, IotMetric> map = new HashMap<>();
        for (IotMetric metric : metricMapper.listAll()) {
            map.put(metric.getMetricCode(), metric);
        }
        return map;
    }

    private Map<Long, IotDevice> deviceMap() {
        Map<Long, IotDevice> map = new HashMap<>();
        for (IotDevice device : deviceMapper.listPage(null, null, null, null, 0, 500)) {
            map.put(device.getId(), device);
        }
        return map;
    }

    private Map<Long, String> plotNameMap() {
        Map<Long, String> map = new HashMap<>();
        for (FarmPlot plot : plotMapper.listAll(null, null)) {
            map.put(plot.getId(), plot.getPlotName());
        }
        return map;
    }
}
