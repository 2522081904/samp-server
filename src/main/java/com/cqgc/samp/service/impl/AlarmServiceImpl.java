package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.common.PermissionChecker;
import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.dto.AlarmHandleRequest;
import com.cqgc.samp.dto.AlarmQuery;
import com.cqgc.samp.dto.AlarmVO;
import com.cqgc.samp.entity.AlrAlarm;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.IotDevice;
import com.cqgc.samp.entity.SysUser;
import com.cqgc.samp.mapper.AlarmOrderMapper;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.mapper.IotDeviceMapper;
import com.cqgc.samp.mapper.SysUserMapper;
import com.cqgc.samp.service.AlarmService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 告警服务实现：列表带关联对象名称，处置按 OPEN→HANDLED 条件更新保证不重复处置。
 */
@Service
@RequiredArgsConstructor
public class AlarmServiceImpl implements AlarmService {

    private final AlarmOrderMapper alarmOrderMapper;
    private final IotDeviceMapper deviceMapper;
    private final FarmPlotMapper plotMapper;
    private final SysUserMapper userMapper;
    private final PermissionChecker permissionChecker;

    @Override
    public PageResult<AlarmVO> list(AlarmQuery query) {
        List<AlrAlarm> rows = alarmOrderMapper.listAlarmPage(emptyToNull(query.getStatus()),
                emptyToNull(query.getLevel()), emptyToNull(query.getTargetType()),
                query.getOffset(), query.getSizeSafe());
        long total = alarmOrderMapper.countAlarmPage(emptyToNull(query.getStatus()),
                emptyToNull(query.getLevel()), emptyToNull(query.getTargetType()));
        Map<Long, String> deviceNames = new HashMap<>();
        for (IotDevice device : deviceMapper.listPage(null, null, null, null, 0, 500)) {
            deviceNames.put(device.getId(), device.getDeviceName());
        }
        Map<Long, String> plotNames = new HashMap<>();
        for (FarmPlot plot : plotMapper.listAll(null, null)) {
            plotNames.put(plot.getId(), plot.getPlotName());
        }
        Map<Long, String> userNames = userNames();
        List<AlarmVO> records = rows.stream().map(a -> {
            AlarmVO vo = new AlarmVO();
            vo.setAlarmId(a.getId());
            vo.setAlarmNo(a.getAlarmNo());
            vo.setTargetType(a.getTargetType());
            vo.setTargetId(a.getTargetId());
            if ("DEVICE".equalsIgnoreCase(a.getTargetType())) {
                vo.setTargetName(deviceNames.get(a.getTargetId()));
            } else if ("PLOT".equalsIgnoreCase(a.getTargetType())) {
                vo.setTargetName(plotNames.get(a.getTargetId()));
            }
            vo.setAlarmType(a.getAlarmType());
            vo.setLevel(a.getLevel());
            vo.setContent(a.getContent());
            vo.setStatus(a.getStatus());
            vo.setHandleByName(a.getHandleBy() == null ? null : userNames.get(a.getHandleBy()));
            vo.setHandleAt(a.getHandleAt());
            vo.setHandleNote(a.getHandleNote());
            vo.setAlarmTime(a.getAlarmTime());
            return vo;
        }).collect(Collectors.toList());
        return PageResult.of(records, total, query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AlarmHandleResult handle(Long alarmId, AlarmHandleRequest request) {
        AlrAlarm alarm = alarmOrderMapper.findAlarmById(alarmId);
        if (alarm == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "告警不存在：" + alarmId);
        }
        permissionChecker.require("btn:alarm:handle");
        LocalDateTime now = LocalDateTime.now();
        int affected = alarmOrderMapper.handleAlarm(alarmId, UserContext.userId(), now, request.getHandleNote());
        if (affected == 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT, "告警已处置，请勿重复提交");
        }
        return new AlarmHandleResult(alarmId, alarm.getAlarmNo(), "HANDLED", now);
    }

    private Map<Long, String> userNames() {
        Map<Long, String> map = new HashMap<>();
        for (SysUser user : userMapper.listPage(0, 500)) {
            map.put(user.getId(), user.getRealName() == null ? user.getUsername() : user.getRealName());
        }
        return map;
    }

    private String emptyToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
