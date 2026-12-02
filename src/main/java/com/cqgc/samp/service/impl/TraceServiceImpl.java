package com.cqgc.samp.service.impl;

import com.cqgc.samp.common.BusinessException;
import com.cqgc.samp.common.ErrorCode;
import com.cqgc.samp.common.NoUtil;
import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.dto.HarvestBatchRequest;
import com.cqgc.samp.dto.InspectReportRequest;
import com.cqgc.samp.dto.SimpleIdVO;
import com.cqgc.samp.dto.TraceCodeCreateRequest;
import com.cqgc.samp.dto.TraceQueryVO;
import com.cqgc.samp.entity.FarmOrder;
import com.cqgc.samp.entity.FarmPlan;
import com.cqgc.samp.entity.FarmPlot;
import com.cqgc.samp.entity.SupPesticide;
import com.cqgc.samp.entity.TrcBatch;
import com.cqgc.samp.entity.TrcCode;
import com.cqgc.samp.entity.TrcInspect;
import com.cqgc.samp.mapper.FarmMapper;
import com.cqgc.samp.mapper.FarmPlotMapper;
import com.cqgc.samp.mapper.SupMapper;
import com.cqgc.samp.mapper.TraceMapper;
import com.cqgc.samp.service.TraceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 采收与溯源服务实现。
 * 公开查询按 CHG-03 脱敏：只返回产地、农事事件与检测结论，不含生产者姓名与联系方式。
 */
@Service
@RequiredArgsConstructor
public class TraceServiceImpl implements TraceService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DAY_CODE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private static final Map<String, String> WORK_ACTIONS = new HashMap<>();

    static {
        WORK_ACTIONS.put("PRUNE", "修剪");
        WORK_ACTIONS.put("FERTILIZE", "施肥");
        WORK_ACTIONS.put("HARVEST", "采收");
        WORK_ACTIONS.put("IRRIGATE", "灌溉");
        WORK_ACTIONS.put("SPRAY", "喷药");
        WORK_ACTIONS.put("PLANT", "播种");
        WORK_ACTIONS.put("WEED", "除草");
    }

    private final TraceMapper traceMapper;
    private final FarmPlotMapper plotMapper;
    private final FarmMapper farmMapper;
    private final SupMapper supMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SimpleIdVO createBatch(HarvestBatchRequest request) {
        FarmPlot plot = plotMapper.findById(request.getPlotId());
        if (plot == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "地块不存在：" + request.getPlotId());
        }
        String dayPart = request.getHarvestDate().format(DAY_CODE);
        String batchNo = NoUtil.nextWithDay("HC" + dayPart, "-", traceMapper::existsBatchNo);
        TrcBatch batch = new TrcBatch();
        batch.setBatchNo(batchNo);
        batch.setPlotId(request.getPlotId());
        batch.setCrop(request.getCrop());
        batch.setHarvestDate(request.getHarvestDate());
        batch.setQtyKg(request.getQtyKg());
        batch.setQualityGrade(request.getQualityGrade());
        batch.setStatus("NORMAL");
        batch.setOperatorId(UserContext.userId());
        traceMapper.insertBatch(batch);
        return new SimpleIdVO(batch.getId(), batch.getBatchNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<String> createCodes(TraceCodeCreateRequest request, String requestId) {
        TrcBatch batch = traceMapper.findBatchById(request.getBatchId());
        if (batch == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "批次不存在：" + request.getBatchId());
        }
        int days = request.getExpireDays() == null ? 365 : request.getExpireDays();
        LocalDate expireDate = batch.getHarvestDate().plusDays(days);
        String dayPart = LocalDate.now().format(DAY_CODE);
        List<String> codes = new ArrayList<>();
        for (int i = 1; i <= request.getCount(); i++) {
            String code = nextTraceCode(dayPart);
            TrcCode entity = new TrcCode();
            entity.setTraceCode(code);
            entity.setBatchId(batch.getId());
            entity.setQrUrl("https://trace.samp.local/q/" + code);
            entity.setStatus("ACTIVE");
            entity.setScanCount(0);
            entity.setExpireDate(expireDate);
            entity.setRequestId(requestId);
            traceMapper.insertCode(entity);
            codes.add(code);
        }
        return codes;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TraceQueryVO query(String code) {
        TrcCode traceCode = traceMapper.findCode(code);
        if (traceCode == null || !"ACTIVE".equalsIgnoreCase(traceCode.getStatus())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "溯源码不存在或已作废");
        }
        if (traceCode.getExpireDate() != null && traceCode.getExpireDate().isBefore(LocalDate.now())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "溯源码不存在或已作废");
        }
        TrcBatch batch = traceMapper.findBatchById(traceCode.getBatchId());
        if (batch == null || "RECALLED".equalsIgnoreCase(batch.getStatus())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "溯源码不存在或已作废");
        }
        FarmPlot plot = plotMapper.findById(batch.getPlotId());
        traceMapper.increaseScan(traceCode.getId());

        TraceQueryVO vo = new TraceQueryVO();
        vo.setBatchNo(batch.getBatchNo());
        vo.setPlotName(plot == null ? null : plot.getPlotName());
        vo.setCrop(batch.getCrop());

        List<TraceQueryVO.Inspection> inspections = new ArrayList<>();
        for (TrcInspect inspect : traceMapper.listInspectByBatch(batch.getId())) {
            inspections.add(new TraceQueryVO.Inspection(inspect.getItem(), inspect.getResult()));
        }
        vo.setInspections(inspections);

        // 农事事件：地块农事计划 + 农药使用记录，按日期升序，仅保留采收日之前（含当日）
        Map<String, String> events = new HashMap<>();
        for (FarmPlan plan : farmMapper.listPlanByPlot(batch.getPlotId())) {
            LocalDate day = plan.getPlanStart();
            if (day == null || day.isAfter(batch.getHarvestDate())) {
                continue;
            }
            String action = WORK_ACTIONS.getOrDefault(plan.getWorkType(), plan.getWorkType());
            events.put(day.format(DAY) + "|" + action, action);
        }
        for (SupPesticide record : supMapper.listPesticideByPlot(batch.getPlotId())) {
            LocalDate day = record.getSprayDate();
            if (day == null || day.isAfter(batch.getHarvestDate())) {
                continue;
            }
            String action = "施用" + record.getPesticideName();
            events.put(day.format(DAY) + "|" + action, action);
        }
        List<TraceQueryVO.TraceEvent> traceEvents = new ArrayList<>();
        for (Map.Entry<String, String> entry : events.entrySet()) {
            String[] parts = entry.getKey().split("\\|");
            traceEvents.add(new TraceQueryVO.TraceEvent(parts[0], parts[1]));
        }
        traceEvents.sort(Comparator.comparing(TraceQueryVO.TraceEvent::getDate));
        vo.setTraceEvents(traceEvents);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SimpleIdVO createInspect(InspectReportRequest request) {
        TrcBatch batch = traceMapper.findBatchById(request.getBatchId());
        if (batch == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "批次不存在：" + request.getBatchId());
        }
        TrcInspect inspect = new TrcInspect();
        inspect.setReportNo(NoUtil.next("IR", traceMapper::existsInspectNo));
        inspect.setBatchId(request.getBatchId());
        inspect.setItem(request.getItem());
        inspect.setResult(request.getResult());
        inspect.setValueText(request.getValueText());
        inspect.setStandard(request.getStandard());
        inspect.setAgency(request.getAgency());
        inspect.setInspectDate(request.getInspectDate());
        traceMapper.insertInspect(inspect);
        return new SimpleIdVO(inspect.getId(), inspect.getReportNo());
    }

    /** 溯源码规则：AG + yyyyMMdd + 7 位流水，与初始化数据同为 17 位。 */
    private String nextTraceCode(String dayPart) {
        for (int i = 1; i <= 9999999; i++) {
            String code = "AG" + dayPart + String.format("%07d", i);
            if (traceMapper.existsCode(code) == 0) {
                return code;
            }
        }
        throw new BusinessException(ErrorCode.SERVER_ERROR, "溯源码生成失败，当日序号已用尽");
    }
}
