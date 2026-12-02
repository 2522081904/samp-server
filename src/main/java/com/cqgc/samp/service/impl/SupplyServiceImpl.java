package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.NoUtil;
import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.dto.OutboundRequest;
import com.cqgc.samp.dto.PesticideRecordRequest;
import com.cqgc.samp.dto.SimpleIdVO;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.SupItem;
import com.cqgc.samp.entity.SupPesticide;
import com.cqgc.samp.entity.SupRecord;
import com.cqgc.samp.entity.TrcBatch;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.mapper.SupMapper;
import com.cqgc.samp.mapper.TraceMapper;
import com.cqgc.samp.service.SupplyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 农资与农药服务实现：出库扣减库存（条件更新防超卖），农药登记落库。
 */
@Service
@RequiredArgsConstructor
public class SupplyServiceImpl implements SupplyService {

    private final SupMapper supMapper;
    private final FarmPlotMapper plotMapper;
    private final TraceMapper traceMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SimpleIdVO outbound(OutboundRequest request) {
        SupItem item = supMapper.findItemById(request.getItemId());
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "农资不存在：" + request.getItemId());
        }
        FarmPlot plot = plotMapper.findById(request.getPlotId());
        if (plot == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "地块不存在：" + request.getPlotId());
        }
        int affected = supMapper.decreaseStock(request.getItemId(), request.getQty());
        if (affected == 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID,
                    "参数校验失败：qty: 库存不足，当前库存 " + item.getStockQty() + " " + item.getUnit());
        }
        SupRecord record = new SupRecord();
        record.setRecordNo(NoUtil.next("SB", supMapper::existsRecordNo));
        record.setItemId(request.getItemId());
        record.setBizType("OUT");
        record.setQty(request.getQty());
        record.setPlotId(request.getPlotId());
        record.setOperatorId(UserContext.userId());
        record.setRemark(request.getRemark());
        record.setRecordTime(LocalDateTime.now());
        supMapper.insertRecord(record);
        return new SimpleIdVO(record.getId(), record.getRecordNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SimpleIdVO pesticide(PesticideRecordRequest request) {
        FarmPlot plot = plotMapper.findById(request.getPlotId());
        if (plot == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "地块不存在：" + request.getPlotId());
        }
        if (request.getBatchId() != null) {
            TrcBatch batch = traceMapper.findBatchById(request.getBatchId());
            if (batch == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "批次不存在：" + request.getBatchId());
            }
        }
        SupPesticide record = new SupPesticide();
        record.setRecordNo(NoUtil.next("PST", supMapper::existsPesticideNo));
        record.setPlotId(request.getPlotId());
        record.setBatchId(request.getBatchId());
        record.setItemId(request.getItemId());
        record.setPesticideName(request.getPesticideName());
        record.setDosage(request.getDosage());
        record.setDilution(request.getDilution());
        record.setSafetyDays(request.getSafetyDays());
        record.setSprayDate(request.getSprayDate());
        record.setOperatorId(UserContext.userId());
        supMapper.insertPesticide(record);
        return new SimpleIdVO(record.getId(), record.getRecordNo());
    }
}
