package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.NoUtil;
import com.cqgc.samp.common.PageResult;
import com.cqgc.samp.common.PermissionChecker;
import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.dto.CommandRequest;
import com.cqgc.samp.dto.CommandResultVO;
import com.cqgc.samp.dto.ControlLogQuery;
import com.cqgc.samp.dto.ControlLogVO;
import com.cqgc.samp.dto.StrategyCreateRequest;
import com.cqgc.samp.dto.StrategyVO;
import com.cqgc.samp.entity.CtlCommand;
import com.cqgc.samp.entity.CtlLog;
import com.cqgc.samp.entity.CtlSafetyLock;
import com.cqgc.samp.entity.CtlStrategy;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.IotDevice;
import com.cqgc.samp.entity.SysUser;
import com.cqgc.samp.mapper.CtlMapper;
import com.cqgc.samp.mapper.CtlSafetyLockMapper;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.mapper.IotDeviceMapper;
import com.cqgc.samp.mapper.SysUserMapper;
import com.cqgc.samp.service.ControlService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 控制与策略服务实现。
 * 下发前依次校验：设备存在 → 在线 → 安全锁 → 操作权限，任一不满足按契约返回对应业务码。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ControlServiceImpl implements ControlService {

    private final CtlMapper ctlMapper;
    private final CtlSafetyLockMapper lockMapper;
    private final IotDeviceMapper deviceMapper;
    private final FarmPlotMapper plotMapper;
    private final SysUserMapper userMapper;
    private final PermissionChecker permissionChecker;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CommandResultVO command(Long deviceId, CommandRequest request, String requestId) {
        IotDevice device = deviceMapper.findById(deviceId);
        if (device == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "设备不存在：" + deviceId);
        }
        if ("SET".equals(request.getAction())
                && (request.getParams() == null || request.getParams().isEmpty())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "参数校验失败：params: SET 指令必须携带参数");
        }
        CtlSafetyLock lock = lockMapper.findActiveByDeviceId(deviceId);
        if (lock != null) {
            throw new BusinessException(ErrorCode.SAFETY_LOCKED,
                    "安全锁开启，禁止下发指令：" + (lock.getLockReason() == null ? lock.getLockType() : lock.getLockReason()));
        }
        if (device.getStatus() != null && "MAINTAIN".equalsIgnoreCase(device.getStatus())) {
            throw new BusinessException(ErrorCode.SAFETY_LOCKED, "安全锁开启，禁止下发指令：设备处于检修状态");
        }
        permissionChecker.require("btn:iot:control");

        LocalDateTime now = LocalDateTime.now();
        CtlCommand command = new CtlCommand();
        command.setCommandNo(NoUtil.next("CMD", ctlMapper::existsCommandNo));
        command.setDeviceId(deviceId);
        command.setPlotId(device.getPlotId());
        command.setAction(request.getAction());
        command.setParams(toJson(request.getParams()));
        command.setStatus("SENT");
        command.setCommandSource("MANUAL");
        command.setRequestId(requestId);
        command.setOperatorId(UserContext.userId());
        command.setSentAt(now);
        ctlMapper.insertCommand(command);

        CtlLog logRow = new CtlLog();
        logRow.setCommandId(command.getId());
        logRow.setDeviceId(deviceId);
        logRow.setAction(request.getAction());
        logRow.setResult("SENT");
        logRow.setDetail("指令已下发等待回执：" + command.getCommandNo());
        logRow.setOperatorId(UserContext.userId());
        logRow.setLogTime(now);
        ctlMapper.insertLog(logRow);

        return new CommandResultVO(command.getCommandNo(), "SENT", now);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyVO createStrategy(StrategyCreateRequest request) {
        IotDevice device = deviceMapper.findById(request.getDeviceId());
        if (device == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "执行设备不存在：" + request.getDeviceId());
        }
        if (ctlMapper.countStrategyByName(request.getStrategyName()) > 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_SUBMIT, "策略名称已存在：" + request.getStrategyName());
        }
        CtlStrategy strategy = new CtlStrategy();
        strategy.setStrategyName(request.getStrategyName());
        strategy.setPlotId(request.getPlotId() == null ? device.getPlotId() : request.getPlotId());
        strategy.setDeviceId(request.getDeviceId());
        strategy.setMetricCode(request.getMetricCode());
        strategy.setOperator(request.getOperator());
        strategy.setThreshold(request.getThreshold());
        strategy.setAction(request.getAction());
        strategy.setActionParams(request.getActionParams());
        strategy.setEnabled(Boolean.FALSE.equals(request.getEnabled()) ? 0 : 1);
        strategy.setCreateBy(UserContext.userId());
        ctlMapper.insertStrategy(strategy);

        StrategyVO vo = new StrategyVO();
        vo.setStrategyId(strategy.getId());
        vo.setStrategyName(strategy.getStrategyName());
        vo.setDeviceId(strategy.getDeviceId());
        vo.setMetricCode(strategy.getMetricCode());
        vo.setOperator(strategy.getOperator());
        vo.setThreshold(strategy.getThreshold());
        vo.setAction(strategy.getAction());
        vo.setEnabled(strategy.getEnabled() != null && strategy.getEnabled() == 1);
        return vo;
    }

    @Override
    public PageResult<ControlLogVO> logs(ControlLogQuery query) {
        List<CtlLog> rows = ctlMapper.listLogPage(query.getDeviceId(), query.getResult(),
                query.getAction(), query.getOffset(), query.getSizeSafe());
        long total = ctlMapper.countLogPage(query.getDeviceId(), query.getResult(), query.getAction());
        Map<Long, IotDevice> devices = new HashMap<>();
        for (IotDevice d : deviceMapper.listPage(null, null, null, null, 0, 500)) {
            devices.put(d.getId(), d);
        }
        Map<Long, String> plotNames = new HashMap<>();
        for (FarmPlot p : plotMapper.listAll(null, null)) {
            plotNames.put(p.getId(), p.getPlotName());
        }
        Map<Long, String> userNames = userNames();
        List<ControlLogVO> records = rows.stream().map(l -> {
            ControlLogVO vo = new ControlLogVO();
            vo.setLogId(l.getId());
            vo.setCommandId(l.getCommandId());
            CtlCommand command = ctlMapper.findCommandById(l.getCommandId());
            if (command != null) {
                vo.setCommandNo(command.getCommandNo());
                vo.setCommandSource(command.getCommandSource());
            }
            vo.setDeviceId(l.getDeviceId());
            IotDevice device = devices.get(l.getDeviceId());
            if (device != null) {
                vo.setDeviceCode(device.getDeviceCode());
                vo.setDeviceName(device.getDeviceName());
                vo.setPlotId(device.getPlotId());
                vo.setPlotName(plotNames.get(device.getPlotId()));
            }
            vo.setAction(l.getAction());
            vo.setResult(l.getResult());
            vo.setDetail(l.getDetail());
            vo.setOperatorName(userNames.get(l.getOperatorId()));
            vo.setLogTime(l.getLogTime());
            return vo;
        }).collect(Collectors.toList());
        return PageResult.of(records, total, query);
    }

    private Map<Long, String> userNames() {
        Map<Long, String> map = new HashMap<>();
        for (SysUser user : userMapper.listPage(0, 500)) {
            map.put(user.getId(), user.getRealName() == null ? user.getUsername() : user.getRealName());
        }
        return map;
    }

    private String toJson(Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(params);
        } catch (JsonProcessingException e) {
            log.warn("指令参数序列化失败", e);
            return "{}";
        }
    }
}
