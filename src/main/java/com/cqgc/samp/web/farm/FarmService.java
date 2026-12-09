package com.cqgc.samp.web.farm;

import com.cqgc.samp.common.UserContext;
import com.cqgc.samp.web.common.BizException;
import com.cqgc.samp.web.common.Dicts;
import com.cqgc.samp.web.common.FrontPage;
import com.cqgc.samp.web.common.PageArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 生产农事：计划、派单、工单状态、农事记录。
 *
 * <p>契约与 agri-web/src/mock/handlers/farm.js 对齐，全部数据来自 MySQL。
 * 业务异常一律抛 BizException，由 FrontExceptionAdvice 统一转 HTTP 200 + {code,message}。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FarmService {

    /** 可用工单状态，与 Dicts.taskStatusName 的键一致 */
    private static final Set<String> TASK_STATUSES = Set.of("PENDING", "DOING", "DONE", "CANCELLED", "OVERDUE");
    private static final Set<String> FINAL_TASK_STATUSES = Set.of("DONE", "CANCELLED");

    private final FarmDao farmDao;

    // ---------------------------------------------------------------- A11 计划列表

    public FrontPage<Map<String, Object>> listPlans(String keyword, String status, String plotId,
                                                    String from, String to, Integer page, Integer size) {
        PageArgs paging = PageArgs.of(page, size);
        FrontSql filter = new FrontSql()
                .eqUpper("status", status)
                .eq("plot_id", plotId)
                .range("plan_date", from, to, false)
                .keyword(keyword, "plan_no", "title", "plot_name", "owner", "crop");
        long total = farmDao.countPlans(filter);
        List<Map<String, Object>> list = total == 0
                ? new ArrayList<>()
                : farmDao.listPlans(filter, paging.getLimit(), paging.getOffset());
        return FrontPage.of(list, total, paging.getPage(), paging.getSize());
    }

    // ---------------------------------------------------------------- 新建计划

    @Transactional
    public Map<String, Object> createPlan(Map<String, Object> body) {
        String title = FrontFmt.trimToNull(body.get("title"));
        String plotId = FrontFmt.trimToNull(body.get("plotId"));
        String planDateText = FrontFmt.trimToNull(body.get("planDate"));
        if (title == null || plotId == null || planDateText == null) {
            throw BizException.param("计划标题、地块与计划日期不能为空");
        }
        LocalDate planDate = FrontFmt.toDate(planDateText);
        if (planDate == null) {
            throw BizException.param("计划日期格式不正确，应为 yyyy-MM-dd");
        }
        Map<String, Object> plot = farmDao.findPlot(plotId);
        if (plot == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "地块 " + plotId + " 不存在");
        }
        long id = farmDao.nextId("bff_farm_plan");
        String owner = orDefault(FrontFmt.trimToNull(body.get("owner")), currentUserName());
        List<String> workers = FrontFmt.stringList(body.get("workers"));
        if (workers.isEmpty()) {
            workers = List.of(owner);
        }
        String now = FrontFmt.nowText();
        String planNo = "PL-" + FrontFmt.yyyymm(planDate) + "-" + FrontFmt.pad3(id);

        Map<String, Object> plan = new LinkedHashMap<>();
        plan.put("bizId", String.valueOf(id));
        plan.put("planNo", planNo);
        plan.put("title", title);
        plan.put("plotId", FrontFmt.str(plot.get("code")));
        plan.put("plotName", FrontFmt.str(plot.get("name")));
        plan.put("crop", FrontFmt.str(plot.get("crop")));
        plan.put("planDate", planDate.toString());
        plan.put("startTime", orDefault(FrontFmt.hhmmss(body.get("startTime")), "08:00:00"));
        plan.put("endTime", orDefault(FrontFmt.hhmmss(body.get("endTime")), "11:30:00"));
        plan.put("status", "DRAFT");
        plan.put("statusName", Dicts.planStatusName("DRAFT"));
        plan.put("priority", orDefault(FrontFmt.trimToNull(body.get("priority")), "NORMAL"));
        plan.put("owner", owner);
        plan.put("workers", workers);
        plan.put("workersJson", FrontFmt.json(workers));
        plan.put("remark", orDefault(FrontFmt.trimToNull(body.get("remark")), ""));
        plan.put("createdAt", now);
        plan.put("updatedAt", now);
        farmDao.insertPlan(plan);

        Map<String, Object> created = farmDao.findPlan(String.valueOf(id));
        if (created == null) {
            throw new BizException(BizException.CODE_SERVER, "农事计划保存后回查失败");
        }
        return created;
    }

    // ---------------------------------------------------------------- 派单

    @Transactional
    public Map<String, Object> dispatchPlan(String planId, Map<String, Object> body) {
        Map<String, Object> plan = farmDao.findPlan(planId);
        if (plan == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "农事计划 " + planId + " 不存在");
        }
        if (!"DRAFT".equals(plan.get("status"))) {
            throw new BizException(40901, "当前计划不是草稿状态，不能重复派单");
        }
        List<String> workers = FrontFmt.stringList(body == null ? null : body.get("workers"));
        if (workers.isEmpty()) {
            workers = FrontFmt.stringList(plan.get("workers"));
        }
        if (workers.isEmpty()) {
            throw BizException.param("派单需要至少一名作业人员");
        }

        long baseId = farmDao.nextId("bff_work_order") - 1;
        String now = FrontFmt.nowText();
        String planNo = FrontFmt.str(plan.get("planNo"));
        String planDate = FrontFmt.str(plan.get("planDate"));
        String startTime = FrontFmt.str(plan.get("startTime"));
        String plannedAt = planDate + " " + (startTime.isEmpty() ? "00:00" : startTime) + ":00";
        String remark = FrontFmt.str(plan.get("remark"));
        String content = remark.isEmpty() ? "按作业规程完成" + FrontFmt.str(plan.get("title")) : remark;

        List<Map<String, Object>> tasks = new ArrayList<>();
        for (int i = 0; i < workers.size(); i++) {
            long taskId = baseId + i + 1;
            Map<String, Object> task = new LinkedHashMap<>();
            task.put("bizId", String.valueOf(taskId));
            task.put("taskNo", "WO-" + planNo.substring(3) + "-" + FrontFmt.pad3(taskId));
            task.put("planId", plan.get("id"));
            task.put("planNo", planNo);
            task.put("title", plan.get("title"));
            task.put("plotId", plan.get("plotId"));
            task.put("plotName", plan.get("plotName"));
            task.put("crop", plan.get("crop"));
            task.put("assignee", workers.get(i));
            task.put("assigneePhone", "");
            task.put("status", "PENDING");
            task.put("statusName", Dicts.taskStatusName("PENDING"));
            task.put("plannedAt", plannedAt);
            task.put("checkinAt", null);
            task.put("finishedAt", null);
            task.put("checkinLocation", "");
            task.put("content", content);
            task.put("createdAt", now);
            farmDao.insertTask(task);
            Map<String, Object> saved = farmDao.findTask(String.valueOf(taskId));
            tasks.add(saved == null ? task : saved);
        }
        farmDao.markPlanDispatched(planId, now);

        Map<String, Object> dispatchedPlan = farmDao.findPlan(planId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("plan", dispatchedPlan == null ? plan : dispatchedPlan);
        data.put("tasks", tasks);
        return data;
    }

    public int lastDispatchCount(Map<String, Object> data) {
        Object tasks = data.get("tasks");
        return tasks instanceof List<?> list ? list.size() : 0;
    }

    // ---------------------------------------------------------------- A13 工单列表

    public FrontPage<Map<String, Object>> listTasks(String keyword, String status, String plotId,
                                                    String assignee, String planId, String from, String to,
                                                    Integer page, Integer size) {
        PageArgs paging = PageArgs.of(page, size);
        FrontSql filter = new FrontSql()
                .eqUpper("status", status)
                .eq("plot_id", plotId)
                .eq("assignee", assignee)
                .eqLong("plan_id", FrontFmt.longOf(planId))
                .range("planned_at", from, to, true)
                .keyword(keyword, "task_no", "title", "plot_name", "assignee");
        long total = farmDao.countTasks(filter);
        List<Map<String, Object>> list = total == 0
                ? new ArrayList<>()
                : farmDao.listTasks(filter, paging.getLimit(), paging.getOffset());
        return FrontPage.of(list, total, paging.getPage(), paging.getSize());
    }

    public Map<String, Object> updateTaskStatus(String taskId, Map<String, Object> body) {
        Map<String, Object> task = farmDao.findTask(taskId);
        if (task == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "工单 " + taskId + " 不存在");
        }
        String status = body == null ? "" : FrontFmt.str(body.get("status")).trim().toUpperCase();
        if (!TASK_STATUSES.contains(status)) {
            throw BizException.param("不支持的工单状态：" + status);
        }
        String current = FrontFmt.str(task.get("status"));
        if (FINAL_TASK_STATUSES.contains(current)) {
            throw new BizException(40901, "该工单已结束，不能再变更状态");
        }
        String finishedAt = "DONE".equals(status) ? FrontFmt.nowText() : null;
        farmDao.updateTaskStatus(taskId, status, Dicts.taskStatusName(status), finishedAt);
        Map<String, Object> updated = farmDao.findTask(taskId);
        if (updated == null) {
            throw new BizException(BizException.CODE_SERVER, "工单保存后回查失败");
        }
        return updated;
    }

    // ---------------------------------------------------------------- A12 农事记录

    public FrontPage<Map<String, Object>> listRecords(String keyword, String plotId, String operator,
                                                      String taskId, String from, String to,
                                                      Integer page, Integer size) {
        PageArgs paging = PageArgs.of(page, size);
        FrontSql filter = new FrontSql()
                .eq("plot_id", plotId)
                .eq("operator", operator)
                .eqLong("task_id", FrontFmt.longOf(taskId))
                .range("checked_at", from, to, true)
                .keyword(keyword, "task_no", "plot_name", "content", "operator");
        long total = farmDao.countRecords(filter);
        List<Map<String, Object>> list = total == 0
                ? new ArrayList<>()
                : farmDao.listRecords(filter, paging.getLimit(), paging.getOffset());
        return FrontPage.of(list, total, paging.getPage(), paging.getSize());
    }

    @Transactional
    public Map<String, Object> createRecord(Map<String, Object> body) {
        Long taskId = FrontFmt.longOf(body.get("taskId"));
        String content = FrontFmt.trimToNull(body.get("content"));
        if (taskId == null || taskId <= 0 || content == null) {
            throw BizException.param("taskId 与打卡内容不能为空");
        }
        Map<String, Object> task = farmDao.findTask(String.valueOf(taskId));
        if (task == null) {
            throw new BizException(BizException.CODE_NOT_FOUND, "工单 " + taskId + " 不存在");
        }
        String today = LocalDate.now().toString();
        if (farmDao.existsRecordOnDay(taskId, today)) {
            throw new BizException(40901, "该工单今日已打卡，请勿重复提交");
        }

        long id = farmDao.nextId("bff_farm_record");
        String now = FrontFmt.nowText();
        String location = FrontFmt.str(body.get("location"));
        List<String> photos = FrontFmt.stringList(body.get("photos"));
        String operator = orDefault(FrontFmt.trimToNull(body.get("operator")), currentUserName());

        Map<String, Object> record = new LinkedHashMap<>();
        record.put("bizId", String.valueOf(id));
        record.put("taskId", taskId);
        record.put("taskNo", task.get("taskNo"));
        record.put("planId", task.get("planId"));
        record.put("planNo", task.get("planNo"));
        record.put("plotId", task.get("plotId"));
        record.put("plotName", task.get("plotName"));
        record.put("crop", task.get("crop"));
        record.put("content", content);
        record.put("photosJson", FrontFmt.json(photos));
        record.put("location", location);
        record.put("operator", operator);
        record.put("checkedAt", now);
        record.put("createdAt", now);
        farmDao.insertRecord(record);
        farmDao.updateTaskCheckin(String.valueOf(taskId), Dicts.taskStatusName("DOING"), now, location);

        Map<String, Object> saved = farmDao.findRecord(String.valueOf(id));
        if (saved == null) {
            throw new BizException(BizException.CODE_SERVER, "农事记录保存后回查失败");
        }
        return saved;
    }

    // ---------------------------------------------------------------- 工具

    private static String currentUserName() {
        String name = UserContext.username();
        return (name == null || name.isBlank()) ? "系统管理员" : name;
    }

    private static String orDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }

    static BigDecimal decimalOrZero(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    static String nowText() {
        return LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}
