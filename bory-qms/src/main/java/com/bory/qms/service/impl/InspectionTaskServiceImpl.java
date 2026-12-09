package com.bory.qms.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmInspectionOrder;
import com.bory.qms.domain.QmInspectionPlan;
import com.bory.qms.domain.QmInspectionPlanItem;
import com.bory.qms.domain.QmInspectionTask;
import com.bory.qms.domain.QmInspectionTaskItem;
import com.bory.qms.domain.QmSamplingPlan;
import com.bory.qms.domain.QmSamplingRule;
import com.bory.qms.domain.dto.QmsDtos.TaskCreateDTO;
import com.bory.qms.mapper.QmInspectionOrderMapper;
import com.bory.qms.mapper.QmInspectionTaskItemMapper;
import com.bory.qms.mapper.QmInspectionTaskMapper;
import com.bory.qms.service.IInspectionPlanService;
import com.bory.qms.service.IInspectionTaskService;
import com.bory.qms.service.ISamplingPlanService;
import com.bory.qms.service.IQmsStatusLogService;
import com.bory.qms.service.sampling.SamplingCalculator;
import com.bory.system.service.IBusinessCodeService;

/**
 * 检验任务服务实现
 * <p>
 * 任务创建时把检验方案项目与抽样规则冻结为快照（含 Ac/Re 与完整规则 JSON），
 * 后续方案改版不影响已生成任务的判定依据。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class InspectionTaskServiceImpl implements IInspectionTaskService
{
    @Autowired
    private QmInspectionTaskMapper taskMapper;

    @Autowired
    private QmInspectionTaskItemMapper taskItemMapper;

    @Autowired
    private QmInspectionOrderMapper orderMapper;

    @Autowired
    private IInspectionPlanService planService;

    @Autowired
    private ISamplingPlanService samplingPlanService;

    @Autowired
    private IQmsStatusLogService statusLogService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QmInspectionTask> selectPage(Page<QmInspectionTask> page, QmInspectionTask query)
    {
        QmInspectionTask q = query == null ? new QmInspectionTask() : query;
        return taskMapper.selectPage(page, new LambdaQueryWrapper<QmInspectionTask>()
                .like(StringUtils.hasText(q.getTaskNo()), QmInspectionTask::getTaskNo, q.getTaskNo())
                .eq(StringUtils.hasText(q.getInspectionType()), QmInspectionTask::getInspectionType, q.getInspectionType())
                .eq(StringUtils.hasText(q.getSourceType()), QmInspectionTask::getSourceType, q.getSourceType())
                .eq(StringUtils.hasText(q.getTaskStatus()), QmInspectionTask::getTaskStatus, q.getTaskStatus())
                .eq(StringUtils.hasText(q.getPriority()), QmInspectionTask::getPriority, q.getPriority())
                .like(StringUtils.hasText(q.getMaterialCodeSnapshot()), QmInspectionTask::getMaterialCodeSnapshot, q.getMaterialCodeSnapshot())
                .like(StringUtils.hasText(q.getBatchNo()), QmInspectionTask::getBatchNo, q.getBatchNo())
                .eq(q.getMaterialId() != null, QmInspectionTask::getMaterialId, q.getMaterialId())
                .eq(q.getSupplierId() != null, QmInspectionTask::getSupplierId, q.getSupplierId())
                .eq(q.getAssignedTo() != null, QmInspectionTask::getAssignedTo, q.getAssignedTo())
                .orderByDesc(QmInspectionTask::getCreatedAt)
                .orderByDesc(QmInspectionTask::getId));
    }

    @Override
    public Map<String, Object> detail(Long id)
    {
        QmInspectionTask task = getTask(id);
        Map<String, Object> result = new HashMap<>();
        result.put("task", task);
        result.put("items", taskItemMapper.selectList(new LambdaQueryWrapper<QmInspectionTaskItem>()
                .eq(QmInspectionTaskItem::getTaskId, id)
                .orderByAsc(QmInspectionTaskItem::getSortNo)
                .orderByAsc(QmInspectionTaskItem::getId)));
        result.put("orders", orderMapper.selectList(new LambdaQueryWrapper<QmInspectionOrder>()
                .eq(QmInspectionOrder::getTaskId, id)
                .orderByDesc(QmInspectionOrder::getAttemptNo)));
        return result;
    }

    @Override
    public QmInspectionTask getTask(Long id)
    {
        QmInspectionTask task = id == null ? null : taskMapper.selectById(id);
        if (task == null)
        {
            throw new ServiceException("检验任务不存在：" + id);
        }
        return task;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTask(TaskCreateDTO dto, Long userId)
    {
        validate(dto);
        QmInspectionPlan plan;
        if (dto.getPlanId() != null)
        {
            Map<String, Object> planDetail = planService.detail(dto.getPlanId());
            plan = (QmInspectionPlan) planDetail.get("plan");
            if (!QmsStatus.PlanStatus.PUBLISHED.equals(plan.getStatus()))
            {
                throw new ServiceException("指定检验方案未发布，不能生成任务");
            }
            if (!plan.getInspectionType().equals(dto.getInspectionType()))
            {
                throw new ServiceException("指定检验方案类型与任务类型不一致");
            }
        }
        else
        {
            plan = planService.findApplicablePlan(dto.getInspectionType(), dto.getMaterialId(),
                    null, dto.getProductionOperationId(), dto.getSupplierId(), dto.getEquipmentId());
        }
        List<QmInspectionPlanItem> planItems = planService.selectItems(plan.getId());
        if (planItems.isEmpty())
        {
            throw new ServiceException("检验方案未配置检验项目：" + plan.getPlanCode());
        }

        QmInspectionTask task = new QmInspectionTask();
        task.setTaskNo(businessCodeService.generate(QmsStatus.CodeRule.taskRule(dto.getInspectionType())));
        task.setInspectionType(dto.getInspectionType());
        task.setSourceType(dto.getSourceType());
        task.setSourceId(dto.getSourceId());
        task.setSourceLineId(dto.getSourceLineId());
        task.setSourceNoSnapshot(dto.getSourceNoSnapshot());
        task.setCompanyId(dto.getCompanyId());
        task.setSiteId(dto.getSiteId());
        task.setMaterialId(dto.getMaterialId());
        task.setMaterialCodeSnapshot(dto.getMaterialCodeSnapshot());
        task.setMaterialNameSnapshot(dto.getMaterialNameSnapshot());
        task.setSupplierId(dto.getSupplierId());
        task.setProductionOrderId(dto.getProductionOrderId());
        task.setProductionOperationId(dto.getProductionOperationId());
        task.setEquipmentId(dto.getEquipmentId());
        task.setWarehouseId(dto.getWarehouseId());
        task.setLocationId(dto.getLocationId());
        task.setBatchNo(dto.getBatchNo());
        task.setLotQty(dto.getLotQty());
        task.setInspectionPlanId(plan.getId());
        task.setPatrolScheduleId(dto.getPatrolScheduleId());
        task.setPriority(StringUtils.hasText(dto.getPriority()) ? dto.getPriority() : "NORMAL");
        task.setPlannedAt(dto.getPlannedAt());
        task.setDueAt(dto.getDueAt());
        task.setAutoHoldOnFail(dto.getAutoHoldOnFail() == null || dto.getAutoHoldOnFail() ? 1 : 0);
        task.setCreatedBy(userId);
        task.setUpdatedBy(userId);
        if (dto.getAssignedTo() != null)
        {
            task.setAssignedTo(dto.getAssignedTo());
            task.setAssignedAt(new Date());
            task.setTaskStatus(QmsStatus.TaskStatus.ASSIGNED);
        }
        else
        {
            task.setTaskStatus(QmsStatus.TaskStatus.PENDING);
        }
        taskMapper.insert(task);

        for (QmInspectionPlanItem planItem : planItems)
        {
            insertTaskItem(task.getId(), planItem, dto.getLotQty());
        }
        statusLogService.log(QmsStatus.BusinessType.TASK, task.getId(), null, task.getTaskStatus(),
                "创建检验任务", userId);
        return task.getId();
    }

    @Override
    public void assign(Long taskId, Long assigneeId, Long operatorId)
    {
        if (assigneeId == null)
        {
            throw new ServiceException("请选择检验人");
        }
        QmInspectionTask task = getTask(taskId);
        if (!QmsStatus.TaskStatus.PENDING.equals(task.getTaskStatus())
                && !QmsStatus.TaskStatus.ASSIGNED.equals(task.getTaskStatus()))
        {
            throw new ServiceException("当前任务状态不允许分配：" + task.getTaskStatus());
        }
        String from = task.getTaskStatus();
        task.setAssignedTo(assigneeId);
        task.setAssignedAt(new Date());
        task.setTaskStatus(QmsStatus.TaskStatus.ASSIGNED);
        task.setUpdatedBy(operatorId);
        taskMapper.updateById(task);
        statusLogService.log(QmsStatus.BusinessType.TASK, taskId, from, task.getTaskStatus(), "分配检验人", operatorId);
    }

    @Override
    public void cancel(Long taskId, String reason, Long operatorId)
    {
        QmInspectionTask task = getTask(taskId);
        if (!QmsStatus.TaskStatus.PENDING.equals(task.getTaskStatus())
                && !QmsStatus.TaskStatus.ASSIGNED.equals(task.getTaskStatus()))
        {
            throw new ServiceException("只有待检验/已分配任务可以取消");
        }
        String from = task.getTaskStatus();
        task.setTaskStatus(QmsStatus.TaskStatus.CANCELLED);
        task.setCancelReason(reason);
        task.setUpdatedBy(operatorId);
        taskMapper.updateById(task);
        statusLogService.log(QmsStatus.BusinessType.TASK, taskId, from, task.getTaskStatus(),
                StringUtils.hasText(reason) ? reason : "取消任务", operatorId);
    }

    private void validate(TaskCreateDTO dto)
    {
        if (dto == null)
        {
            throw new ServiceException("任务参数为空");
        }
        if (!StringUtils.hasText(dto.getInspectionType()))
        {
            throw new ServiceException("检验类型必填");
        }
        if (!List.of(QmsStatus.Inspection.IQC, QmsStatus.Inspection.FAI, QmsStatus.Inspection.IPQC,
                QmsStatus.Inspection.OPQC, QmsStatus.Inspection.FQC, QmsStatus.Inspection.OQC)
                .contains(dto.getInspectionType()))
        {
            throw new ServiceException("检验类型非法：" + dto.getInspectionType());
        }
        if (!StringUtils.hasText(dto.getSourceType()))
        {
            throw new ServiceException("来源类型必填");
        }
        if (dto.getLotQty() == null || dto.getLotQty().signum() <= 0)
        {
            throw new ServiceException("待检批量必须大于 0");
        }
    }

    private void insertTaskItem(Long taskId, QmInspectionPlanItem planItem, BigDecimal lotQty)
    {
        QmInspectionTaskItem item = new QmInspectionTaskItem();
        item.setTaskId(taskId);
        item.setPlanItemId(planItem.getId());
        item.setInspectionItemId(planItem.getInspectionItemId());
        item.setItemCodeSnapshot(planItem.getItemCodeSnapshot());
        item.setItemNameSnapshot(planItem.getItemNameSnapshot());
        item.setDataType(planItem.getDataType());
        item.setJudgementType(planItem.getJudgementType());
        item.setStandardText(planItem.getStandardText());
        item.setTargetValue(planItem.getTargetValue());
        item.setLowerLimit(planItem.getLowerLimit());
        item.setUpperLimit(planItem.getUpperLimit());
        item.setToleranceMinus(planItem.getToleranceMinus());
        item.setTolerancePlus(planItem.getTolerancePlus());
        item.setOptionValuesJson(planItem.getOptionValuesJson());
        item.setUnitCode(planItem.getUnitCode());
        item.setInspectionMethod(planItem.getInspectionMethod());
        item.setRequiredFlag(planItem.getRequiredFlag());
        item.setAllowNa(planItem.getAllowNa());
        item.setSortNo(planItem.getSortNo());

        if (planItem.getSamplingPlanId() != null)
        {
            QmSamplingPlan samplingPlan = samplingPlanService.selectPublished().stream()
                    .filter(p -> p.getId().equals(planItem.getSamplingPlanId()))
                    .findFirst()
                    .orElseThrow(() -> new ServiceException(
                            "检验项目 " + planItem.getItemCodeSnapshot() + " 引用的抽样方案未发布或不存在"));
            List<QmSamplingRule> rules = samplingPlanService.selectRules(samplingPlan.getId());
            SamplingCalculator.MatchResult match;
            try
            {
                match = SamplingCalculator.calculate(rules, lotQty);
            }
            catch (IllegalArgumentException e)
            {
                throw new ServiceException("检验项目 " + planItem.getItemCodeSnapshot() + " 抽样计算失败：" + e.getMessage());
            }
            QmSamplingRule rule = match.rule();
            item.setSamplingPlanId(samplingPlan.getId());
            item.setSamplingRuleId(rule.getId());
            item.setSamplingModeSnapshot(rule.getSampleSizeMode());
            item.setSampleQty(match.sampleQty());
            item.setAcceptQty(rule.getAcceptQty());
            item.setRejectQty(rule.getRejectQty());
            item.setSamplingSnapshotJson(buildSnapshot(samplingPlan, rule, match.sampleQty(), lotQty));
        }
        else
        {
            int sampleQty = lotQty.setScale(0, RoundingMode.CEILING).max(BigDecimal.ONE).intValue();
            item.setSamplingModeSnapshot(QmsStatus.SamplingMode.FULL);
            item.setSampleQty(sampleQty);
            item.setAcceptQty(0);
            item.setRejectQty(1);
            JSONObject snapshot = new JSONObject();
            snapshot.put("default", true);
            snapshot.put("mode", QmsStatus.SamplingMode.FULL);
            snapshot.put("lotQty", lotQty.toPlainString());
            snapshot.put("sampleQty", sampleQty);
            snapshot.put("acceptQty", 0);
            snapshot.put("rejectQty", 1);
            item.setSamplingSnapshotJson(snapshot.toJSONString());
        }
        taskItemMapper.insert(item);
    }

    private String buildSnapshot(QmSamplingPlan plan, QmSamplingRule rule, int sampleQty, BigDecimal lotQty)
    {
        JSONObject snapshot = new JSONObject();
        snapshot.put("samplingPlanId", String.valueOf(plan.getId()));
        snapshot.put("samplingCode", plan.getSamplingCode());
        snapshot.put("versionNo", plan.getVersionNo());
        snapshot.put("ruleId", String.valueOf(rule.getId()));
        snapshot.put("ruleNo", rule.getRuleNo());
        snapshot.put("mode", rule.getSampleSizeMode());
        snapshot.put("sampleSizeValue", rule.getSampleSizeValue() == null ? null : rule.getSampleSizeValue().toPlainString());
        snapshot.put("minSampleQty", rule.getMinSampleQty());
        snapshot.put("maxSampleQty", rule.getMaxSampleQty());
        snapshot.put("lotQtyMin", rule.getLotQtyMin() == null ? null : rule.getLotQtyMin().toPlainString());
        snapshot.put("lotQtyMax", rule.getLotQtyMax() == null ? null : rule.getLotQtyMax().toPlainString());
        snapshot.put("acceptQty", rule.getAcceptQty());
        snapshot.put("rejectQty", rule.getRejectQty());
        snapshot.put("aqlLevel", rule.getAqlLevel());
        snapshot.put("lotQty", lotQty.toPlainString());
        snapshot.put("sampleQty", sampleQty);
        return snapshot.toJSONString();
    }
}
