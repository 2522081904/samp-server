package com.cqgc.samp.service.impl;

import com.cqgc.samp.dto.PlotVO;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.IotDevice;
import com.cqgc.samp.entity.SysUser;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.mapper.IotDeviceMapper;
import com.cqgc.samp.mapper.SysUserMapper;
import com.cqgc.samp.service.PlotService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 地块服务实现：地块台账 + 负责人姓名 + 设备数量统计。
 */
@Service
@RequiredArgsConstructor
public class PlotServiceImpl implements PlotService {

    private final FarmPlotMapper plotMapper;
    private final IotDeviceMapper deviceMapper;
    private final SysUserMapper userMapper;

    @Override
    public List<PlotVO> list(String crop, String keyword) {
        List<FarmPlot> plots = plotMapper.listAll(emptyToNull(crop), emptyToNull(keyword));
        Map<Long, Integer> deviceCounts = new HashMap<>();
        for (Map<String, Object> row : deviceMapper.countByPlot()) {
            Object plotId = row.get("plotId");
            Object cnt = row.get("cnt");
            if (plotId != null) {
                deviceCounts.put(((Number) plotId).longValue(), ((Number) cnt).intValue());
            }
        }
        Map<Long, String> userNames = new HashMap<>();
        for (SysUser user : userMapper.listPage(0, 500)) {
            userNames.put(user.getId(), user.getRealName() == null ? user.getUsername() : user.getRealName());
        }
        List<PlotVO> list = new ArrayList<>();
        for (FarmPlot plot : plots) {
            PlotVO vo = new PlotVO();
            vo.setPlotId(plot.getId());
            vo.setPlotCode(plot.getPlotCode());
            vo.setPlotName(plot.getPlotName());
            vo.setAreaMu(plot.getAreaMu());
            vo.setCrop(plot.getCrop());
            vo.setSoilType(plot.getSoilType());
            vo.setLongitude(plot.getLongitude());
            vo.setLatitude(plot.getLatitude());
            vo.setBoundary(plot.getBoundary());
            vo.setManagerId(plot.getManagerId());
            vo.setManagerName(userNames.get(plot.getManagerId()));
            vo.setDeviceCount(deviceCounts.getOrDefault(plot.getId(), 0));
            vo.setStatus(plot.getStatus());
            list.add(vo);
        }
        return list;
    }

    private String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
