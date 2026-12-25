package com.bory.eam.maintenance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.maintenance.domain.*;
import com.bory.eam.maintenance.dto.EamTaskCompleteRequest;
import com.bory.eam.maintenance.dto.EamTaskManualRequest;
import com.bory.eam.inspection.dto.InspActionRequest;
import com.bory.eam.inspection.dto.InspRuleInput;
import com.bory.eam.inspection.dto.InspRuleOutcome;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.service.InspLibraryService;
import com.bory.eam.inspection.service.InspRectificationService;
import com.bory.eam.maintenance.mapper.*;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspRuleEvaluator;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/** EAM 设备保养统一引擎：标准、计划、工单执行、工时物料核算、记录履历与后续整改。 */
@Service
public class EamMaintenanceService {

    private static final Set<String> STANDARD_STATUSES = Set.of("DRAFT", "ACTIVE", "INACTIVE");
    private static final Set<String> PLAN_STATUSES = Set.of(InspConstants.PLAN_DRAFT, InspConstants.PLAN_ACTIVE,
            InspConstants.PLAN_SUSPENDED, InspConstants.PLAN_CLOSED);
    private static final Set<String> ISSUE_STATUSES = Set.of("PENDING", "ISSUED", "RETURNED");
    private static final Set<String> LABOR_ROLES = Set.of("EXECUTOR", "ASSISTANT", "SUPERVISOR");
    private static final Set<String> FILE_ROLES = Set.of(InspConstants.FILE_BEFORE, InspConstants.FILE_AFTER, InspConstants.FILE_OTHER);

    private final EamMaintenanceStandardMapper standardMapper;
    private final EamMaintenanceStandardItemMapper standardItemMapper;
    private final EamMaintenancePlanMapper planMapper;
    private final EamMaintenancePlanEquipmentMapper planEquipmentMapper;
    private final EamMaintTaskMapper taskMapper;
    private final EamMaintenanceTaskItemMapper taskItemMapper;
    private final EamMaintenanceMaterialMapper materialMapper;
    private final EamMaintenanceLaborMapper laborMapper;
    private final EamMaintenanceRecordMapper recordMapper;
    private final EamMaintenanceHistoryMapper historyMapper;
    private final EamMaintenanceFileMapper fileMapper;
    private final InspItemMapper itemMapper;
    private final InspTemplateMapper templateMapper;
    private final InspTaskMapper inspTaskMapper;
    private final InspLibraryService libraryService;
    private final InspRectificationService rectificationService;
    private final EamMaintenanceTxService txService;
    private final InspObjectPort objectPort;
    private final InspRuleEvaluator ruleEvaluator;
    private final InspSupport support;
    private final BusinessNumberGenerator numberGenerator;

    public EamMaintenanceService(EamMaintenanceStandardMapper standardMapper,
                                 EamMaintenanceStandardItemMapper standardItemMapper,
                                 EamMaintenancePlanMapper planMapper,
                                 EamMaintenancePlanEquipmentMapper planEquipmentMapper,
                                 EamMaintTaskMapper taskMapper,
                                 EamMaintenanceTaskItemMapper taskItemMapper,
                                 EamMaintenanceMaterialMapper materialMapper,
                                 EamMaintenanceLaborMapper laborMapper,
                                 EamMaintenanceRecordMapper recordMapper,
                                 EamMaintenanceHistoryMapper historyMapper,
                                 EamMaintenanceFileMapper fileMapper,
                                 InspItemMapper itemMapper, InspTemplateMapper templateMapper,
                                 InspTaskMapper inspTaskMapper, InspLibraryService libraryService,
                                 InspRectificationService rectificationService,
                                 EamMaintenanceTxService txService, InspObjectPort objectPort,
                                 InspRuleEvaluator ruleEvaluator, InspSupport support,
                                 BusinessNumberGenerator numberGenerator) {
        this.standardMapper = standardMapper;
        this.standardItemMapper = standardItemMapper;
        this.planMapper = planMapper;
        this.planEquipmentMapper = planEquipmentMapper;
        this.taskMapper = taskMapper;
        this.taskItemMapper = taskItemMapper;
        this.materialMapper = materialMapper;
        this.laborMapper = laborMapper;
        this.recordMapper = recordMapper;
        this.historyMapper = historyMapper;
        this.fileMapper = fileMapper;
        this.itemMapper = itemMapper;
        this.templateMapper = templateMapper;
        this.inspTaskMapper = inspTaskMapper;
        this.libraryService = libraryService;
        this.rectificationService = rectificationService;
        this.txService = txService;
        this.objectPort = objectPort;
        this.ruleEvaluator = ruleEvaluator;
        this.support = support;
        this.numberGenerator = numberGenerator;
    }

    // ==================== 保养标准 ====================

    public IPage<EamMaintenanceStandard> pageStandards(Integer pageNum, Integer pageSize, String status,
                                                       String maintenanceType, String keyword) {
        return standardMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<EamMaintenanceStandard>lambdaQuery()
                        .eq(StringUtils.hasText(status), EamMaintenanceStandard::getStatus, support.upper(status))
                        .eq(StringUtils.hasText(maintenanceType), EamMaintenanceStandard::getMaintenanceType, support.upper(maintenanceType))
                        .and(StringUtils.hasText(keyword), w -> w.like(EamMaintenanceStandard::getStandardCode, keyword)
                                .or().like(EamMaintenanceStandard::getStandardName, keyword))
                        .orderByDesc(EamMaintenanceStandard::getId));
    }

    public EamMaintenanceStandard requireStandard(Long id) {
        EamMaintenanceStandard s = id == null ? null : standardMapper.selectById(id);
        if (s == null) throw new ServiceException("保养标准不存在");
        return s;
    }

    public Map<String, Object> standardDetail(Long id) {
        EamMaintenanceStandard standard = requireStandard(id);
        List<EamMaintenanceStandardItem> items = standardItemMapper.selectList(
                Wrappers.<EamMaintenanceStandardItem>lambdaQuery()
                        .eq(EamMaintenanceStandardItem::getStandardId, id)
                        .orderByAsc(EamMaintenanceStandardItem::getSortNo).orderByAsc(EamMaintenanceStandardItem::getId));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("standard", standard);
        map.put("items", items);
        return map;
    }

    @Transactional(rollbackFor = Exception.class)
    public EamMaintenanceStandard createStandard(EamMaintenanceStandard input) {
        if (input == null) throw new ServiceException("请求体不能为空");
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        String code = support.text(input.getStandardCode(), "保养标准编码", 64);
        if (code == null) code = numberGenerator.next(InspConstants.NUMBER_MAINT_STANDARD, null);
        if (standardMapper.selectCount(Wrappers.<EamMaintenanceStandard>lambdaQuery()
                .eq(EamMaintenanceStandard::getStandardCode, code)) > 0) {
            throw new ServiceException("保养标准编码已存在");
        }
        EamMaintenanceStandard s = new EamMaintenanceStandard();
        s.setStandardCode(code);
        s.setStandardName(support.requireText(input.getStandardName(), "保养标准名称", 200));
        validateStandardTemplate(input.getTemplateId());
        s.setTemplateId(input.getTemplateId());
        s.setEquipmentCategoryId(input.getEquipmentCategoryId());
        s.setEquipmentModel(support.text(input.getEquipmentModel(), "设备型号", 128));
        s.setMaintenanceType(support.normalizeEnum(input.getMaintenanceType(), InspConstants.MAINT_TYPES, "保养类型", InspConstants.MAINT_TYPE_ROUTINE));
        s.setStandardVersion(input.getStandardVersion() == null ? 1 : ValueFormats.requirePositive(BigDecimal.valueOf(input.getStandardVersion()), "标准版本").intValue());
        s.setEstimatedMinutes(input.getEstimatedMinutes() == null ? 60 : nonNegative(input.getEstimatedMinutes(), "预计工时"));
        s.setSafetyRequirement(support.text(input.getSafetyRequirement(), "安全要求", 2000));
        s.setToolRequirement(support.normalizeJson(input.getToolRequirement(), "工具要求"));
        s.setMaterialRequirement(support.normalizeJson(input.getMaterialRequirement(), "物料要求"));
        s.setStatus(support.normalizeEnum(input.getStatus(), STANDARD_STATUSES, "标准状态", "DRAFT"));
        validateDateRange(input.getEffectiveFrom(), input.getEffectiveTo());
        s.setEffectiveFrom(input.getEffectiveFrom());
        s.setEffectiveTo(input.getEffectiveTo());
        s.setRemark(support.text(input.getRemark(), "备注", 500));
        s.setCreateBy(op.getOperatorId());
        s.setCreateTime(now);
        s.setUpdateBy(op.getOperatorId());
        s.setUpdateTime(now);
        standardMapper.insert(s);
        return s;
    }

    @Transactional(rollbackFor = Exception.class)
    public EamMaintenanceStandard updateStandard(Long id, EamMaintenanceStandard input) {
        EamMaintenanceStandard existing = requireStandard(id);
        if (input == null) throw new ServiceException("请求体不能为空");
        String status = support.normalizeEnum(input.getStatus(), STANDARD_STATUSES, "标准状态", existing.getStatus());
        if ("ACTIVE".equals(existing.getStatus()) && !"ACTIVE".equals(status)) {
            Long used = planMapper.selectCount(Wrappers.<EamMaintenancePlan>lambdaQuery()
                    .eq(EamMaintenancePlan::getStandardId, id)
                    .in(EamMaintenancePlan::getStatus, List.of("ACTIVE", "SUSPENDED")));
            if (used != null && used > 0) throw new ServiceException("保养标准被启用或暂停中的计划引用，不能停用");
        }
        validateStandardTemplate(input.getTemplateId());
        validateDateRange(input.getEffectiveFrom(), input.getEffectiveTo());
        OperatorContext op = OperatorContext.current();
        existing.setStandardName(support.requireText(input.getStandardName(), "保养标准名称", 200));
        existing.setTemplateId(input.getTemplateId());
        existing.setEquipmentCategoryId(input.getEquipmentCategoryId());
        existing.setEquipmentModel(support.text(input.getEquipmentModel(), "设备型号", 128));
        existing.setMaintenanceType(support.normalizeEnum(input.getMaintenanceType(), InspConstants.MAINT_TYPES, "保养类型", existing.getMaintenanceType()));
        existing.setEstimatedMinutes(input.getEstimatedMinutes() == null ? existing.getEstimatedMinutes() : nonNegative(input.getEstimatedMinutes(), "预计工时"));
        existing.setSafetyRequirement(support.text(input.getSafetyRequirement(), "安全要求", 2000));
        existing.setToolRequirement(support.normalizeJson(input.getToolRequirement(), "工具要求"));
        existing.setMaterialRequirement(support.normalizeJson(input.getMaterialRequirement(), "物料要求"));
        existing.setStatus(status);
        existing.setEffectiveFrom(input.getEffectiveFrom());
        existing.setEffectiveTo(input.getEffectiveTo());
        existing.setRemark(support.text(input.getRemark(), "备注", 500));
        existing.setUpdateBy(op.getOperatorId());
        existing.setUpdateTime(LocalDateTime.now());
        standardMapper.updateById(existing);
        return existing;
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceStandardItems(Long standardId, List<EamMaintenanceStandardItem> inputs) {
        EamMaintenanceStandard standard = requireStandard(standardId);
        if ("ACTIVE".equals(standard.getStatus())) throw new ServiceException("启用中的保养标准不可修改项目");
        if (inputs == null) inputs = List.of();
        Set<Long> seen = new HashSet<>();
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        standardItemMapper.delete(Wrappers.<EamMaintenanceStandardItem>lambdaQuery()
                .eq(EamMaintenanceStandardItem::getStandardId, standardId));
        int idx = 0;
        for (EamMaintenanceStandardItem in : inputs) {
            if (in == null) continue;
            Long itemId = ValueFormats.requireId(in.getItemId(), "共享项目ID");
            if (!seen.add(itemId)) throw new ServiceException("保养标准项目重复: " + itemId);
            InspItem item = itemMapper.selectById(itemId);
            if (item == null) throw new ServiceException("共享项目不存在: " + itemId);
            String operationType = support.requireEnum(in.getOperationType(), InspConstants.OPERATION_TYPE_SET, "作业类型");
            EamMaintenanceStandardItem si = new EamMaintenanceStandardItem();
            si.setStandardId(standardId);
            si.setItemId(itemId);
            si.setItemVersionNo(item.getVersionNo() == null ? 1 : item.getVersionNo());
            si.setOperationType(operationType);
            si.setOperationDescription(support.text(in.getOperationDescription(), "作业说明", 2000));
            si.setAcceptanceCriteria(support.text(in.getAcceptanceCriteria(), "验收标准", 1000));
            si.setEstimatedMinutes(in.getEstimatedMinutes() == null ? 0 : nonNegative(in.getEstimatedMinutes(), "项目预计工时"));
            si.setIsRequired(support.flag(in.getIsRequired(), 0, "是否必做"));
            si.setRequirePhoto(support.flag(in.getRequirePhoto(), 0, "是否要求照片"));
            si.setSafetyNotice(support.text(in.getSafetyNotice(), "安全提示", 500));
            si.setSortNo(in.getSortNo() == null ? idx : in.getSortNo());
            si.setItemOverride(support.normalizeJson(in.getItemOverride(), "项目覆盖配置"));
            si.setCreateBy(op.getOperatorId());
            si.setCreateTime(now);
            si.setUpdateBy(op.getOperatorId());
            si.setUpdateTime(now);
            standardItemMapper.insert(si);
            idx++;
        }
    }

    // ==================== 保养计划 ====================

    public IPage<EamMaintenancePlan> pagePlans(Integer pageNum, Integer pageSize, String status, String keyword) {
        return planMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<EamMaintenancePlan>lambdaQuery()
                        .eq(StringUtils.hasText(status), EamMaintenancePlan::getStatus, support.upper(status))
                        .and(StringUtils.hasText(keyword), w -> w.like(EamMaintenancePlan::getPlanCode, keyword)
                                .or().like(EamMaintenancePlan::getPlanName, keyword))
                        .orderByDesc(EamMaintenancePlan::getId));
    }

    public EamMaintenancePlan requirePlan(Long id) {
        EamMaintenancePlan p = id == null ? null : planMapper.selectById(id);
        if (p == null) throw new ServiceException("保养计划不存在");
        return p;
    }

    public Map<String, Object> planDetail(Long id) {
        EamMaintenancePlan plan = requirePlan(id);
        List<EamMaintenancePlanEquipment> equipments = planEquipmentMapper.selectList(
                Wrappers.<EamMaintenancePlanEquipment>lambdaQuery()
                        .eq(EamMaintenancePlanEquipment::getPlanId, id)
                        .orderByAsc(EamMaintenancePlanEquipment::getId));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("plan", plan);
        map.put("equipments", equipments);
        return map;
    }

    @Transactional(rollbackFor = Exception.class)
    public EamMaintenancePlan createPlan(EamMaintenancePlan input) {
        if (input == null) throw new ServiceException("请求体不能为空");
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        String code = support.text(input.getPlanCode(), "保养计划编号", 64);
        if (code == null) code = numberGenerator.next(InspConstants.NUMBER_MAINT_PLAN, null);
        if (planMapper.selectCount(Wrappers.<EamMaintenancePlan>lambdaQuery()
                .eq(EamMaintenancePlan::getPlanCode, code)) > 0) {
            throw new ServiceException("保养计划编号已存在");
        }
        EamMaintenancePlan p = new EamMaintenancePlan();
        p.setPlanCode(code);
        p.setPlanName(support.requireText(input.getPlanName(), "保养计划名称", 200));
        EamMaintenanceStandard standard = requireStandard(ValueFormats.requireId(input.getStandardId(), "保养标准ID"));
        p.setStandardId(standard.getId());
        p.setMaintenanceType(support.normalizeEnum(input.getMaintenanceType(), InspConstants.MAINT_TYPES, "保养类型", standard.getMaintenanceType()));
        applyPlanRules(p, input);
        p.setDefaultAssigneeId(input.getDefaultAssigneeId());
        p.setRequireShutdown(support.flag(input.getRequireShutdown(), 0, "是否要求停机"));
        p.setGenerationEnabled(support.flag(input.getGenerationEnabled(), 1, "是否自动生成任务"));
        p.setStatus(support.normalizeEnum(input.getStatus(), PLAN_STATUSES, "计划状态", InspConstants.PLAN_DRAFT));
        p.setRemark(support.text(input.getRemark(), "备注", 500));
        p.setCreateBy(op.getOperatorId());
        p.setCreateTime(now);
        p.setUpdateBy(op.getOperatorId());
        p.setUpdateTime(now);
        planMapper.insert(p);
        return p;
    }

    @Transactional(rollbackFor = Exception.class)
    public EamMaintenancePlan updatePlan(Long id, EamMaintenancePlan input) {
        EamMaintenancePlan existing = requirePlan(id);
        if (InspConstants.PLAN_CLOSED.equals(existing.getStatus())) throw new ServiceException("已关闭的保养计划不可修改");
        if (input == null) throw new ServiceException("请求体不能为空");
        EamMaintenanceStandard standard = input.getStandardId() != null ? requireStandard(input.getStandardId())
                : requireStandard(existing.getStandardId());
        if (!standard.getId().equals(existing.getStandardId()) && InspConstants.PLAN_ACTIVE.equals(existing.getStatus())) {
            throw new ServiceException("启用中的计划不可更换保养标准");
        }
        existing.setPlanName(support.requireText(input.getPlanName(), "保养计划名称", 200));
        existing.setStandardId(standard.getId());
        existing.setMaintenanceType(support.normalizeEnum(input.getMaintenanceType(), InspConstants.MAINT_TYPES, "保养类型", existing.getMaintenanceType()));
        applyPlanRules(existing, input);
        existing.setDefaultAssigneeId(input.getDefaultAssigneeId());
        existing.setRequireShutdown(support.flag(input.getRequireShutdown(), 0, "是否要求停机"));
        existing.setGenerationEnabled(support.flag(input.getGenerationEnabled(), 1, "是否自动生成任务"));
        existing.setRemark(support.text(input.getRemark(), "备注", 500));
        existing.setUpdateBy(OperatorContext.current().getOperatorId());
        existing.setUpdateTime(LocalDateTime.now());
        planMapper.updateById(existing);
        return existing;
    }

    private void applyPlanRules(EamMaintenancePlan p, EamMaintenancePlan input) {
        String mode = support.requireEnum(input.getTriggerMode(), InspConstants.TRIGGER_MODES, "触发方式");
        p.setTriggerMode(mode);
        Integer calVal = input.getCalendarIntervalValue();
        if ("CALENDAR".equals(mode) || "COMBINED".equals(mode)) {
            if (calVal == null || calVal <= 0) throw new ServiceException("日历间隔值必须大于0");
        }
        p.setCalendarIntervalValue(calVal);
        p.setCalendarIntervalUnit(calVal == null ? support.text(input.getCalendarIntervalUnit(), "日历间隔单位", 16)
                : support.normalizeEnum(input.getCalendarIntervalUnit(), Set.of("DAY", "WEEK", "MONTH"), "日历间隔单位", "DAY"));
        if ("RUN_HOURS".equals(mode) || "COMBINED".equals(mode)) {
            if (input.getRunHoursInterval() == null || input.getRunHoursInterval().signum() <= 0) {
                throw new ServiceException("运行小时间隔必须大于0");
            }
        }
        p.setRunHoursInterval(input.getRunHoursInterval() == null ? null : ValueFormats.requirePositive(input.getRunHoursInterval(), "运行小时间隔"));
        if ("PRODUCTION_QTY".equals(mode) || "COMBINED".equals(mode)) {
            if (input.getProductionQtyInterval() == null || input.getProductionQtyInterval().signum() <= 0) {
                throw new ServiceException("产量间隔必须大于0");
            }
        }
        p.setProductionQtyInterval(input.getProductionQtyInterval() == null ? null : ValueFormats.requirePositive(input.getProductionQtyInterval(), "产量间隔"));
        p.setCombinedPolicy("COMBINED".equals(mode)
                ? support.normalizeEnum(input.getCombinedPolicy(), Set.of("ANY", "ALL"), "组合策略", "ANY") : null);
        int lead = input.getLeadTimeHours() == null ? 0 : nonNegative(input.getLeadTimeHours(), "提前生成小时数");
        p.setLeadTimeHours(lead);
        LocalDate start = input.getStartDate();
        if (start == null) throw new ServiceException("计划开始日期不能为空");
        if (input.getEndDate() != null && input.getEndDate().isBefore(start)) throw new ServiceException("结束日期不能早于开始日期");
        p.setStartDate(start);
        p.setEndDate(input.getEndDate());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changePlanStatus(Long id, String targetStatus, String reason) {
        EamMaintenancePlan plan = requirePlan(id);
        String from = plan.getStatus();
        String target = support.requireEnum(targetStatus, PLAN_STATUSES, "目标状态");
        boolean allowed = ("DRAFT".equals(from) && ("ACTIVE".equals(target) || "CLOSED".equals(target)))
                || ("ACTIVE".equals(from) && ("SUSPENDED".equals(target) || "CLOSED".equals(target)))
                || ("SUSPENDED".equals(from) && ("ACTIVE".equals(target) || "CLOSED".equals(target)));
        if (!allowed) throw new ServiceException("计划状态不允许从 " + from + " 变更为 " + target);
        if ("ACTIVE".equals(target)) {
            EamMaintenanceStandard standard = requireStandard(plan.getStandardId());
            if (!"ACTIVE".equals(standard.getStatus())) throw new ServiceException("保养标准未启用，不能启用计划");
            Long eqCount = planEquipmentMapper.selectCount(Wrappers.<EamMaintenancePlanEquipment>lambdaQuery()
                    .eq(EamMaintenancePlanEquipment::getPlanId, id).eq(EamMaintenancePlanEquipment::getEnabled, 1));
            if (eqCount == null || eqCount == 0) throw new ServiceException("计划至少需要一台启用的设备");
        }
        OperatorContext op = OperatorContext.current();
        int rows = planMapper.update(null, Wrappers.<EamMaintenancePlan>lambdaUpdate()
                .eq(EamMaintenancePlan::getId, id).eq(EamMaintenancePlan::getStatus, from)
                .set(EamMaintenancePlan::getStatus, target)
                .set(EamMaintenancePlan::getUpdateBy, op.getOperatorId())
                .set(EamMaintenancePlan::getUpdateTime, LocalDateTime.now()));
        if (rows == 0) throw new ServiceException("计划状态已变化，请刷新后重试");
    }

    @Transactional(rollbackFor = Exception.class)
    public void replacePlanEquipments(Long planId, List<EamMaintenancePlanEquipment> inputs) {
        EamMaintenancePlan plan = requirePlan(planId);
        if (InspConstants.PLAN_ACTIVE.equals(plan.getStatus()) || InspConstants.PLAN_CLOSED.equals(plan.getStatus())) {
            throw new ServiceException("启用中或已关闭的计划不可修改设备");
        }
        if (inputs == null) inputs = List.of();
        Set<Long> seen = new HashSet<>();
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        List<EamMaintenancePlanEquipment> existing = planEquipmentMapper.selectList(
                Wrappers.<EamMaintenancePlanEquipment>lambdaQuery().eq(EamMaintenancePlanEquipment::getPlanId, planId));
        Map<Long, EamMaintenancePlanEquipment> existingByEquip = new HashMap<>();
        for (EamMaintenancePlanEquipment e : existing) existingByEquip.put(e.getEquipmentId(), e);
        planEquipmentMapper.delete(Wrappers.<EamMaintenancePlanEquipment>lambdaQuery()
                .eq(EamMaintenancePlanEquipment::getPlanId, planId));
        for (EamMaintenancePlanEquipment in : inputs) {
            if (in == null) continue;
            Long equipmentId = ValueFormats.requireId(in.getEquipmentId(), "设备ID");
            if (!seen.add(equipmentId)) throw new ServiceException("计划设备重复: " + equipmentId);
            var row = objectPort.requireObject(InspConstants.OBJECT_EQUIPMENT, equipmentId);
            EamMaintenancePlanEquipment old = existingByEquip.get(equipmentId);
            EamMaintenancePlanEquipment pe = new EamMaintenancePlanEquipment();
            pe.setPlanId(planId);
            pe.setEquipmentId(equipmentId);
            pe.setEquipmentCodeSnapshot(support.firstNonBlank(row.getCode(), "EQ-" + equipmentId));
            pe.setEquipmentNameSnapshot(support.firstNonBlank(row.getName(), "设备-" + equipmentId));
            pe.setLocationId(in.getLocationId() != null ? in.getLocationId() : row.getLocationId());
            pe.setLastMaintenanceAt(in.getLastMaintenanceAt());
            pe.setLastMaintenanceRunHours(in.getLastMaintenanceRunHours());
            pe.setLastMaintenanceProductionQty(in.getLastMaintenanceProductionQty());
            LocalDateTime defaultDue = LocalDateTime.of(plan.getStartDate(), LocalTime.of(9, 0));
            pe.setNextDueAt(in.getNextDueAt() != null ? in.getNextDueAt()
                    : old != null && old.getNextDueAt() != null ? old.getNextDueAt()
                    : ("CALENDAR".equals(plan.getTriggerMode()) || "COMBINED".equals(plan.getTriggerMode()) ? defaultDue : null));
            pe.setNextDueRunHours(in.getNextDueRunHours());
            pe.setNextDueProductionQty(in.getNextDueProductionQty());
            pe.setEnabled(support.flag(in.getEnabled(), 1, "是否启用"));
            pe.setCreateBy(op.getOperatorId());
            pe.setCreateTime(now);
            pe.setUpdateBy(op.getOperatorId());
            pe.setUpdateTime(now);
            planEquipmentMapper.insert(pe);
        }
    }

    // ==================== 计划任务生成 ====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> generatePlanTasks(Long planId, LocalDate date) {
        EamMaintenancePlan plan = requirePlan(planId);
        if (!InspConstants.PLAN_ACTIVE.equals(plan.getStatus())) throw new ServiceException("仅启用中的计划可以生成任务");
        if (!Integer.valueOf(1).equals(plan.getGenerationEnabled())) throw new ServiceException("计划未开启自动生成任务");
        LocalDate day = date == null ? LocalDate.now() : date;
        if (day.isBefore(plan.getStartDate())) throw new ServiceException("生成日期早于计划开始日期");
        if (plan.getEndDate() != null && day.isAfter(plan.getEndDate())) throw new ServiceException("生成日期晚于计划结束日期");
        EamMaintenanceStandard standard = requireStandard(plan.getStandardId());
        List<EamMaintenanceStandardItem> standardItems = loadStandardItems(standard.getId());
        if (standardItems.isEmpty()) throw new ServiceException("保养标准未配置项目");
        List<EamMaintenancePlanEquipment> equipments = planEquipmentMapper.selectList(
                Wrappers.<EamMaintenancePlanEquipment>lambdaQuery()
                        .eq(EamMaintenancePlanEquipment::getPlanId, planId)
                        .eq(EamMaintenancePlanEquipment::getEnabled, 1)
                        .orderByAsc(EamMaintenancePlanEquipment::getId));
        int success = 0, skipped = 0, failed = 0;
        List<String> errors = new ArrayList<>();
        int leadHours = plan.getLeadTimeHours() == null ? 0 : plan.getLeadTimeHours();
        LocalDateTime threshold = LocalDateTime.of(day, LocalTime.of(23, 59, 59)).plusHours(leadHours);
        for (EamMaintenancePlanEquipment pe : equipments) {
            try {
                LocalDateTime plannedStartAt = null;
                String triggerSource = null;
                boolean advanceCalendar = false;
                if ("MANUAL".equals(plan.getTriggerMode())) {
                    plannedStartAt = LocalDateTime.of(day, LocalTime.of(9, 0));
                    triggerSource = InspConstants.TRIGGER_MANUAL;
                } else if ("CALENDAR".equals(plan.getTriggerMode())) {
                    LocalDateTime due = pe.getNextDueAt() != null ? pe.getNextDueAt()
                            : LocalDateTime.of(plan.getStartDate(), LocalTime.of(9, 0));
                    if (!due.isAfter(threshold)) {
                        plannedStartAt = due;
                        triggerSource = InspConstants.TRIGGER_CALENDAR;
                        advanceCalendar = true;
                    }
                } else if ("COMBINED".equals(plan.getTriggerMode())) {
                    LocalDateTime due = pe.getNextDueAt();
                    boolean calDue = due != null && !due.isAfter(threshold);
                    boolean runDue = pe.getNextDueRunHours() != null;
                    boolean qtyDue = pe.getNextDueProductionQty() != null;
                    boolean dueHit = "ALL".equals(plan.getCombinedPolicy())
                            ? (pe.getNextDueAt() != null || plan.getCalendarIntervalValue() == null) && runDue && qtyDue
                            : (calDue || runDue || qtyDue);
                    if (dueHit) {
                        plannedStartAt = due != null ? due : LocalDateTime.of(day, LocalTime.of(9, 0));
                        triggerSource = calDue ? InspConstants.TRIGGER_CALENDAR
                                : runDue ? InspConstants.TRIGGER_RUN_HOURS : InspConstants.TRIGGER_PRODUCTION_QTY;
                        advanceCalendar = calDue && "ANY".equals(plan.getCombinedPolicy());
                    }
                } else if ("RUN_HOURS".equals(plan.getTriggerMode())) {
                    if (pe.getNextDueRunHours() != null) {
                        plannedStartAt = LocalDateTime.of(day, LocalTime.of(9, 0));
                        triggerSource = InspConstants.TRIGGER_RUN_HOURS;
                    }
                } else if ("PRODUCTION_QTY".equals(plan.getTriggerMode())) {
                    if (pe.getNextDueProductionQty() != null) {
                        plannedStartAt = LocalDateTime.of(day, LocalTime.of(9, 0));
                        triggerSource = InspConstants.TRIGGER_PRODUCTION_QTY;
                    }
                }
                if (plannedStartAt == null) { skipped++; continue; }
                int est = standard.getEstimatedMinutes() == null ? 60 : standard.getEstimatedMinutes();
                LocalDateTime plannedFinishAt = plannedStartAt.plusMinutes(est);
                String slot = InspConstants.DEFAULT_SLOT;
                String key = "GEN:" + pe.getId() + ":" + plannedStartAt + ":" + slot;
                Map<String, Object> triggerMap = new LinkedHashMap<>();
                triggerMap.put("triggerMode", plan.getTriggerMode());
                triggerMap.put("plannedStartAt", plannedStartAt.toString());
                triggerMap.put("nextDueAt", pe.getNextDueAt() == null ? null : pe.getNextDueAt().toString());
                triggerMap.put("nextDueRunHours", pe.getNextDueRunHours());
                triggerMap.put("nextDueProductionQty", pe.getNextDueProductionQty());
                Long taskId = txService.generateOne(plan, pe, standard, standardItems, triggerSource,
                        support.toJson(triggerMap), plannedStartAt, plannedFinishAt, key, advanceCalendar);
                if (taskId == null) skipped++; else success++;
            } catch (Exception ex) {
                failed++;
                errors.add(pe.getEquipmentNameSnapshot() + "：" + ex.getMessage());
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("planId", String.valueOf(planId));
        result.put("date", day.toString());
        result.put("success", success);
        result.put("skipped", skipped);
        result.put("failed", failed);
        result.put("errors", errors);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> generateDuePlans(LocalDate date) {
        LocalDate day = date == null ? LocalDate.now() : date;
        List<EamMaintenancePlan> plans = planMapper.selectList(Wrappers.<EamMaintenancePlan>lambdaQuery()
                .eq(EamMaintenancePlan::getStatus, InspConstants.PLAN_ACTIVE)
                .eq(EamMaintenancePlan::getGenerationEnabled, 1)
                .le(EamMaintenancePlan::getStartDate, day)
                .and(w -> w.isNull(EamMaintenancePlan::getEndDate).or().ge(EamMaintenancePlan::getEndDate, day)));
        int success = 0, skipped = 0, failed = 0;
        List<String> errors = new ArrayList<>();
        for (EamMaintenancePlan plan : plans) {
            try {
                Map<String, Object> one = generatePlanTasks(plan.getId(), day);
                success += (Integer) one.get("success");
                skipped += (Integer) one.get("skipped");
                failed += (Integer) one.get("failed");
            } catch (Exception ex) {
                failed++;
                errors.add(plan.getPlanCode() + "：" + ex.getMessage());
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", day.toString());
        result.put("planCount", plans.size());
        result.put("success", success);
        result.put("skipped", skipped);
        result.put("failed", failed);
        result.put("errors", errors);
        return result;
    }

    // ==================== 保养工单 ====================

    public IPage<EamMaintTask> pageTasks(Integer pageNum, Integer pageSize, String taskStatus,
                                               Long equipmentId, Long planId, Long assignedUserId,
                                               Integer isOverdue, String keyword) {
        return taskMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<EamMaintTask>lambdaQuery()
                        .eq(StringUtils.hasText(taskStatus), EamMaintTask::getTaskStatus, support.upper(taskStatus))
                        .eq(equipmentId != null, EamMaintTask::getEquipmentId, equipmentId)
                        .eq(planId != null, EamMaintTask::getPlanId, planId)
                        .eq(assignedUserId != null, EamMaintTask::getAssignedUserId, assignedUserId)
                        .eq(isOverdue != null, EamMaintTask::getIsOverdue, isOverdue)
                        .and(StringUtils.hasText(keyword), w -> w.like(EamMaintTask::getTaskCode, keyword)
                                .or().like(EamMaintTask::getEquipmentNameSnapshot, keyword))
                        .orderByDesc(EamMaintTask::getId));
    }

    public EamMaintTask requireTask(Long id) {
        EamMaintTask t = id == null ? null : taskMapper.selectById(id);
        if (t == null) throw new ServiceException("保养工单不存在");
        return t;
    }

    public Map<String, Object> taskDetail(Long id) {
        EamMaintTask task = requireTask(id);
        List<EamMaintenanceTaskItem> items = taskItemMapper.selectList(Wrappers.<EamMaintenanceTaskItem>lambdaQuery()
                .eq(EamMaintenanceTaskItem::getMaintenanceTaskId, id)
                .orderByAsc(EamMaintenanceTaskItem::getSortNo).orderByAsc(EamMaintenanceTaskItem::getId));
        List<EamMaintenanceMaterial> materials = materialMapper.selectList(Wrappers.<EamMaintenanceMaterial>lambdaQuery()
                .eq(EamMaintenanceMaterial::getMaintenanceTaskId, id).orderByAsc(EamMaintenanceMaterial::getId));
        List<EamMaintenanceLabor> labors = laborMapper.selectList(Wrappers.<EamMaintenanceLabor>lambdaQuery()
                .eq(EamMaintenanceLabor::getMaintenanceTaskId, id).orderByAsc(EamMaintenanceLabor::getId));
        List<EamMaintenanceFile> files = fileMapper.selectList(Wrappers.<EamMaintenanceFile>lambdaQuery()
                .eq(EamMaintenanceFile::getMaintenanceTaskId, id).orderByAsc(EamMaintenanceFile::getId));
        EamMaintenanceRecord record = recordMapper.selectOne(Wrappers.<EamMaintenanceRecord>lambdaQuery()
                .eq(EamMaintenanceRecord::getMaintenanceTaskId, id).last("LIMIT 1"));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("task", task);
        map.put("items", items);
        map.put("materials", materials);
        map.put("labors", labors);
        map.put("files", files);
        map.put("record", record);
        return map;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createManualTask(EamTaskManualRequest request) {
        if (request == null) throw new ServiceException("请求体不能为空");
        EamMaintenancePlan plan = request.getPlanId() == null ? null : requirePlan(request.getPlanId());
        EamMaintenanceStandard standard = request.getStandardId() != null ? requireStandard(request.getStandardId())
                : plan == null ? null : requireStandard(plan.getStandardId());
        if (standard == null) throw new ServiceException("保养标准ID不能为空");
        if (!"ACTIVE".equals(standard.getStatus())) throw new ServiceException("保养标准未启用");
        List<EamMaintenanceStandardItem> standardItems = loadStandardItems(standard.getId());
        if (standardItems.isEmpty()) throw new ServiceException("保养标准未配置项目");
        EamMaintenancePlanEquipment pe = request.getPlanEquipmentId() == null ? null
                : planEquipmentMapper.selectById(request.getPlanEquipmentId());
        if (pe != null && plan != null && !plan.getId().equals(pe.getPlanId())) {
            throw new ServiceException("计划设备不属于所选保养计划");
        }
        Long equipmentId = request.getEquipmentId() != null ? request.getEquipmentId() : pe == null ? null : pe.getEquipmentId();
        if (equipmentId == null) throw new ServiceException("设备ID不能为空");
        LocalDateTime plannedStart = StringUtils.hasText(request.getPlannedStartAt())
                ? support.parseDateTime(request.getPlannedStartAt(), "计划开始时间") : LocalDateTime.now();
        LocalDateTime plannedFinish = StringUtils.hasText(request.getPlannedFinishAt())
                ? support.parseDateTime(request.getPlannedFinishAt(), "计划完成时间")
                : plannedStart.plusMinutes(standard.getEstimatedMinutes() == null ? 60 : standard.getEstimatedMinutes());
        if (plannedFinish.isBefore(plannedStart)) throw new ServiceException("计划完成时间不能早于计划开始时间");
        String maintenanceType = request.getMaintenanceType() == null ? standard.getMaintenanceType()
                : support.normalizeEnum(request.getMaintenanceType(), InspConstants.MAINT_TYPES, "保养类型", null);
        String triggerSource = request.getTriggerSource() == null ? InspConstants.TRIGGER_MANUAL
                : support.requireEnum(request.getTriggerSource(), Set.of(InspConstants.TRIGGER_CALENDAR,
                InspConstants.TRIGGER_RUN_HOURS, InspConstants.TRIGGER_PRODUCTION_QTY, InspConstants.TRIGGER_MANUAL), "触发来源");
        String key = support.text(request.getGenerationKey(), "幂等键", 128);
        if (key == null) key = "MANUAL:" + UUID.randomUUID();
        Long assigneeId = request.getAssignedUserId() == null ? (plan == null ? null : plan.getDefaultAssigneeId())
                : ValueFormats.parseId(request.getAssignedUserId(), "执行人ID");
        Integer shutdown = request.getRequireShutdown() == null ? (plan == null ? 0 : plan.getRequireShutdown()) : request.getRequireShutdown();
        return txService.persistManualTask(plan, pe, standard, standardItems, equipmentId, maintenanceType,
                triggerSource, request.getTriggerValueSnapshot(), assigneeId, request.getAssignedUserName(),
                plannedStart, plannedFinish, shutdown, key, request.getRemark());
    }

    @Transactional(rollbackFor = Exception.class)
    public void startTask(Long id) {
        EamMaintTask task = requireTask(id);
        if (!InspConstants.TASK_PENDING.equals(task.getTaskStatus())) throw new ServiceException("仅待执行工单可以开始");
        OperatorContext op = OperatorContext.current();
        if (task.getAssignedUserId() != null && !task.getAssignedUserId().equals(op.getOperatorId())) {
            throw new ServiceException("仅指派执行人可以开始该保养工单");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = taskMapper.update(null, Wrappers.<EamMaintTask>lambdaUpdate()
                .eq(EamMaintTask::getId, id).eq(EamMaintTask::getTaskStatus, InspConstants.TASK_PENDING)
                .set(EamMaintTask::getTaskStatus, InspConstants.TASK_IN_PROGRESS)
                .set(EamMaintTask::getActualStartAt, now)
                .set(Integer.valueOf(1).equals(task.getRequireShutdown()), EamMaintTask::getShutdownStartedAt, now)
                .set(EamMaintTask::getUpdateBy, op.getOperatorId())
                .set(EamMaintTask::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("工单状态已变化，请刷新后重试");
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveTaskItem(Long taskId, Long taskItemId, InspActionRequest request) {
        EamMaintTask task = requireTask(taskId);
        if (!InspConstants.TASK_IN_PROGRESS.equals(task.getTaskStatus())) throw new ServiceException("仅执行中的保养工单可录入项目结果");
        EamMaintenanceTaskItem item = taskItemMapper.selectById(taskItemId);
        if (item == null || !taskId.equals(item.getMaintenanceTaskId())) throw new ServiceException("保养工单项目不存在");
        if (InspConstants.COLLECTION_READ_ONLY.equals(item.getCollectionStrategySnapshot())) {
            throw new ServiceException("该项目为只读采集项，不能手工录入");
        }
        if (request == null) request = new InspActionRequest();
        String resultStatus = request.getResultStatus() == null ? null
                : support.requireEnum(request.getResultStatus(), InspConstants.RESULT_STATUSES, "结果状态");
        String itemStatus = request.getItemStatus() == null ? null
                : support.requireEnum(request.getItemStatus(), InspConstants.ITEM_STATUSES, "项目状态");
        String executionResult = support.normalizeJson(request.getExecutionResult(), "执行结果");
        if (executionResult == null && StringUtils.hasText(request.getOperationResult())) {
            executionResult = support.toJson(Map.of("value", request.getOperationResult()));
        }
        BigDecimal numeric = extractNumeric(executionResult);
        String remark = support.text(request.getRemark(), "备注", 1000);
        if (remark == null) remark = support.text(request.getOperationRemark(), "备注", 1000);
        if (resultStatus == null && itemStatus == null) {
            if (StringUtils.hasText(request.getExecutionResult()) || numeric != null) resultStatus = InspConstants.RESULT_PASS;
            else throw new ServiceException("结果状态或执行结果不能为空");
        }
        InspRuleOutcome outcome = null;
        if (StringUtils.hasText(item.getRuleSnapshot()) && numeric != null) {
            outcome = ruleEvaluator.evaluate(item.getRuleSnapshot(), new InspRuleInput(executionResult, null, numeric));
        }
        if (outcome != null && outcome.isAbnormal()) resultStatus = InspConstants.RESULT_FAIL;
        if (resultStatus == null) {
            resultStatus = InspConstants.ITEM_FAILED.equals(itemStatus) ? InspConstants.RESULT_FAIL
                    : InspConstants.ITEM_NA.equals(itemStatus) ? InspConstants.RESULT_NA : InspConstants.RESULT_PASS;
        }
        if (InspConstants.RESULT_FAIL.equals(resultStatus)) itemStatus = InspConstants.ITEM_FAILED;
        else if (InspConstants.RESULT_NA.equals(resultStatus)) itemStatus = InspConstants.ITEM_NA;
        else itemStatus = InspConstants.ITEM_COMPLETED;
        if (InspConstants.ITEM_FAILED.equals(itemStatus) && outcome != null && outcome.isAbnormal()) {
            remark = remark == null ? outcome.getReason() : remark + "；" + outcome.getReason();
        }
        List<Long> newFileIds = validateFiles(request.getFileIds());
        Boolean hasFiles = hasItemFiles(taskItemId, newFileIds);
        if (Integer.valueOf(1).equals(item.getRequirePhoto()) && !hasFiles) {
            throw new ServiceException("项目[" + item.getItemNameSnapshot() + "]要求上传照片");
        }
        Integer actualMinutes = request.getActualMinutes() == null ? item.getActualMinutes()
                : nonNegative(request.getActualMinutes(), "实际工时");
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = item.getVersion() == null ? 0 : item.getVersion();
        int rows = taskItemMapper.update(null, Wrappers.<EamMaintenanceTaskItem>lambdaUpdate()
                .eq(EamMaintenanceTaskItem::getId, taskItemId)
                .eq(EamMaintenanceTaskItem::getVersion, currentVersion)
                .set(EamMaintenanceTaskItem::getItemStatus, itemStatus)
                .set(EamMaintenanceTaskItem::getResultStatus, resultStatus)
                .set(EamMaintenanceTaskItem::getExecutionResult, executionResult)
                .set(EamMaintenanceTaskItem::getActualMinutes, actualMinutes)
                .set(EamMaintenanceTaskItem::getRemark, remark)
                .set(EamMaintenanceTaskItem::getExecutorId, op.getOperatorId())
                .set(EamMaintenanceTaskItem::getExecutorNameSnapshot, op.getOperatorName())
                .set(EamMaintenanceTaskItem::getExecutedAt, now)
                .set(EamMaintenanceTaskItem::getVersion, currentVersion + 1)
                .set(EamMaintenanceTaskItem::getUpdateBy, op.getOperatorId())
                .set(EamMaintenanceTaskItem::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("项目结果已被更新，请刷新后重试");
        attachItemFiles(taskId, taskItemId, newFileIds, request.getFileRole());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long addMaterial(Long taskId, InspActionRequest request) {
        EamMaintTask task = requireTask(taskId);
        if (!(InspConstants.TASK_PENDING.equals(task.getTaskStatus()) || InspConstants.TASK_IN_PROGRESS.equals(task.getTaskStatus()))) {
            throw new ServiceException("当前工单状态不可登记物料");
        }
        if (request == null) throw new ServiceException("请求体不能为空");
        Long materialId = ValueFormats.requireId(request.getMaterialId(), "物料ID");
        BigDecimal qty = ValueFormats.requirePositive(request.getQuantity(), "数量");
        String unit = support.requireText(request.getUnit(), "单位", 32);
        if (request.getMaintenanceTaskItemId() != null) {
            EamMaintenanceTaskItem item = taskItemMapper.selectById(request.getMaintenanceTaskItemId());
            if (item == null || !taskId.equals(item.getMaintenanceTaskId())) throw new ServiceException("保养工单项目不存在");
        }
        String issueStatus = support.normalizeEnum(request.getIssueStatus(), ISSUE_STATUSES, "领料状态", "PENDING");
        if ("ISSUED".equals(issueStatus) && request.getInventoryTransactionId() == null) {
            throw new ServiceException("已发料物料必须关联库存流水ID");
        }
        BigDecimal unitCost = request.getUnitCost() == null ? null : ValueFormats.requireNotNegative(request.getUnitCost(), "单位成本");
        BigDecimal amount = unitCost == null ? null : unitCost.multiply(qty).setScale(4, RoundingMode.HALF_UP);
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        EamMaintenanceMaterial m = new EamMaintenanceMaterial();
        m.setMaintenanceTaskId(taskId);
        m.setMaintenanceTaskItemId(request.getMaintenanceTaskItemId());
        m.setMaterialId(materialId);
        m.setMaterialCodeSnapshot(support.text(request.getMaterialCode(), "物料编码快照", 64));
        m.setMaterialNameSnapshot(support.text(request.getMaterialName(), "物料名称快照", 200));
        m.setSpecificationSnapshot(support.text(request.getSpecification(), "规格型号快照", 200));
        m.setWarehouseId(request.getWarehouseId());
        m.setQuantity(qty);
        m.setUnit(unit);
        m.setUnitCost(unitCost);
        m.setAmount(amount);
        m.setInventoryTransactionId(request.getInventoryTransactionId());
        m.setIssueStatus(issueStatus);
        m.setIssuedAt("ISSUED".equals(issueStatus) ? now : null);
        m.setIssuedBy("ISSUED".equals(issueStatus) ? op.getOperatorId() : null);
        m.setRemark(support.text(request.getRemark(), "备注", 500));
        m.setCreateBy(op.getOperatorId());
        m.setCreateTime(now);
        m.setUpdateBy(op.getOperatorId());
        m.setUpdateTime(now);
        materialMapper.insert(m);
        return m.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteMaterial(Long taskId, Long materialId) {
        EamMaintTask task = requireTask(taskId);
        if (!(InspConstants.TASK_PENDING.equals(task.getTaskStatus()) || InspConstants.TASK_IN_PROGRESS.equals(task.getTaskStatus()))) {
            throw new ServiceException("当前工单状态不可删除物料");
        }
        materialMapper.delete(Wrappers.<EamMaintenanceMaterial>lambdaQuery()
                .eq(EamMaintenanceMaterial::getId, materialId).eq(EamMaintenanceMaterial::getMaintenanceTaskId, taskId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long addLabor(Long taskId, InspActionRequest request) {
        EamMaintTask task = requireTask(taskId);
        if (!(InspConstants.TASK_PENDING.equals(task.getTaskStatus()) || InspConstants.TASK_IN_PROGRESS.equals(task.getTaskStatus()))) {
            throw new ServiceException("当前工单状态不可登记人工");
        }
        if (request == null) throw new ServiceException("请求体不能为空");
        Long employeeId = ValueFormats.requireId(request.getEmployeeId(), "员工ID");
        String employeeName = support.requireText(request.getEmployeeName(), "员工姓名", 100);
        String role = support.normalizeEnum(request.getLaborRole(), LABOR_ROLES, "人工角色", "EXECUTOR");
        LocalDateTime start = StringUtils.hasText(request.getWorkStartAt())
                ? support.parseDateTime(request.getWorkStartAt(), "开始时间") : null;
        LocalDateTime end = StringUtils.hasText(request.getWorkEndAt())
                ? support.parseDateTime(request.getWorkEndAt(), "结束时间") : null;
        if (start != null && end != null && end.isBefore(start)) throw new ServiceException("结束时间不能早于开始时间");
        Integer minutes = request.getLaborMinutes();
        if (minutes == null && start != null && end != null) {
            minutes = (int) Duration.between(start, end).toMinutes();
        }
        minutes = minutes == null ? 0 : nonNegative(minutes, "工时分钟");
        BigDecimal rate = request.getHourlyRate() == null ? null : ValueFormats.requireNotNegative(request.getHourlyRate(), "时薪");
        BigDecimal cost = rate == null ? null : rate.multiply(BigDecimal.valueOf(minutes))
                .divide(BigDecimal.valueOf(60), 4, RoundingMode.HALF_UP);
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        EamMaintenanceLabor labor = new EamMaintenanceLabor();
        labor.setMaintenanceTaskId(taskId);
        labor.setEmployeeId(employeeId);
        labor.setEmployeeNameSnapshot(employeeName);
        labor.setLaborRole(role);
        labor.setWorkStartAt(start);
        labor.setWorkEndAt(end);
        labor.setLaborMinutes(minutes);
        labor.setHourlyRate(rate);
        labor.setLaborCost(cost);
        labor.setRemark(support.text(request.getRemark(), "备注", 500));
        labor.setCreateBy(op.getOperatorId());
        labor.setCreateTime(now);
        labor.setUpdateBy(op.getOperatorId());
        labor.setUpdateTime(now);
        laborMapper.insert(labor);
        return labor.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteLabor(Long taskId, Long laborId) {
        EamMaintTask task = requireTask(taskId);
        if (!(InspConstants.TASK_PENDING.equals(task.getTaskStatus()) || InspConstants.TASK_IN_PROGRESS.equals(task.getTaskStatus()))) {
            throw new ServiceException("当前工单状态不可删除人工");
        }
        laborMapper.delete(Wrappers.<EamMaintenanceLabor>lambdaQuery()
                .eq(EamMaintenanceLabor::getId, laborId).eq(EamMaintenanceLabor::getMaintenanceTaskId, taskId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void linkAcceptanceInspectionTask(Long taskId, Long inspTaskId) {
        EamMaintTask task = requireTask(taskId);
        if (InspConstants.TASK_COMPLETED.equals(task.getTaskStatus()) || InspConstants.TASK_CANCELLED.equals(task.getTaskStatus())) {
            throw new ServiceException("已完工或已取消工单不可关联验收检查任务");
        }
        InspTask insp = inspTaskMapper.selectById(ValueFormats.requireId(inspTaskId, "验收检查任务ID"));
        if (insp == null) throw new ServiceException("验收检查任务不存在");
        taskMapper.update(null, Wrappers.<EamMaintTask>lambdaUpdate()
                .eq(EamMaintTask::getId, taskId)
                .set(EamMaintTask::getAcceptanceInspectionTaskId, inspTaskId)
                .set(EamMaintTask::getUpdateBy, OperatorContext.current().getOperatorId())
                .set(EamMaintTask::getUpdateTime, LocalDateTime.now()));
    }

    @Transactional(rollbackFor = Exception.class)
    public EamMaintenanceRecord completeTask(Long id, EamTaskCompleteRequest request) {
        EamMaintTask task = requireTask(id);
        if (!InspConstants.TASK_IN_PROGRESS.equals(task.getTaskStatus())) throw new ServiceException("仅执行中的保养工单可以完工提交");
        if (request == null) request = new EamTaskCompleteRequest();
        List<EamMaintenanceTaskItem> items = taskItemMapper.selectList(Wrappers.<EamMaintenanceTaskItem>lambdaQuery()
                .eq(EamMaintenanceTaskItem::getMaintenanceTaskId, id));
        for (EamMaintenanceTaskItem item : items) {
            if (Integer.valueOf(1).equals(item.getIsRequired()) && InspConstants.ITEM_PENDING.equals(item.getItemStatus())) {
                throw new ServiceException("必做项目未完成：" + item.getItemNameSnapshot());
            }
        }
        List<Long> fileIds = validateFiles(request.getFileIds());
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        boolean anyFailed = items.stream().anyMatch(i -> InspConstants.ITEM_FAILED.equals(i.getItemStatus()));
        String resultStatus = request.getResultStatus() == null ? (anyFailed ? InspConstants.RECORD_FAIL : InspConstants.RECORD_PASS)
                : support.requireEnum(request.getResultStatus(), InspConstants.RECORD_RESULTS, "完工结果");
        if (anyFailed && InspConstants.RECORD_PASS.equals(resultStatus)) {
            throw new ServiceException("存在异常项目，完工结果不能为 PASS");
        }
        Integer followUp = support.flag(request.getFollowUpRequired(), 0, "是否需要后续整改");
        String findings = support.text(request.getFindings(), "保养发现", 2000);
        String followUpDescription = support.text(request.getFollowUpDescription(), "整改说明", 2000);
        if (Integer.valueOf(1).equals(followUp)) {
            if (findings == null && followUpDescription == null) throw new ServiceException("需后续整改时必须填写保养发现或整改说明");
            if (!InspConstants.RECORD_PASS.equals(resultStatus)) {
                // 允许 FAIL/CONDITIONAL 触发整改
            } else {
                resultStatus = InspConstants.RECORD_CONDITIONAL;
            }
        }
        BigDecimal materialTotal = BigDecimal.ZERO;
        for (EamMaintenanceMaterial m : materialMapper.selectList(Wrappers.<EamMaintenanceMaterial>lambdaQuery()
                .eq(EamMaintenanceMaterial::getMaintenanceTaskId, id))) {
            if (m.getAmount() != null) materialTotal = materialTotal.add(m.getAmount());
        }
        BigDecimal laborTotal = BigDecimal.ZERO;
        for (EamMaintenanceLabor l : laborMapper.selectList(Wrappers.<EamMaintenanceLabor>lambdaQuery()
                .eq(EamMaintenanceLabor::getMaintenanceTaskId, id))) {
            if (l.getLaborCost() != null) laborTotal = laborTotal.add(l.getLaborCost());
        }
        BigDecimal total = materialTotal.add(laborTotal).setScale(4, RoundingMode.HALF_UP);
        Integer downtime = request.getDowntimeMinutes();
        if (downtime == null && Integer.valueOf(1).equals(task.getRequireShutdown())
                && task.getShutdownStartedAt() != null) {
            downtime = (int) Math.max(0, Duration.between(task.getShutdownStartedAt(), now).toMinutes());
        }
        downtime = downtime == null ? 0 : nonNegative(downtime, "停机分钟数");
        Map<String, Object> summary = request.getExecutorSummary();
        if (summary == null) {
            summary = new LinkedHashMap<>();
            summary.put("assigneeId", task.getAssignedUserId() == null ? null : String.valueOf(task.getAssignedUserId()));
            summary.put("assigneeName", task.getAssignedUserNameSnapshot());
            summary.put("completedBy", op.getOperatorId() == null ? null : String.valueOf(op.getOperatorId()));
            summary.put("itemCount", items.size());
        }
        EamMaintenanceRecord record = new EamMaintenanceRecord();
        record.setMaintenanceTaskId(id);
        record.setEquipmentId(task.getEquipmentId());
        record.setMaintenanceType(task.getMaintenanceType());
        record.setCompletedAt(now);
        record.setResultStatus(resultStatus);
        record.setActualRunHours(request.getActualRunHours());
        record.setActualProductionQty(request.getActualProductionQty());
        record.setDowntimeMinutes(downtime);
        record.setFindings(findings);
        record.setFollowUpRequired(followUp);
        record.setTotalMaterialCost(materialTotal.setScale(4, RoundingMode.HALF_UP));
        record.setTotalLaborCost(laborTotal.setScale(4, RoundingMode.HALF_UP));
        record.setTotalCost(total);
        record.setExecutorSummary(support.toJson(summary));
        record.setCreateBy(op.getOperatorId());
        record.setCreateTime(now);
        record.setUpdateBy(op.getOperatorId());
        record.setUpdateTime(now);
        recordMapper.insert(record);
        if (Integer.valueOf(1).equals(followUp)) {
            String title = support.firstNonBlank(request.getFollowUpTitle(),
                    "保养后续整改-" + task.getEquipmentNameSnapshot());
            String desc = followUpDescription != null ? followUpDescription : findings;
            Long rectId = rectificationService.createMaintenanceFollowUp(task, record.getId(), title, desc,
                    request.getLevel(), null, request.getResponsibleUserName(), null, request.getReviewerUserName());
            record.setFollowUpRectificationId(rectId);
            record.setUpdateTime(now);
            recordMapper.updateById(record);
        }
        EamMaintenanceStandard standard = requireStandard(task.getStandardId());
        EamMaintenanceHistory history = new EamMaintenanceHistory();
        history.setEquipmentId(task.getEquipmentId());
        history.setMaintenanceTaskId(id);
        history.setMaintenanceRecordId(record.getId());
        history.setEventType(InspConstants.MAINT_TYPE_OVERHAUL.equals(task.getMaintenanceType()) ? "OVERHAUL" : "MAINTENANCE");
        history.setEventAt(now);
        history.setEventSummary(support.text(support.firstNonBlank(request.getWorkSummary(),
                support.firstNonBlank(findings, standard.getStandardName())), "事件摘要", 1000));
        history.setStandardCodeSnapshot(standard.getStandardCode());
        history.setStandardNameSnapshot(standard.getStandardName());
        history.setResultStatus(resultStatus);
        history.setCostAmount(total);
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("taskId", String.valueOf(id));
        source.put("taskCode", task.getTaskCode());
        source.put("planId", task.getPlanId() == null ? null : String.valueOf(task.getPlanId()));
        source.put("recordId", String.valueOf(record.getId()));
        history.setSourceSnapshot(support.toJson(source));
        history.setCreateBy(op.getOperatorId());
        history.setCreateTime(now);
        history.setUpdateBy(op.getOperatorId());
        history.setUpdateTime(now);
        historyMapper.insert(history);
        int rows = taskMapper.update(null, Wrappers.<EamMaintTask>lambdaUpdate()
                .eq(EamMaintTask::getId, id)
                .eq(EamMaintTask::getTaskStatus, InspConstants.TASK_IN_PROGRESS)
                .set(EamMaintTask::getTaskStatus, InspConstants.TASK_PENDING_ACCEPTANCE)
                .set(EamMaintTask::getActualFinishAt, now)
                .set(EamMaintTask::getWorkSummary, support.text(request.getWorkSummary(), "工作摘要", 2000))
                .set(EamMaintTask::getActualRunHours, request.getActualRunHours())
                .set(EamMaintTask::getActualProductionQty, request.getActualProductionQty())
                .set(EamMaintTask::getShutdownFinishedAt, now)
                .set(EamMaintTask::getUpdateBy, op.getOperatorId())
                .set(EamMaintTask::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("工单状态已变化，请刷新后重试");
        attachTaskFiles(id, fileIds, request.getFileRole());
        updatePlanEquipmentAfterComplete(task, request, now);
        return record;
    }

    private void updatePlanEquipmentAfterComplete(EamMaintTask task, EamTaskCompleteRequest request, LocalDateTime now) {
        if (task.getPlanEquipmentId() == null) return;
        EamMaintenancePlanEquipment pe = planEquipmentMapper.selectById(task.getPlanEquipmentId());
        if (pe == null) return;
        EamMaintenancePlan plan = task.getPlanId() == null ? null : planMapper.selectById(task.getPlanId());
        BigDecimal lastRun = request.getActualRunHours() != null ? request.getActualRunHours() : pe.getLastMaintenanceRunHours();
        BigDecimal lastQty = request.getActualProductionQty() != null ? request.getActualProductionQty() : pe.getLastMaintenanceProductionQty();
        BigDecimal nextRun = plan != null && plan.getRunHoursInterval() != null && lastRun != null
                ? lastRun.add(plan.getRunHoursInterval()) : pe.getNextDueRunHours();
        BigDecimal nextQty = plan != null && plan.getProductionQtyInterval() != null && lastQty != null
                ? lastQty.add(plan.getProductionQtyInterval()) : pe.getNextDueProductionQty();
        LocalDateTime nextDue = pe.getNextDueAt();
        if (plan != null && "MANUAL".equals(plan.getTriggerMode())) nextDue = null;
        planEquipmentMapper.update(null, Wrappers.<EamMaintenancePlanEquipment>lambdaUpdate()
                .eq(EamMaintenancePlanEquipment::getId, pe.getId())
                .set(EamMaintenancePlanEquipment::getLastMaintenanceAt, now)
                .set(EamMaintenancePlanEquipment::getLastMaintenanceRunHours, lastRun)
                .set(EamMaintenancePlanEquipment::getLastMaintenanceProductionQty, lastQty)
                .set(EamMaintenancePlanEquipment::getNextDueRunHours, nextRun)
                .set(EamMaintenancePlanEquipment::getNextDueProductionQty, nextQty)
                .set(EamMaintenancePlanEquipment::getNextDueAt, nextDue)
                .set(EamMaintenancePlanEquipment::getUpdateBy, OperatorContext.current().getOperatorId())
                .set(EamMaintenancePlanEquipment::getUpdateTime, now));
    }

    @Transactional(rollbackFor = Exception.class)
    public void acceptTask(Long id, InspActionRequest request) {
        EamMaintTask task = requireTask(id);
        if (!InspConstants.TASK_PENDING_ACCEPTANCE.equals(task.getTaskStatus())) {
            throw new ServiceException("仅待验收保养工单可以验收");
        }
        OperatorContext op = OperatorContext.current();
        if (task.getAssignedUserId() != null && task.getAssignedUserId().equals(op.getOperatorId())) {
            throw new ServiceException("保养工单验收人不能为执行人本人");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = taskMapper.update(null, Wrappers.<EamMaintTask>lambdaUpdate()
                .eq(EamMaintTask::getId, id)
                .eq(EamMaintTask::getTaskStatus, InspConstants.TASK_PENDING_ACCEPTANCE)
                .set(EamMaintTask::getTaskStatus, InspConstants.TASK_COMPLETED)
                .set(EamMaintTask::getAcceptanceUserId, op.getOperatorId())
                .set(EamMaintTask::getAcceptanceUserNameSnapshot, op.getOperatorName())
                .set(EamMaintTask::getAcceptedAt, now)
                .set(EamMaintTask::getUpdateBy, op.getOperatorId())
                .set(EamMaintTask::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("工单状态已变化，请刷新后重试");
        EamMaintenanceRecord record = recordMapper.selectOne(Wrappers.<EamMaintenanceRecord>lambdaQuery()
                .eq(EamMaintenanceRecord::getMaintenanceTaskId, id).last("LIMIT 1"));
        if (record != null) {
            recordMapper.update(null, Wrappers.<EamMaintenanceRecord>lambdaUpdate()
                    .eq(EamMaintenanceRecord::getId, record.getId())
                    .set(EamMaintenanceRecord::getAcceptedBy, op.getOperatorId())
                    .set(EamMaintenanceRecord::getAcceptedAt, now)
                    .set(EamMaintenanceRecord::getUpdateBy, op.getOperatorId())
                    .set(EamMaintenanceRecord::getUpdateTime, now));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelTask(Long id, String reason) {
        EamMaintTask task = requireTask(id);
        if (InspConstants.TASK_COMPLETED.equals(task.getTaskStatus()) || InspConstants.TASK_CANCELLED.equals(task.getTaskStatus())) {
            throw new ServiceException("已完工或已取消工单不可取消");
        }
        String cancelReason = support.requireText(reason, "取消原因", 500);
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        int rows = taskMapper.update(null, Wrappers.<EamMaintTask>lambdaUpdate()
                .eq(EamMaintTask::getId, id)
                .eq(EamMaintTask::getTaskStatus, task.getTaskStatus())
                .set(EamMaintTask::getTaskStatus, InspConstants.TASK_CANCELLED)
                .set(EamMaintTask::getCancelReason, cancelReason)
                .set(EamMaintTask::getShutdownFinishedAt, now)
                .set(EamMaintTask::getUpdateBy, op.getOperatorId())
                .set(EamMaintTask::getUpdateTime, now));
        if (rows == 0) throw new ServiceException("工单状态已变化，请刷新后重试");
    }

    @Transactional(rollbackFor = Exception.class)
    public int refreshOverdue() {
        LocalDateTime now = LocalDateTime.now();
        List<EamMaintTask> overdue = taskMapper.selectList(Wrappers.<EamMaintTask>lambdaQuery()
                .in(EamMaintTask::getTaskStatus, InspConstants.TASK_OPEN_STATUSES)
                .isNotNull(EamMaintTask::getPlannedFinishAt)
                .lt(EamMaintTask::getPlannedFinishAt, now)
                .and(w -> w.isNull(EamMaintTask::getIsOverdue).or().eq(EamMaintTask::getIsOverdue, 0)));
        for (EamMaintTask task : overdue) {
            long minutes = Math.max(0, Duration.between(task.getPlannedFinishAt(), now).toMinutes());
            taskMapper.update(null, Wrappers.<EamMaintTask>lambdaUpdate()
                    .eq(EamMaintTask::getId, task.getId())
                    .set(EamMaintTask::getIsOverdue, 1)
                    .set(EamMaintTask::getOverdueAt, now)
                    .set(EamMaintTask::getOverdueMinutes, minutes));
        }
        return overdue.size();
    }

    // ==================== helpers ====================

    private List<EamMaintenanceStandardItem> loadStandardItems(Long standardId) {
        return standardItemMapper.selectList(Wrappers.<EamMaintenanceStandardItem>lambdaQuery()
                .eq(EamMaintenanceStandardItem::getStandardId, standardId)
                .orderByAsc(EamMaintenanceStandardItem::getSortNo).orderByAsc(EamMaintenanceStandardItem::getId));
    }

    private void validateStandardTemplate(Long templateId) {
        if (templateId == null) return;
        InspTemplate template = templateMapper.selectById(templateId);
        if (template == null) throw new ServiceException("共享检查模板不存在");
        if (!InspConstants.DOMAIN_EAM.equals(template.getBusinessDomain())
                || !InspConstants.USAGE_MAINTENANCE.equals(template.getItemUsage())) {
            throw new ServiceException("保养标准只能引用 EAM/MAINTENANCE 模板");
        }
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) throw new ServiceException("失效日期不能早于生效日期");
    }

    private int nonNegative(int value, String label) {
        if (value < 0) throw new ServiceException(label + "不能为负数");
        return value;
    }

    private List<Long> validateFiles(List<Long> fileIds) {
        List<Long> list = new ArrayList<>();
        if (fileIds == null) return list;
        for (Long fileId : fileIds) {
            Long id = ValueFormats.requireId(fileId, "文件ID");
            objectPort.requireUploadFile(id);
            if (!list.contains(id)) list.add(id);
        }
        return list;
    }

    private boolean hasItemFiles(Long taskItemId, List<Long> newFileIds) {
        if (newFileIds != null && !newFileIds.isEmpty()) return true;
        Long count = fileMapper.selectCount(Wrappers.<EamMaintenanceFile>lambdaQuery()
                .eq(EamMaintenanceFile::getMaintenanceTaskItemId, taskItemId));
        return count != null && count > 0;
    }

    private void attachItemFiles(Long taskId, Long taskItemId, List<Long> fileIds, String role) {
        if (fileIds == null || fileIds.isEmpty()) return;
        String fileRole = normalizeFileRole(role);
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        int sort = countTaskFiles(taskId);
        for (Long fileId : fileIds) addFileRow(taskId, taskItemId, fileId, fileRole, sort++, op, now);
    }

    private void attachTaskFiles(Long taskId, List<Long> fileIds, String role) {
        if (fileIds == null || fileIds.isEmpty()) return;
        String fileRole = normalizeFileRole(role);
        OperatorContext op = OperatorContext.current();
        LocalDateTime now = LocalDateTime.now();
        int sort = countTaskFiles(taskId);
        for (Long fileId : fileIds) addFileRow(taskId, null, fileId, fileRole, sort++, op, now);
    }

    private String normalizeFileRole(String role) {
        return support.normalizeEnum(role, FILE_ROLES, "文件角色", InspConstants.FILE_OTHER);
    }

    private int countTaskFiles(Long taskId) {
        Long count = fileMapper.selectCount(Wrappers.<EamMaintenanceFile>lambdaQuery()
                .eq(EamMaintenanceFile::getMaintenanceTaskId, taskId));
        return count == null ? 0 : count.intValue();
    }

    private void addFileRow(Long taskId, Long taskItemId, Long fileId, String role, int sort, OperatorContext op, LocalDateTime now) {
        EamMaintenanceFile f = new EamMaintenanceFile();
        f.setMaintenanceTaskId(taskId);
        f.setMaintenanceTaskItemId(taskItemId);
        f.setFileId(fileId);
        f.setFileRole(role);
        f.setFileNameSnapshot(objectPort.resolveFileName(fileId, null));
        f.setSortNo(sort);
        f.setCreateBy(op.getOperatorId());
        f.setCreateTime(now);
        f.setUpdateBy(op.getOperatorId());
        f.setUpdateTime(now);
        fileMapper.insert(f);
    }

    private BigDecimal extractNumeric(String json) {
        if (!StringUtils.hasText(json)) return null;
        try {
            var node = support.readJson(json, "执行结果");
            if (node == null) return null;
            if (node.isNumber()) return node.decimalValue();
            if (node.isObject()) {
                for (String field : List.of("numericValue", "value", "number", "result")) {
                    var v = node.get(field);
                    if (v != null && v.isNumber()) return v.decimalValue();
                    if (v != null && v.isTextual()) {
                        try { return new BigDecimal(v.asText()); } catch (Exception ignored) { }
                    }
                }
            }
            if (node.isTextual()) {
                try { return new BigDecimal(node.asText()); } catch (Exception ignored) { return null; }
            }
        } catch (Exception ignored) { }
        return null;
    }
}
