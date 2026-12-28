package com.bory.qms.inspection.service.impl;

import java.util.LinkedHashMap;
import com.bory.common.json.BoryJson;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.inspection.domain.InspectionOrder;
import com.bory.qms.inspection.domain.InspectionPlan;
import com.bory.qms.inspection.domain.InspectionPlanItem;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.domain.InspectionTaskItem;
import com.bory.qms.sampling.domain.SamplingPlan;
import com.bory.qms.sampling.domain.SamplingRule;
import com.bory.qms.inspection.domain.dto.TaskCreateDTO;
import com.bory.qms.inspection.mapper.InspectionOrderMapper;
import com.bory.qms.inspection.mapper.InspectionTaskItemMapper;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import com.bory.qms.inspection.service.IInspectionPlanService;
import com.bory.qms.inspection.service.IInspectionTaskService;
import com.bory.qms.sampling.service.ISamplingPlanService;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.qms.sampling.service.SamplingCalculator;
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
    private InspectionTaskMapper taskMapper;

    @Autowired
    private InspectionTaskItemMapper taskItemMapper;

    @Autowired
    private InspectionOrderMapper orderMapper;

    @Autowired
    private IInspectionPlanService planService;

    @Autowired
    private ISamplingPlanService samplingPlanService;

    @Autowired
    private IStatusLogService statusLogService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<InspectionTask> selectPage(Page<InspectionTask> page, InspectionTask query)
    {
        InspectionTask q = query == null ? new InspectionTask() : query;
        return taskMapper.selectPage(page, new LambdaQueryWrapper<InspectionTask>()
                .like(StringUtils.hasText(q.getTaskNo()), InspectionTask::getTaskNo, q.getTaskNo())
                .eq(StringUtils.hasText(q.getInspectionType()), InspectionTask::getInspectionType, q.getInspectionType())
                .eq(StringUtils.hasText(q.getSourceType()), InspectionTask::getSourceType, q.getSourceType())
                .eq(StringUtils.hasText(q.getTaskStatus()), InspectionTask::getTaskStatus, q.getTaskStatus())
                .eq(StringUtils.hasText(q.getPriority()), InspectionTask::getPriority, q.getPriority())
                .like(StringUtils.hasText(q.getMaterialCodeSnapshot()), InspectionTask::getMaterialCodeSnapshot, q.getMaterialCodeSnapshot())
                .like(StringUtils.hasText(q.getBatchNo()), InspectionTask::getBatchNo, q.getBatchNo())
                .eq(q.getMaterialId() != null, InspectionTask::getMaterialId, q.getMaterialId())
                .eq(q.getSupplierId() != null, InspectionTask::getSupplierId, q.getSupplierId())
                .eq(q.getAssignedTo() != null, InspectionTask::getAssignedTo, q.getAssignedTo())
                .eq(q.getProjectId() != null, InspectionTask::getProjectId, q.getProjectId())
                .orderByDesc(InspectionTask::getCreatedAt)
                .orderByDesc(InspectionTask::getId));
    }

    @Override
    public Map<String, Object> detail(Long id)
    {
        InspectionTask task = getTask(id);
        Map<String, Object> result = new HashMap<>();
        result.put("task", task);
        result.put("items", taskItemMapper.selectList(new LambdaQueryWrapper<InspectionTaskItem>()
                .eq(InspectionTaskItem::getTaskId, id)
                .orderByAsc(InspectionTaskItem::getSortNo)
                .orderByAsc(InspectionTaskItem::getId)));
        result.put("orders", orderMapper.selectList(new LambdaQueryWrapper<InspectionOrder>()
                .eq(InspectionOrder::getTaskId, id)
                .orderByDesc(InspectionOrder::getAttemptNo)));
        return result;
    }

    @Override
    public InspectionTask getTask(Long id)
    {
        InspectionTask task = id == null ? null : taskMapper.selectById(id);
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
        InspectionPlan plan;
        if (dto.getPlanId() != null)
        {
            Map<String, Object> planDetail = planService.detail(dto.getPlanId());
            plan = (InspectionPlan) planDetail.get("plan");
            if (!QualityStatus.PlanStatus.PUBLISHED.equals(plan.getStatus()))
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
        List<InspectionPlanItem> planItems = planService.selectItems(plan.getId());
        if (planItems.isEmpty())
        {
            throw new ServiceException("检验方案未配置检验项目：" + plan.getPlanCode());
        }

        InspectionTask task = new InspectionTask();
        task.setTaskNo(businessCodeService.generate(QualityStatus.CodeRule.taskRule(dto.getInspectionType())));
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
            task.setTaskStatus(QualityStatus.TaskStatus.ASSIGNED);
        }
        else
        {
            task.setTaskStatus(QualityStatus.TaskStatus.PENDING);
        }
        taskMapper.insert(task);

        for (InspectionPlanItem planItem : planItems)
        {
            insertTaskItem(task.getId(), planItem, dto.getLotQty());
        }
        statusLogService.log(QualityStatus.BusinessType.TASK, task.getId(), null, task.getTaskStatus(),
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
        InspectionTask task = getTask(taskId);
        if (!QualityStatus.TaskStatus.PENDING.equals(task.getTaskStatus())
                && !QualityStatus.TaskStatus.ASSIGNED.equals(task.getTaskStatus()))
        {
            throw new ServiceException("当前任务状态不允许分配：" + task.getTaskStatus());
        }
        String from = task.getTaskStatus();
        task.setAssignedTo(assigneeId);
        task.setAssignedAt(new Date());
        task.setTaskStatus(QualityStatus.TaskStatus.ASSIGNED);
        task.setUpdatedBy(operatorId);
        taskMapper.updateById(task);
        statusLogService.log(QualityStatus.BusinessType.TASK, taskId, from, task.getTaskStatus(), "分配检验人", operatorId);
    }

    @Override
    public void cancel(Long taskId, String reason, Long operatorId)
    {
        InspectionTask task = getTask(taskId);
        if (!QualityStatus.TaskStatus.PENDING.equals(task.getTaskStatus())
                && !QualityStatus.TaskStatus.ASSIGNED.equals(task.getTaskStatus()))
        {
            throw new ServiceException("只有待检验/已分配任务可以取消");
        }
        String from = task.getTaskStatus();
        task.setTaskStatus(QualityStatus.TaskStatus.CANCELLED);
        task.setCancelReason(reason);
        task.setUpdatedBy(operatorId);
        taskMapper.updateById(task);
        statusLogService.log(QualityStatus.BusinessType.TASK, taskId, from, task.getTaskStatus(),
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
        if (!List.of(QualityStatus.Inspection.IQC, QualityStatus.Inspection.FAI, QualityStatus.Inspection.IPQC,
                QualityStatus.Inspection.OPQC, QualityStatus.Inspection.FQC, QualityStatus.Inspection.OQC)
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

    private void insertTaskItem(Long taskId, InspectionPlanItem planItem, BigDecimal lotQty)
    {
        InspectionTaskItem item = new InspectionTaskItem();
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
            SamplingPlan samplingPlan = samplingPlanService.selectPublished().stream()
                    .filter(p -> p.getId().equals(planItem.getSamplingPlanId()))
                    .findFirst()
                    .orElseThrow(() -> new ServiceException(
                            "检验项目 " + planItem.getItemCodeSnapshot() + " 引用的抽样方案未发布或不存在"));
            List<SamplingRule> rules = samplingPlanService.selectRules(samplingPlan.getId());
            SamplingCalculator.MatchResult match;
            try
            {
                match = SamplingCalculator.calculate(rules, lotQty);
            }
            catch (IllegalArgumentException e)
            {
                throw new ServiceException("检验项目 " + planItem.getItemCodeSnapshot() + " 抽样计算失败：" + e.getMessage());
            }
            SamplingRule rule = match.rule();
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
            item.setSamplingModeSnapshot(QualityStatus.SamplingMode.FULL);
            item.setSampleQty(sampleQty);
            item.setAcceptQty(0);
            item.setRejectQty(1);
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("default", true);
            snapshot.put("mode", QualityStatus.SamplingMode.FULL);
            snapshot.put("lotQty", lotQty.toPlainString());
            snapshot.put("sampleQty", sampleQty);
            snapshot.put("acceptQty", 0);
            snapshot.put("rejectQty", 1);
            item.setSamplingSnapshotJson(BoryJson.wire().toJson(snapshot));
        }
        taskItemMapper.insert(item);
    }

    private String buildSnapshot(SamplingPlan plan, SamplingRule rule, int sampleQty, BigDecimal lotQty)
    {
        Map<String, Object> snapshot = new LinkedHashMap<>();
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
        return BoryJson.wire().toJson(snapshot);
    }
}
