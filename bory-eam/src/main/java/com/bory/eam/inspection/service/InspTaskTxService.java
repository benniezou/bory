package com.bory.eam.inspection.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.inspection.dto.InspManualTaskRequest;
import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.dto.InspUserRow;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** 任务生成事务模板：单任务生成失败隔离，生成键唯一幂等。 */
@Service
public class InspTaskTxService {

    private final InspTaskMapper taskMapper;
    private final InspTaskItemMapper taskItemMapper;
    private final InspTaskGenerationLogMapper generationLogMapper;
    private final InspPlanService planService;
    private final InspLibraryService libraryService;
    private final InspObjectPort objectPort;
    private final InspSupport support;
    private final BusinessNumberGenerator numberGenerator;

    public InspTaskTxService(InspTaskMapper taskMapper, InspTaskItemMapper taskItemMapper,
                             InspTaskGenerationLogMapper generationLogMapper,
                             InspPlanService planService, InspLibraryService libraryService,
                             InspObjectPort objectPort, InspSupport support,
                             BusinessNumberGenerator numberGenerator) {
        this.taskMapper = taskMapper;
        this.taskItemMapper = taskItemMapper;
        this.generationLogMapper = generationLogMapper;
        this.planService = planService;
        this.libraryService = libraryService;
        this.objectPort = objectPort;
        this.support = support;
        this.numberGenerator = numberGenerator;
    }

    private OperatorContext operator() {
        return OperatorContext.current();
    }

    private LocalDateTime now() {
        return LocalDateTime.now();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Long generateOne(InspPlan plan, InspPlanObject planObject, InspPlanSchedule schedule,
                            LocalDate date, String slot, LocalDateTime scheduledAt, LocalDateTime dueAt) {
        String generationKey = "GEN:" + plan.getId() + ":" + planObject.getId() + ":" + date + ":" + slot;
        InspTaskGenerationLog log = generationLogMapper.selectOne(Wrappers.<InspTaskGenerationLog>lambdaQuery()
                .eq(InspTaskGenerationLog::getGenerationKey, generationKey).last("LIMIT 1"));
        if (log != null && (InspConstants.GENERATION_SUCCESS.equals(log.getGenerationStatus())
                || InspConstants.GENERATION_SKIPPED.equals(log.getGenerationStatus()))) {
            return null;
        }
        Long existingTask = taskMapper.selectCount(Wrappers.<InspTask>lambdaQuery()
                .eq(InspTask::getGenerationKey, generationKey));
        if (existingTask != null && existingTask > 0) {
            markLogSkipped(log, plan, planObject, generationKey, date, slot);
            return null;
        }
        List<InspPlanService.ResolvedItem> resolved = planService.resolveItems(plan, planObject, date);
        Long templateId = planObject.getTemplateId() != null ? planObject.getTemplateId() : plan.getTemplateId();
        if (templateId == null) {
            InspObjectConfig objectConfig = libraryService.findActiveObjectConfig(plan.getBusinessDomain(),
                    plan.getItemUsage(), planObject.getObjectType(), planObject.getObjectId(), date);
            templateId = objectConfig == null ? null : objectConfig.getTemplateId();
        }
        InspTemplate template = templateId == null ? null : libraryService.requireTemplate(templateId);
        Integer templateVersion = template == null ? null : template.getVersionNo();
        Long assigneeId = planObject.getAssigneeId() != null ? planObject.getAssigneeId() : plan.getDefaultAssigneeId();
        if (assigneeId == null) {
            throw new ServiceException("执行人不能为空");
        }
        InspUserRow assignee = objectPort.requireUser(assigneeId);
        String assigneeName = assignee.displayName();
        InspObjectRow objectRow = objectPort.requireObject(planObject.getObjectType(), planObject.getObjectId());
        Map<String, Object> objectSnapshot = objectPort.snapshot(planObject.getObjectType(), planObject.getObjectId());
        Map<String, Object> taskSnapshot = new LinkedHashMap<>();
        taskSnapshot.put("planId", String.valueOf(plan.getId()));
        taskSnapshot.put("planCode", plan.getPlanCode());
        taskSnapshot.put("planName", plan.getPlanName());
        taskSnapshot.put("planObjectId", String.valueOf(planObject.getId()));
        taskSnapshot.put("businessDomain", plan.getBusinessDomain());
        taskSnapshot.put("itemUsage", plan.getItemUsage());
        taskSnapshot.put("templateId", templateId == null ? null : String.valueOf(templateId));
        taskSnapshot.put("templateCode", template == null ? null : template.getTemplateCode());
        taskSnapshot.put("templateName", template == null ? null : template.getTemplateName());
        taskSnapshot.put("templateVersionNo", templateVersion);
        taskSnapshot.put("formStyle", template == null ? null : template.getFormStyle());
        taskSnapshot.put("categoryCode", template == null ? null : template.getCategoryCode());
        taskSnapshot.put("overduePolicy", plan.getOverduePolicy() == null
                ? InspConstants.OVERDUE_KEEP_OPEN : plan.getOverduePolicy());
        taskSnapshot.put("objectType", planObject.getObjectType());
        taskSnapshot.put("objectId", String.valueOf(planObject.getObjectId()));
        taskSnapshot.put("objectCode", objectRow.getCode());
        taskSnapshot.put("objectName", objectRow.getName());
        taskSnapshot.put("scheduleType", schedule.getScheduleType());
        taskSnapshot.put("executionSlot", slot);
        taskSnapshot.put("scheduledDate", date.toString());
        taskSnapshot.put("scheduledAt", scheduledAt == null ? null : scheduledAt.toString());
        taskSnapshot.put("dueAt", dueAt == null ? null : dueAt.toString());
        taskSnapshot.put("graceMinutes", schedule.getGraceMinutes());
        taskSnapshot.put("assigneeId", String.valueOf(assigneeId));
        taskSnapshot.put("assigneeName", assigneeName);
        taskSnapshot.put("generationKey", generationKey);
        taskSnapshot.put("generatedAt", now().toString());
        Long taskId = persistTask(plan.getId(), planObject.getId(), planObject.getObjectType(), planObject.getObjectId(),
                objectRow, planObject.getObjectLocationId(), plan.getBusinessDomain(), plan.getItemUsage(),
                templateId, templateVersion, assigneeId, assigneeName, assignee.getDeptId(), assignee.getDeptName(),
                date, scheduledAt, dueAt, slot, taskSnapshot, objectSnapshot, generationKey, resolved, null);
        upsertLogSuccess(log, plan, planObject, generationKey, date, slot, taskId);
        return taskId;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Long createManualTask(InspManualTaskRequest req) {
        if (req == null) throw new ServiceException("任务信息不能为空");
        OperatorContext op = operator();
        String domain = support.requireEnum(req.getBusinessDomain(), InspConstants.DOMAINS, "业务域");
        String usage = support.requireEnum(req.getItemUsage(), InspConstants.ITEM_USAGES, "项目用途");
        String objectType = support.requireEnum(req.getObjectType(), InspConstants.OBJECT_TYPES, "对象类型");
        InspObjectRow objectRow = objectPort.requireObject(objectType, req.getObjectId());
        Long templateId = req.getTemplateId();
        if (templateId != null) {
            InspTemplate template = libraryService.requireTemplate(templateId);
            if (!Objects.equals(template.getBusinessDomain(), domain) || !Objects.equals(template.getItemUsage(), usage)) {
                throw new ServiceException("模板与任务业务域或用途不匹配");
            }
        }
        LocalDate date = StringUtils.hasText(req.getScheduledDate())
                ? support.parseDate(req.getScheduledDate(), "计划日期") : LocalDate.now();
        LocalDateTime scheduledAt = StringUtils.hasText(req.getScheduledAt())
                ? support.parseDateTime(req.getScheduledAt(), "计划时间") : date.atTime(9, 0);
        LocalDateTime dueAt = StringUtils.hasText(req.getDueAt())
                ? support.parseDateTime(req.getDueAt(), "截止时间") : scheduledAt.plusDays(1);
        if (dueAt.isBefore(scheduledAt)) {
            throw new ServiceException("截止时间不能早于计划时间");
        }
        List<InspPlanService.ResolvedItem> resolved = planService.resolveManualItems(domain, usage, objectType,
                req.getObjectId(), templateId, req.getItemIds(), date);
        if (templateId == null) {
            InspObjectConfig cfg = libraryService.findActiveObjectConfig(domain, usage, objectType, req.getObjectId(), date);
            templateId = cfg == null ? null : cfg.getTemplateId();
        }
        Integer templateVersion = templateId == null ? null : libraryService.requireTemplate(templateId).getVersionNo();
        String slot = support.firstNonBlank(req.getExecutionSlot(), InspConstants.DEFAULT_SLOT).toUpperCase();
        String generationKey = StringUtils.hasText(req.getGenerationKey())
                ? support.requireText(req.getGenerationKey(), "生成键", 160)
                : "MANUAL:" + UUID.randomUUID();
        Long dupTask = taskMapper.selectCount(Wrappers.<InspTask>lambdaQuery().eq(InspTask::getGenerationKey, generationKey));
        if (dupTask != null && dupTask > 0) {
            throw new ServiceException("生成键已存在，请勿重复提交");
        }
        Long assigneeId = StringUtils.hasText(req.getAssigneeId())
                ? ValueFormats.parseId(req.getAssigneeId(), "执行人ID") : op.getOperatorId();
        InspUserRow assignee = objectPort.findUser(assigneeId);
        String assigneeName = support.firstNonBlank(req.getAssigneeName(),
                assignee == null ? null : assignee.displayName());
        Long deptId = StringUtils.hasText(req.getDepartmentId())
                ? ValueFormats.parseId(req.getDepartmentId(), "部门ID")
                : (assignee == null ? null : assignee.getDeptId());
        String deptName = support.firstNonBlank(req.getDepartmentName(),
                assignee == null ? null : assignee.getDeptName());
        Map<String, Object> objectSnapshot = objectPort.snapshot(objectType, req.getObjectId());
        Map<String, Object> taskSnapshot = new LinkedHashMap<>();
        taskSnapshot.put("manual", true);
        taskSnapshot.put("businessDomain", domain);
        taskSnapshot.put("itemUsage", usage);
        taskSnapshot.put("templateId", templateId == null ? null : String.valueOf(templateId));
        taskSnapshot.put("objectType", objectType);
        taskSnapshot.put("objectId", String.valueOf(req.getObjectId()));
        taskSnapshot.put("objectCode", objectRow.getCode());
        taskSnapshot.put("objectName", objectRow.getName());
        taskSnapshot.put("generationKey", generationKey);
        taskSnapshot.put("generatedAt", now().toString());
        return persistTask(null, null, objectType, req.getObjectId(), objectRow,
                InspConstants.OBJECT_LOCATION.equals(objectType) ? req.getObjectId() : null,
                domain, usage, templateId, templateVersion, assigneeId,
                support.text(assigneeName, "执行人姓名", 128),
                deptId, support.text(deptName, "部门名称", 128),
                date, scheduledAt, dueAt, slot, taskSnapshot, objectSnapshot, generationKey, resolved,
                support.text(req.getRemark(), "备注", 500));
    }

    private Long persistTask(Long planId, Long planObjectId, String objectType, Long objectId,
                             InspObjectRow objectRow, Long objectLocationId, String domain, String usage,
                             Long templateId, Integer templateVersion, Long assigneeId, String assigneeName,
                             Long departmentId, String departmentName, LocalDate scheduledDate,
                             LocalDateTime scheduledAt, LocalDateTime dueAt, String executionSlot,
                             Map<String, Object> taskSnapshot, Map<String, Object> objectSnapshot,
                             String generationKey, List<InspPlanService.ResolvedItem> resolved, String remark) {
        OperatorContext op = operator();
        LocalDateTime now = now();
        InspTask task = new InspTask();
        task.setTaskCode(numberGenerator.next(InspConstants.NUMBER_TASK, null));
        task.setBusinessDomain(domain);
        task.setItemUsage(usage);
        task.setPlanId(planId);
        task.setPlanObjectId(planObjectId);
        task.setObjectType(objectType);
        task.setObjectId(objectId);
        task.setObjectCodeSnapshot(objectRow.getCode());
        task.setObjectNameSnapshot(objectRow.getName());
        task.setObjectLocationId(objectLocationId);
        task.setObjectSnapshot(support.toJson(objectSnapshot));
        task.setTemplateId(templateId);
        task.setTemplateVersionNo(templateVersion);
        task.setAssigneeId(assigneeId);
        task.setAssigneeNameSnapshot(assigneeName);
        task.setDepartmentId(departmentId);
        task.setDepartmentNameSnapshot(departmentName);
        task.setScheduledDate(scheduledDate);
        task.setScheduledAt(scheduledAt);
        task.setDueAt(dueAt);
        task.setExecutionSlot(executionSlot);
        task.setTaskStatus(InspConstants.TASK_PENDING);
        task.setIsOverdue(0);
        task.setGenerationKey(generationKey);
        task.setTaskSnapshot(support.toJson(taskSnapshot));
        task.setSubmitVersion(0);
        task.setRemark(remark);
        task.setCreateBy(op.getOperatorId());
        task.setCreateTime(now);
        task.setUpdateBy(op.getOperatorId());
        task.setUpdateTime(now);
        taskMapper.insert(task);
        int sort = 0;
        for (InspPlanService.ResolvedItem resolvedItem : resolved) {
            InspItem item = resolvedItem.getItem();
            InspTaskItem row = new InspTaskItem();
            row.setTaskId(task.getId());
            row.setItemId(item.getId());
            row.setItemCodeSnapshot(item.getItemCode());
            row.setItemNameSnapshot(item.getItemName());
            row.setItemVersionNo(item.getVersionNo() == null ? 1 : item.getVersionNo());
            row.setDataTypeSnapshot(item.getDataType());
            row.setDataSourceSnapshot(item.getDataSource());
            row.setCollectionStrategySnapshot(item.getCollectionStrategy());
            row.setFieldConfigSnapshot(buildFieldConfigSnapshot(item));
            row.setRuleSnapshot(libraryService.buildRuleSnapshot(item.getId()));
            row.setSortNo(resolvedItem.getSortNo() > 0 ? resolvedItem.getSortNo() : sort);
            row.setIsRequired(resolvedItem.isRequired() ? 1 : 0);
            row.setAllowNa(resolvedItem.isAllowNa() ? 1 : 0);
            row.setRequirePhoto(resolvedItem.isRequirePhoto() ? 1 : 0);
            row.setRequireRemark(resolvedItem.isRequireRemark() ? 1 : 0);
            row.setItemStatus(InspConstants.ITEM_PENDING);
            row.setVersion(0);
            row.setCreateBy(op.getOperatorId());
            row.setCreateTime(now);
            row.setUpdateBy(op.getOperatorId());
            row.setUpdateTime(now);
            taskItemMapper.insert(row);
            sort++;
        }
        return task.getId();
    }

    private String buildFieldConfigSnapshot(InspItem item) {
        Map<String, Object> cfg = new LinkedHashMap<>();
        tools.jackson.databind.JsonNode node = support.readJson(item.getFieldConfig(), "控件配置");
        if (node != null && node.isObject()) {
            Iterator<Map.Entry<String, tools.jackson.databind.JsonNode>> fields = node.properties().iterator();
            while (fields.hasNext()) {
                Map.Entry<String, tools.jackson.databind.JsonNode> entry = fields.next();
                cfg.put(entry.getKey(), entry.getValue());
            }
        }
        if (StringUtils.hasText(item.getUnit()) && !cfg.containsKey("unit")) {
            cfg.put("unit", item.getUnit().trim());
        }
        if (InspConstants.DATA_TYPE_SINGLE_SELECT.equals(item.getDataType())) {
            List<Map<String, Object>> options = libraryService.optionsSnapshot(item.getId());
            if (!options.isEmpty()) {
                cfg.put("options", options);
            }
        }
        return cfg.isEmpty() ? null : support.toJson(cfg);
    }

    private void upsertLogSuccess(InspTaskGenerationLog existing, InspPlan plan, InspPlanObject planObject,
                                  String generationKey, LocalDate date, String slot, Long taskId) {
        OperatorContext op = operator();
        LocalDateTime now = now();
        if (existing == null) {
            InspTaskGenerationLog log = new InspTaskGenerationLog();
            log.setBusinessDomain(plan.getBusinessDomain());
            log.setPlanId(plan.getId());
            log.setPlanObjectId(planObject.getId());
            log.setGenerationKey(generationKey);
            log.setScheduledDate(date);
            log.setExecutionSlot(slot);
            log.setGenerationStatus(InspConstants.GENERATION_SUCCESS);
            log.setTaskId(taskId);
            log.setStartedAt(now);
            log.setFinishedAt(now);
            log.setRetryCount(0);
            log.setCreateBy(op.getOperatorId());
            log.setCreateTime(now);
            log.setUpdateBy(op.getOperatorId());
            log.setUpdateTime(now);
            generationLogMapper.insert(log);
        } else {
            generationLogMapper.update(null, Wrappers.<InspTaskGenerationLog>lambdaUpdate()
                    .eq(InspTaskGenerationLog::getId, existing.getId())
                    .set(InspTaskGenerationLog::getGenerationStatus, InspConstants.GENERATION_SUCCESS)
                    .set(InspTaskGenerationLog::getTaskId, taskId)
                    .set(InspTaskGenerationLog::getErrorMessage, null)
                    .set(InspTaskGenerationLog::getFinishedAt, now)
                    .set(InspTaskGenerationLog::getUpdateBy, op.getOperatorId())
                    .set(InspTaskGenerationLog::getUpdateTime, now));
        }
    }

    private void markLogSkipped(InspTaskGenerationLog existing, InspPlan plan, InspPlanObject planObject,
                                String generationKey, LocalDate date, String slot) {
        OperatorContext op = operator();
        LocalDateTime now = now();
        if (existing == null) {
            InspTaskGenerationLog log = new InspTaskGenerationLog();
            log.setBusinessDomain(plan.getBusinessDomain());
            log.setPlanId(plan.getId());
            log.setPlanObjectId(planObject == null ? null : planObject.getId());
            log.setGenerationKey(generationKey);
            log.setScheduledDate(date);
            log.setExecutionSlot(slot);
            log.setGenerationStatus(InspConstants.GENERATION_SKIPPED);
            log.setStartedAt(now);
            log.setFinishedAt(now);
            log.setRetryCount(0);
            log.setCreateBy(op.getOperatorId());
            log.setCreateTime(now);
            log.setUpdateBy(op.getOperatorId());
            log.setUpdateTime(now);
            generationLogMapper.insert(log);
        } else {
            generationLogMapper.update(null, Wrappers.<InspTaskGenerationLog>lambdaUpdate()
                    .eq(InspTaskGenerationLog::getId, existing.getId())
                    .set(InspTaskGenerationLog::getGenerationStatus, InspConstants.GENERATION_SKIPPED)
                    .set(InspTaskGenerationLog::getFinishedAt, now)
                    .set(InspTaskGenerationLog::getUpdateBy, op.getOperatorId())
                    .set(InspTaskGenerationLog::getUpdateTime, now));
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void recordSkipped(InspPlan plan, InspPlanObject planObject, String generationKey,
                              LocalDate date, String slot) {
        InspTaskGenerationLog log = generationLogMapper.selectOne(Wrappers.<InspTaskGenerationLog>lambdaQuery()
                .eq(InspTaskGenerationLog::getGenerationKey, generationKey).last("LIMIT 1"));
        if (log != null && (InspConstants.GENERATION_SUCCESS.equals(log.getGenerationStatus())
                || InspConstants.GENERATION_SKIPPED.equals(log.getGenerationStatus()))) {
            return;
        }
        markLogSkipped(log, plan, planObject, generationKey, date, slot);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void recordFailure(InspPlan plan, InspPlanObject planObject, String generationKey,
                              LocalDate date, String slot, String errorMessage) {
        OperatorContext op = operator();
        LocalDateTime now = now();
        String message = errorMessage == null ? "生成失败" : errorMessage;
        if (message.length() > 1000) message = message.substring(0, 1000);
        InspTaskGenerationLog log = generationLogMapper.selectOne(Wrappers.<InspTaskGenerationLog>lambdaQuery()
                .eq(InspTaskGenerationLog::getGenerationKey, generationKey).last("LIMIT 1"));
        if (log == null) {
            InspTaskGenerationLog row = new InspTaskGenerationLog();
            row.setBusinessDomain(plan.getBusinessDomain());
            row.setPlanId(plan.getId());
            row.setPlanObjectId(planObject == null ? null : planObject.getId());
            row.setGenerationKey(generationKey);
            row.setScheduledDate(date);
            row.setExecutionSlot(slot);
            row.setGenerationStatus(InspConstants.GENERATION_FAILED);
            row.setErrorMessage(message);
            row.setStartedAt(now);
            row.setFinishedAt(now);
            row.setRetryCount(1);
            row.setCreateBy(op.getOperatorId());
            row.setCreateTime(now);
            row.setUpdateBy(op.getOperatorId());
            row.setUpdateTime(now);
            generationLogMapper.insert(row);
        } else if (!InspConstants.GENERATION_SUCCESS.equals(log.getGenerationStatus())) {
            generationLogMapper.update(null, Wrappers.<InspTaskGenerationLog>lambdaUpdate()
                    .eq(InspTaskGenerationLog::getId, log.getId())
                    .set(InspTaskGenerationLog::getGenerationStatus, InspConstants.GENERATION_FAILED)
                    .set(InspTaskGenerationLog::getErrorMessage, message)
                    .set(InspTaskGenerationLog::getFinishedAt, now)
                    .set(InspTaskGenerationLog::getRetryCount,
                            (log.getRetryCount() == null ? 0 : log.getRetryCount()) + 1)
                    .set(InspTaskGenerationLog::getUpdateBy, op.getOperatorId())
                    .set(InspTaskGenerationLog::getUpdateTime, now));
        }
    }
}
