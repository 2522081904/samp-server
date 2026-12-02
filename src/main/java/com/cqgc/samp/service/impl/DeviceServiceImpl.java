package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.dto.DeviceQuery;
import com.cqgc.samp.dto.DeviceVO;
import com.cqgc.samp.entity.CtlSafetyLock;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.IotDevice;
import com.cqgc.samp.mapper.CtlSafetyLockMapper;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.mapper.IotDeviceMapper;
import com.cqgc.samp.service.DeviceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 设备服务实现：设备台账 + 地块名称 + 安全锁状态。
 */
@Service
@RequiredArgsConstructor
public class DeviceServiceImpl implements DeviceService {

    private final IotDeviceMapper deviceMapper;
    private final FarmPlotMapper plotMapper;
    private final CtlSafetyLockMapper lockMapper;

    @Override
    public PageResult<DeviceVO> list(DeviceQuery query) {
        int offset = query.getOffset();
        int size = query.getSizeSafe();
        List<IotDevice> devices = deviceMapper.listPage(query.getPlotId(), query.getStatus(),
                query.getDeviceType(), query.getKeyword(), offset, size);
        long total = deviceMapper.countPage(query.getPlotId(), query.getStatus(),
                query.getDeviceType(), query.getKeyword());
        Map<Long, String> plotNames = plotNameMap();
        Map<Long, CtlSafetyLock> locks = activeLocks();
        List<DeviceVO> records = devices.stream()
                .map(d -> toVO(d, plotNames.get(d.getPlotId()), locks.get(d.getId())))
                .collect(Collectors.toList());
        return PageResult.of(records, total, query);
    }

    @Override
    public DeviceVO detail(Long deviceId) {
        IotDevice device = deviceMapper.findById(deviceId);
        if (device == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "设备不存在");
        }
        return toVO(device, plotNameMap().get(device.getPlotId()),
                lockMapper.findActiveByDeviceId(deviceId));
    }

    private DeviceVO toVO(IotDevice device, String plotName, CtlSafetyLock lock) {
        DeviceVO vo = new DeviceVO();
        vo.setDeviceId(device.getId());
        vo.setDeviceCode(device.getDeviceCode());
        vo.setDeviceName(device.getDeviceName());
        vo.setDeviceType(device.getDeviceType());
        vo.setPlotId(device.getPlotId());
        vo.setPlotName(plotName);
        vo.setModel(device.getModel());
        vo.setOnline(device.getOnline());
        vo.setStatus(device.getStatus());
        vo.setLastOnlineAt(device.getLastOnlineAt());
        vo.setSafetyLocked(lock == null ? 0 : 1);
        vo.setLockReason(lock == null ? null : lock.getLockReason());
        return vo;
    }

    private Map<Long, String> plotNameMap() {
        Map<Long, String> map = new HashMap<>();
        for (FarmPlot plot : plotMapper.listAll(null, null)) {
            map.put(plot.getId(), plot.getPlotName());
        }
        return map;
    }

    private Map<Long, CtlSafetyLock> activeLocks() {
        Map<Long, CtlSafetyLock> map = new HashMap<>();
        List<CtlSafetyLock> list = lockMapper.listActive();
        if (list != null) {
            for (CtlSafetyLock lock : list) {
                map.putIfAbsent(lock.getDeviceId(), lock);
            }
        }
        return map;
    }

    /** 供其它服务复用：一次查出已锁定设备集合 */
    public Set<Long> lockedDeviceIds() {
        return new HashSet<>(activeLocks().keySet());
    }
}
