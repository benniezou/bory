package com.bory.mes.production.service.impl;

import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.mes.production.domain.ProdInspPlan;
import com.bory.mes.production.domain.ProdInspTask;
import com.bory.mes.production.domain.ProdInspTaskItem;
import com.bory.mes.production.mapper.ProdInspPlanMapper;
import com.bory.mes.production.mapper.ProdInspTaskItemMapper;
import com.bory.mes.production.mapper.ProdInspTaskMapper;
import com.bory.mes.production.service.insp.ProdInspScheduleRules;
import com.bory.mes.production.service.IProdInspScheduleService;
import com.bory.qms.inspection.domain.InspectionPlan;
import com.bory.qms.inspection.domain.InspectionPlanItem;
import com.bory.qms.inspection.mapper.InspectionPlanItemMapper;
import com.bory.qms.inspection.mapper.InspectionPlanMapper;
import com.bory.system.service.IBusinessCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

/**
 * 巡检排程引擎实现
 * <p>
 * 任务生成幂等：先按 schedule_unique_key 查重，再以唯一索引兜底并发
 * （并发命中 DuplicateKeyException 视为已生成，跳过继续）。
 * 每个任务在创建时把检验标准项目展开为明细快照，基线后续改版不影响已生成任务。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class ProdInspScheduleServiceImpl implements IProdInspScheduleService
{
    private static final Logger log = LoggerFactory.getLogger(ProdInspScheduleServiceImpl.class);

    /** 计划/任务状态 */
    private static final String PLAN_ENABLED = "ENABLED";

    private static final String TASK_PENDING = "PENDING";

    private static final String TASK_IN_PROGRESS = "IN_PROGRESS";

    /** 逾期标识与业务结论 */
    private static final String OVERDUE_NO = "0";

    private static final String OVERDUE_YES = "1";

    private static final String BIZ_NONE = "NONE";

    /** 单项初始判定 */
    private static final String ITEM_UNCHECKED = "UNCHECKED";

    /** 值类型默认值 */
    private static final String VALUE_TYPE_NUMERIC = "NUMERIC";

    private static final String MANDATORY_YES = "1";

    /** 编码规则：巡检任务 */
    private static final String RULE_TASK = "PROD_INSP_TASK";

    /** 任务默认类型 */
    private static final String TASK_TYPE_PRODUCT = "PRODUCT";

    private static final String OPERATOR_SYSTEM = "SYSTEM";

    private static final DateTimeFormatter KEY_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    private static final DateTimeFormatter TEXT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private ProdInspPlanMapper planMapper;

    @Autowired
    private ProdInspTaskMapper taskMapper;

    @Autowired
    private ProdInspTaskItemMapper taskItemMapper;

    @Autowired
    private InspectionPlanMapper inspectionPlanMapper;

    @Autowired
    private InspectionPlanItemMapper inspectionPlanItemMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public List<LocalDateTime> previewScheduleTimes(ProdInspPlan plan, LocalDateTime from, LocalDateTime to)
    {
        return ProdInspScheduleRules.expand(plan, from, to);
    }

    @Override
    public int generateTasksForPlan(ProdInspPlan plan, LocalDateTime from, LocalDateTime to)
    {
        if (plan == null || plan.getId() == null)
        {
            return 0;
        }
        String ruleError = ProdInspScheduleRules.validate(plan);
        if (ruleError != null)
        {
            log.warn("巡检计划[{}]时间规则无效，跳过任务生成：{}", plan.getPlanCode(), ruleError);
            return 0;
        }
        List<LocalDateTime> times = ProdInspScheduleRules.expand(plan, from, to);
        if (times.isEmpty())
        {
            return 0;
        }
        InspectionPlan baseline = inspectionPlanMapper.selectById(plan.getBaselineId());
        List<InspectionPlanItem> itemStandards = baseline == null ? new ArrayList<>()
                : inspectionPlanItemMapper.selectList(new LambdaQueryWrapper<InspectionPlanItem>()
                        .eq(InspectionPlanItem::getPlanId, baseline.getId())
                        .orderByAsc(InspectionPlanItem::getSortNo)
                        .orderByAsc(InspectionPlanItem::getId));
        if (baseline == null || itemStandards.isEmpty())
        {
            log.warn("巡检计划[{}]关联检验方案不存在或无检验项目，跳过任务生成", plan.getPlanCode());
            return 0;
        }
        int created = 0;
        for (LocalDateTime scheduledAt : times)
        {
            String uniqueKey = plan.getId() + "_" + scheduledAt.format(KEY_FORMAT);
            Long exists = taskMapper.selectCount(new LambdaQueryWrapper<ProdInspTask>()
                    .eq(ProdInspTask::getScheduleUniqueKey, uniqueKey));
            if (exists != null && exists > 0)
            {
                continue;
            }
            try
            {
                createTask(plan, baseline, itemStandards, scheduledAt, uniqueKey);
                created++;
            }
            catch (DuplicateKeyException e)
            {
                // 并发排程命中唯一索引：说明已生成，跳过
                log.debug("巡检任务[{}]已存在，跳过生成", uniqueKey, e);
            }
        }
        return created;
    }

    @Override
    public int refreshOverdueFlags(LocalDateTime now)
    {
        return taskMapper.update(null, new LambdaUpdateWrapper<ProdInspTask>()
                .set(ProdInspTask::getIsOverdue, OVERDUE_YES)
                .set(ProdInspTask::getGmtModified, new Date())
                .eq(ProdInspTask::getIsOverdue, OVERDUE_NO)
                .in(ProdInspTask::getTaskStatus, TASK_PENDING, TASK_IN_PROGRESS)
                .lt(ProdInspTask::getDeadlineAt, now));
    }

    @Override
    public Map<String, Object> scheduleOnce()
    {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        LocalDateTime horizonEnd = now.plusHours(SCHEDULE_HORIZON_HOURS);
        List<ProdInspPlan> plans = planMapper.selectList(new LambdaQueryWrapper<ProdInspPlan>()
                .eq(ProdInspPlan::getPlanStatus, PLAN_ENABLED));
        int generated = 0;
        int scheduledPlans = 0;
        for (ProdInspPlan plan : plans)
        {
            if (plan.getEffectiveEnd() != null && plan.getEffectiveEnd().isBefore(now.toLocalDate()))
            {
                continue;
            }
            String ruleError = ProdInspScheduleRules.validate(plan);
            if (ruleError != null)
            {
                log.warn("巡检计划[{}]时间规则无效，跳过排程：{}", plan.getPlanCode(), ruleError);
                continue;
            }
            // 向前多覆盖 1 分钟，避免整分钟边界漏排；唯一键保证幂等
            generated += generateTasksForPlan(plan, now.minusMinutes(1), horizonEnd);
            scheduledPlans++;
            List<LocalDateTime> next = ProdInspScheduleRules.expand(plan, now, now.plusDays(7));
            planMapper.update(null, new LambdaUpdateWrapper<ProdInspPlan>()
                    .eq(ProdInspPlan::getId, plan.getId())
                    .set(ProdInspPlan::getLastScheduledAt, horizonEnd)
                    .set(ProdInspPlan::getNextScheduledAt, next.isEmpty() ? null : next.get(0))
                    .set(ProdInspPlan::getUpdateBy, OPERATOR_SYSTEM)
                    .set(ProdInspPlan::getGmtModified, new Date()));
        }
        int overdueUpdated = refreshOverdueFlags(now);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("enabledPlanCount", plans.size());
        stats.put("scheduledPlanCount", scheduledPlans);
        stats.put("generatedTaskCount", generated);
        stats.put("overdueUpdatedCount", overdueUpdated);
        stats.put("horizonEnd", horizonEnd.format(TEXT_FORMAT));
        if (generated > 0 || overdueUpdated > 0)
        {
            log.info("生产巡检排程完成：计划 {} 个，新生成任务 {} 个，新标记逾期 {} 个", scheduledPlans, generated,
                    overdueUpdated);
        }
        return stats;
    }

    /**
     * 创建一个任务及其明细快照；任务主档先插入，明细按基线项目逐行展开。
     */
    private void createTask(ProdInspPlan plan, InspectionPlan baseline, List<InspectionPlanItem> itemStandards,
            LocalDateTime scheduledAt, String uniqueKey)
    {
        int allowDelay = plan.getAllowDelayMinutes() == null || plan.getAllowDelayMinutes() < 0 ? 0
                : plan.getAllowDelayMinutes();
        ProdInspTask task = new ProdInspTask();
        task.setTaskNo(businessCodeService.generate(RULE_TASK));
        task.setScheduleUniqueKey(uniqueKey);
        task.setPlanId(plan.getId());
        task.setPlanCode(plan.getPlanCode());
        task.setPlanName(plan.getPlanName());
        task.setPlanSnapshotJson(buildPlanSnapshot(plan));
        task.setTaskType(StringUtils.hasText(plan.getPlanType()) ? plan.getPlanType() : TASK_TYPE_PRODUCT);
        task.setMaterialId(plan.getMaterialId());
        task.setMaterialCode(plan.getMaterialCode());
        task.setMaterialName(plan.getMaterialName());
        task.setProdOrderId(plan.getProdOrderId());
        task.setProdOrderNo(plan.getProdOrderNo());
        task.setProcessId(plan.getProcessId());
        task.setProcessName(plan.getProcessName());
        task.setBaselineId(baseline.getId());
        task.setScheduledAt(scheduledAt);
        task.setDeadlineAt(scheduledAt.plusMinutes(allowDelay));
        task.setIsOverdue(OVERDUE_NO);
        task.setInspectorId(plan.getOwnerId());
        task.setInspectorName(plan.getOwnerName());
        task.setTaskStatus(TASK_PENDING);
        task.setBizResult(BIZ_NONE);
        task.setDelFlag("0");
        task.setCreateBy(OPERATOR_SYSTEM);
        task.setUpdateBy(OPERATOR_SYSTEM);
        taskMapper.insert(task);

        int sort = 0;
        for (InspectionPlanItem standard : itemStandards)
        {
            sort++;
            ProdInspTaskItem item = new ProdInspTaskItem();
            item.setTaskId(task.getId());
            item.setBaselineItemId(standard.getId());
            item.setItemCode(standard.getItemCodeSnapshot());
            item.setItemName(standard.getItemNameSnapshot());
            item.setValueType(StringUtils.hasText(standard.getDataType()) ? standard.getDataType()
                    : VALUE_TYPE_NUMERIC);
            item.setStandardVal(standard.getTargetValue());
            item.setUpperLimit(standard.getUpperLimit());
            item.setLowerLimit(standard.getLowerLimit());
            item.setUnit(standard.getUnitCode());
            item.setInspectionMethod(standard.getInspectionMethod());
            item.setIsMandatory(Integer.valueOf(0).equals(standard.getRequiredFlag()) ? "0" : MANDATORY_YES);
            item.setItemResult(ITEM_UNCHECKED);
            item.setSortOrder(standard.getSortNo() == null ? sort : standard.getSortNo());
            item.setCreateBy(OPERATOR_SYSTEM);
            item.setUpdateBy(OPERATOR_SYSTEM);
            taskItemMapper.insert(item);
        }
    }

    /**
     * 计划规则快照：只保留排程判定所需字段，ID 一律转字符串避免 JSON 数字精度问题。
     */
    private String buildPlanSnapshot(ProdInspPlan plan)
    {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("planId", plan.getId() == null ? null : String.valueOf(plan.getId()));
        snapshot.put("planCode", plan.getPlanCode());
        snapshot.put("planName", plan.getPlanName());
        snapshot.put("planType", plan.getPlanType());
        snapshot.put("targetType", plan.getTargetType());
        snapshot.put("targetId", plan.getTargetId() == null ? null : String.valueOf(plan.getTargetId()));
        snapshot.put("targetCode", plan.getTargetCode());
        snapshot.put("targetName", plan.getTargetName());
        snapshot.put("baselineId", plan.getBaselineId() == null ? null : String.valueOf(plan.getBaselineId()));
        snapshot.put("baselineName", plan.getBaselineName());
        snapshot.put("ruleType", plan.getRuleType());
        snapshot.put("intervalValue", plan.getIntervalValue());
        snapshot.put("intervalUnit", plan.getIntervalUnit());
        snapshot.put("fixedTimes", plan.getFixedTimes());
        snapshot.put("shiftCodes", plan.getShiftCodes());
        snapshot.put("firstExecTime",
                plan.getFirstExecTime() == null ? null : plan.getFirstExecTime().format(TEXT_FORMAT));
        snapshot.put("effectiveStart",
                plan.getEffectiveStart() == null ? null : plan.getEffectiveStart().toString());
        snapshot.put("effectiveEnd", plan.getEffectiveEnd() == null ? null : plan.getEffectiveEnd().toString());
        snapshot.put("allowDelayMinutes", plan.getAllowDelayMinutes());
        snapshot.put("ownerId", plan.getOwnerId() == null ? null : String.valueOf(plan.getOwnerId()));
        snapshot.put("ownerName", plan.getOwnerName());
        return JSON.writeValueAsString(snapshot);
    }
}
