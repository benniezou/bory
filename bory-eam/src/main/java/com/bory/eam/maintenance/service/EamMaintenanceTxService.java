package com.bory.eam.maintenance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.maintenance.domain.*;
import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.service.InspLibraryService;
import com.bory.eam.maintenance.mapper.*;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** EAM 保养工单生成事务边界：唯一键幂等、任务/项目快照、计划设备到期推进。 */
@Service
public class EamMaintenanceTxService {

    private final EamMaintTaskMapper taskMapper;
    private final EamMaintenanceTaskItemMapper taskItemMapper;
    private final EamMaintenancePlanEquipmentMapper planEquipmentMapper;
    private final InspItemMapper itemMapper;
    private final InspTemplateMapper templateMapper;
    private final InspLibraryService libraryService;
    private final InspObjectPort objectPort;
    private final InspSupport support;
    private final BusinessNumberGenerator numberGenerator;

    public EamMaintenanceTxService(EamMaintTaskMapper taskMapper, EamMaintenanceTaskItemMapper taskItemMapper,
                                   EamMaintenancePlanEquipmentMapper planEquipmentMapper, InspItemMapper itemMapper,
                                   InspTemplateMapper templateMapper, InspLibraryService libraryService,
                                   InspObjectPort objectPort, InspSupport support,
                                   BusinessNumberGenerator numberGenerator) {
        this.taskMapper = taskMapper;
        this.taskItemMapper = taskItemMapper;
        this.planEquipmentMapper = planEquipmentMapper;
        this.itemMapper = itemMapper;
        this.templateMapper = templateMapper;
        this.libraryService = libraryService;
        this.objectPort = objectPort;
        this.support = support;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Long generateOne(EamMaintenancePlan plan, EamMaintenancePlanEquipment planEquipment,
                            EamMaintenanceStandard standard, List<EamMaintenanceStandardItem> standardItems,
                            String triggerSource, String triggerValueSnapshot, LocalDateTime plannedStartAt,
                            LocalDateTime plannedFinishAt, String generationKey, boolean advanceCalendarDue) {
        Long exists = taskMapper.selectCount(Wrappers.<EamMaintTask>lambdaQuery()
                .eq(EamMaintTask::getGenerationKey, generationKey));
        if (exists != null && exists > 0) return null;
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        InspObjectRow equipment = objectPort.requireObject(InspConstants.OBJECT_EQUIPMENT, planEquipment.getEquipmentId());
        EamMaintTask task = new EamMaintTask();
        task.setTaskCode(numberGenerator.next(InspConstants.NUMBER_MAINT_TASK, null));
        task.setPlanId(plan.getId());
        task.setPlanEquipmentId(planEquipment.getId());
        fillStandardAndEquipment(task, standard, equipment, planEquipment);
        task.setMaintenanceType(support.normalizeEnum(plan.getMaintenanceType(), InspConstants.MAINT_TYPES, "保养类型", standard.getMaintenanceType()));
        task.setTriggerSource(triggerSource);
        task.setTriggerValueSnapshot(support.normalizeJson(triggerValueSnapshot, "触发值快照"));
        task.setAssignedUserId(plan.getDefaultAssigneeId());
        task.setAssignedUserNameSnapshot(plan.getDefaultAssigneeId() == null ? null : "user-" + plan.getDefaultAssigneeId());
        task.setPlannedStartAt(plannedStartAt);
        task.setPlannedFinishAt(plannedFinishAt);
        task.setIsOverdue(0);
        task.setTaskStatus(InspConstants.TASK_PENDING);
        task.setRequireShutdown(Integer.valueOf(1).equals(plan.getRequireShutdown()) ? 1 : 0);
        task.setGenerationKey(generationKey);
        task.setTaskSnapshot(buildTaskSnapshot(plan, planEquipment, standard, triggerSource, triggerValueSnapshot));
        task.setCreateBy(op.getOperatorId());
        task.setCreateTime(now);
        task.setUpdateBy(op.getOperatorId());
        task.setUpdateTime(now);
        taskMapper.insert(task);
        insertTaskItems(task.getId(), standardItems, equipment, op, now);
        if (advanceCalendarDue && planEquipment.getId() != null) {
            LocalDateTime next = nextCalendarDue(plan, plannedStartAt);
            if (next != null) {
                planEquipmentMapper.update(null, Wrappers.<EamMaintenancePlanEquipment>lambdaUpdate()
                        .eq(EamMaintenancePlanEquipment::getId, planEquipment.getId())
                        .set(EamMaintenancePlanEquipment::getNextDueAt, next)
                        .set(EamMaintenancePlanEquipment::getUpdateBy, op.getOperatorId())
                        .set(EamMaintenancePlanEquipment::getUpdateTime, now));
            }
        }
        return task.getId();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Long persistManualTask(EamMaintenancePlan plan, EamMaintenancePlanEquipment planEquipment,
                                  EamMaintenanceStandard standard, List<EamMaintenanceStandardItem> standardItems,
                                  Long equipmentId, String maintenanceType, String triggerSource,
                                  String triggerValueSnapshot, Long assignedUserId, String assignedUserName,
                                  LocalDateTime plannedStartAt, LocalDateTime plannedFinishAt,
                                  Integer requireShutdown, String generationKey, String remark) {
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        Long dup = taskMapper.selectCount(Wrappers.<EamMaintTask>lambdaQuery()
                .eq(EamMaintTask::getGenerationKey, generationKey));
        if (dup != null && dup > 0) throw new ServiceException("保养工单幂等键已存在");
        InspObjectRow equipment = objectPort.requireObject(InspConstants.OBJECT_EQUIPMENT, equipmentId);
        EamMaintTask task = new EamMaintTask();
        task.setTaskCode(numberGenerator.next(InspConstants.NUMBER_MAINT_TASK, null));
        task.setPlanId(plan == null ? null : plan.getId());
        task.setPlanEquipmentId(planEquipment == null ? null : planEquipment.getId());
        fillStandardAndEquipment(task, standard, equipment, planEquipment);
        task.setMaintenanceType(maintenanceType);
        task.setTriggerSource(triggerSource);
        task.setTriggerValueSnapshot(support.normalizeJson(triggerValueSnapshot, "触发值快照"));
        task.setAssignedUserId(assignedUserId);
        task.setAssignedUserNameSnapshot(support.text(assignedUserName, "执行人姓名", 100));
        task.setPlannedStartAt(plannedStartAt);
        task.setPlannedFinishAt(plannedFinishAt);
        task.setIsOverdue(0);
        task.setTaskStatus(InspConstants.TASK_PENDING);
        task.setRequireShutdown(Integer.valueOf(1).equals(requireShutdown) ? 1 : 0);
        task.setGenerationKey(generationKey);
        task.setTaskSnapshot(buildTaskSnapshot(plan, planEquipment, standard, triggerSource, triggerValueSnapshot));
        if (StringUtils.hasText(remark) && task.getTaskSnapshot() != null) {
            task.setTaskSnapshot(task.getTaskSnapshot().substring(0, task.getTaskSnapshot().length() - 1)
                    + ",\"remark\":" + support.toJson(support.text(remark, "备注", 500)) + "}");
        }
        task.setCreateBy(op.getOperatorId());
        task.setCreateTime(now);
        task.setUpdateBy(op.getOperatorId());
        task.setUpdateTime(now);
        taskMapper.insert(task);
        insertTaskItems(task.getId(), standardItems, equipment, op, now);
        return task.getId();
    }

    private void fillStandardAndEquipment(EamMaintTask task, EamMaintenanceStandard standard,
                                          InspObjectRow equipment, EamMaintenancePlanEquipment planEquipment) {
        task.setStandardId(standard.getId());
        task.setStandardVersion(standard.getStandardVersion() == null ? 1 : standard.getStandardVersion());
        task.setTemplateId(standard.getTemplateId());
        if (standard.getTemplateId() != null) {
            InspTemplate template = templateMapper.selectById(standard.getTemplateId());
            if (template != null) task.setTemplateVersionNo(template.getVersionNo());
        }
        task.setEquipmentId(equipment.getId());
        task.setEquipmentCodeSnapshot(support.firstNonBlank(equipment.getCode(), "EQ-" + equipment.getId()));
        task.setEquipmentNameSnapshot(support.firstNonBlank(equipment.getName(), "设备-" + equipment.getId()));
        task.setEquipmentLocationId(planEquipment != null && planEquipment.getLocationId() != null
                ? planEquipment.getLocationId() : equipment.getLocationId());
        task.setEquipmentSnapshot(support.toJson(objectPort.snapshot(InspConstants.OBJECT_EQUIPMENT, equipment.getId())));
    }

    private String buildTaskSnapshot(EamMaintenancePlan plan, EamMaintenancePlanEquipment planEquipment,
                                     EamMaintenanceStandard standard, String triggerSource, String triggerValueSnapshot) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("planId", plan == null || plan.getId() == null ? null : String.valueOf(plan.getId()));
        map.put("planCode", plan == null ? null : plan.getPlanCode());
        map.put("planEquipmentId", planEquipment == null || planEquipment.getId() == null ? null : String.valueOf(planEquipment.getId()));
        map.put("standardId", String.valueOf(standard.getId()));
        map.put("standardCode", standard.getStandardCode());
        map.put("standardName", standard.getStandardName());
        map.put("standardVersion", standard.getStandardVersion());
        map.put("triggerSource", triggerSource);
        map.put("triggerValueSnapshot", triggerValueSnapshot);
        map.put("generatedAt", LocalDateTime.now().toString());
        return support.toJson(map);
    }

    private void insertTaskItems(Long taskId, List<EamMaintenanceStandardItem> standardItems, InspObjectRow equipment,
                                 OperatorContext op, LocalDateTime now) {
        for (EamMaintenanceStandardItem si : standardItems) {
            InspItem item = itemMapper.selectById(si.getItemId());
            if (item == null) throw new ServiceException("保养标准引用的共享项目不存在: " + si.getItemId());
            EamMaintenanceTaskItem ti = new EamMaintenanceTaskItem();
            ti.setMaintenanceTaskId(taskId);
            ti.setStandardItemId(si.getId());
            ti.setItemId(item.getId());
            ti.setItemCodeSnapshot(item.getItemCode());
            ti.setItemNameSnapshot(item.getItemName());
            ti.setItemVersionNo(si.getItemVersionNo() == null ? item.getVersionNo() : si.getItemVersionNo());
            ti.setDataTypeSnapshot(item.getDataType());
            ti.setDataSourceSnapshot(item.getDataSource());
            ti.setCollectionStrategySnapshot(item.getCollectionStrategy());
            ti.setFieldConfigSnapshot(item.getFieldConfig());
            ti.setRuleSnapshot(libraryService.buildRuleSnapshot(item.getId()));
            ti.setOperationType(si.getOperationType());
            ti.setOperationDescriptionSnapshot(si.getOperationDescription());
            ti.setAcceptanceCriteriaSnapshot(si.getAcceptanceCriteria());
            ti.setIsRequired(si.getIsRequired() == null ? 1 : si.getIsRequired());
            ti.setRequirePhoto(si.getRequirePhoto() == null ? 0 : si.getRequirePhoto());
            ti.setItemStatus(InspConstants.ITEM_PENDING);
            ti.setSortNo(si.getSortNo() == null ? 0 : si.getSortNo());
            ti.setVersion(0);
            ti.setCreateBy(op.getOperatorId());
            ti.setCreateTime(now);
            ti.setUpdateBy(op.getOperatorId());
            ti.setUpdateTime(now);
            taskItemMapper.insert(ti);
        }
    }

    public static LocalDateTime nextCalendarDue(EamMaintenancePlan plan, LocalDateTime base) {
        if (plan == null || plan.getCalendarIntervalValue() == null || plan.getCalendarIntervalValue() <= 0) return null;
        int v = plan.getCalendarIntervalValue();
        String unit = plan.getCalendarIntervalUnit() == null ? "DAY" : plan.getCalendarIntervalUnit();
        LocalDateTime next = switch (unit) {
            case "WEEK" -> base.plusWeeks(v);
            case "MONTH" -> base.plusMonths(v);
            default -> base.plusDays(v);
        };
        if (plan.getEndDate() != null && next.toLocalDate().isAfter(plan.getEndDate())) return null;
        return next;
    }
}
