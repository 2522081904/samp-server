package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.NoUtil;
import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.dto.CheckinRequest;
import com.cqgc.samp.dto.FarmPlanCreateRequest;
import com.cqgc.samp.dto.SimpleIdVO;
import com.cqgc.samp.entity.FarmOrder;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.FarmPlan;
import com.cqgc.samp.mapper.FarmMapper;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.service.FarmService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 农事服务实现：新增计划时同步生成首张工单；打卡按经纬度落库。
 */
@Service
@RequiredArgsConstructor
public class FarmServiceImpl implements FarmService {

    private final FarmMapper farmMapper;
    private final FarmPlotMapper plotMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SimpleIdVO createPlan(FarmPlanCreateRequest request) {
        FarmPlot plot = plotMapper.findById(request.getPlotId());
        if (plot == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "地块不存在：" + request.getPlotId());
        }
        if (request.getPlanEnd() != null && request.getPlanEnd().isBefore(request.getPlanStart())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "参数校验失败：planEnd: 结束日期不能早于开始日期");
        }
        FarmPlan plan = new FarmPlan();
        plan.setPlanNo(NoUtil.next("PL", farmMapper::existsPlanNo));
        plan.setPlanName(request.getPlanName());
        plan.setPlotId(request.getPlotId());
        plan.setCrop(request.getCrop() == null ? plot.getCrop() : request.getCrop());
        plan.setWorkType(request.getWorkType());
        plan.setPlanStart(request.getPlanStart());
        plan.setPlanEnd(request.getPlanEnd() == null ? request.getPlanStart() : request.getPlanEnd());
        plan.setOwnerId(UserContext.userId());
        plan.setStatus("PENDING");
        plan.setRemark(request.getRemark());
        farmMapper.insertPlan(plan);

        // 计划落库后立即生成一张待办工单，供移动端打卡（API-12）
        FarmOrder order = new FarmOrder();
        order.setOrderNo(NoUtil.next("WO", farmMapper::existsOrderNo));
        order.setPlanId(plan.getId());
        order.setPlotId(plan.getPlotId());
        order.setWorkType(plan.getWorkType());
        order.setWorkerId(UserContext.userId());
        order.setStatus("PENDING");
        farmMapper.insertOrder(order);

        return new SimpleIdVO(plan.getId(), plan.getPlanNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SimpleIdVO checkin(Long orderId, CheckinRequest request) {
        FarmOrder order = farmMapper.findOrderById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "工单不存在：" + orderId);
        }
        if (!"PENDING".equals(order.getStatus()) && !"RUNNING".equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "参数校验失败：orderId: 工单当前状态不允许打卡（"
                    + order.getStatus() + "）");
        }
        farmMapper.checkin(orderId, LocalDateTime.now(), request.getLongitude(), request.getLatitude());
        return new SimpleIdVO(order.getId(), order.getOrderNo());
    }
}
