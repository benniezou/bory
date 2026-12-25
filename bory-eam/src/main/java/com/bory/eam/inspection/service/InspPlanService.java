package com.bory.eam.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/** 统一检查计划：计划、对象、排程、对象级项目覆盖与生效项目解析。 */
@Service
public class InspPlanService {

    private final InspPlanMapper planMapper;
    private final InspPlanObjectMapper planObjectMapper;
    private final InspPlanScheduleMapper scheduleMapper;
    private final InspPlanObjectItemMapper planObjectItemMapper;
    private final InspTemplateMapper templateMapper;
    private final InspTemplateItemMapper templateItemMapper;
    private final InspObjectItemMapper objectItemMapper;
    private final InspItemMapper itemMapper;
    private final InspLibraryService libraryService;
    private final InspObjectPort objectPort;
    private final InspSupport support;
    private final BusinessNumberGenerator numberGenerator;
    private final AuditTrail auditTrail;

    public InspPlanService(InspPlanMapper planMapper, InspPlanObjectMapper planObjectMapper,
                           InspPlanScheduleMapper scheduleMapper, InspPlanObjectItemMapper planObjectItemMapper,
                           InspTemplateMapper templateMapper, InspTemplateItemMapper templateItemMapper,
                           InspObjectItemMapper objectItemMapper, InspItemMapper itemMapper,
                           InspLibraryService libraryService, InspObjectPort objectPort,
                           InspSupport support, BusinessNumberGenerator numberGenerator,
                           AuditTrail auditTrail) {
        this.planMapper = planMapper;
        this.planObjectMapper = planObjectMapper;
        this.scheduleMapper = scheduleMapper;
        this.planObjectItemMapper = planObjectItemMapper;
        this.templateMapper = templateMapper;
        this.templateItemMapper = templateItemMapper;
        this.objectItemMapper = objectItemMapper;
        this.itemMapper = itemMapper;
        this.libraryService = libraryService;
        this.objectPort = objectPort;
        this.support = support;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
    }

    private OperatorContext operator() {
        return OperatorContext.current();
    }

    private LocalDateTime now() {
        return LocalDateTime.now();
    }

    public IPage<InspPlan> pagePlans(Integer pageNum, Integer pageSize, String businessDomain, String itemUsage,
                                     String status, String keyword) {
        IPage<InspPlan> page = planMapper.selectPage(new Page<>(support.pageNo(pageNum), support.pageSize(pageSize)),
                Wrappers.<InspPlan>lambdaQuery()
                        .eq(StringUtils.hasText(businessDomain), InspPlan::getBusinessDomain, support.upper(businessDomain))
                        .eq(StringUtils.hasText(itemUsage), InspPlan::getItemUsage, support.upper(itemUsage))
                        .eq(StringUtils.hasText(status), InspPlan::getStatus, support.upper(status))
                        .and(StringUtils.hasText(keyword), w -> w.like(InspPlan::getPlanName, keyword.trim())
                                .or().like(InspPlan::getPlanCode, keyword.trim()))
                        .orderByDesc(InspPlan::getId));
        enrichPlans(page.getRecords());
        return page;
    }

    private void enrichPlans(List<InspPlan> records) {
        if (records == null || records.isEmpty()) return;
        Set<Long> templateIds = new HashSet<>();
        for (InspPlan plan : records) {
            if (plan.getTemplateId() != null) templateIds.add(plan.getTemplateId());
        }
        Map<Long, String> templateNames = new HashMap<>();
        if (!templateIds.isEmpty()) {
            for (InspTemplate template : templateMapper.selectBatchIds(templateIds)) {
                templateNames.put(template.getId(), template.getTemplateName());
            }
        }
        for (InspPlan plan : records) {
            plan.setTemplateName(plan.getTemplateId() == null ? null : templateNames.get(plan.getTemplateId()));
            Long objCount = planObjectMapper.selectCount(Wrappers.<InspPlanObject>lambdaQuery()
                    .eq(InspPlanObject::getPlanId, plan.getId()).eq(InspPlanObject::getEnabled, 1));
            plan.setObjectCount(objCount == null ? 0 : objCount.intValue());
            List<InspPlanSchedule> schedules = scheduleMapper.selectList(Wrappers.<InspPlanSchedule>lambdaQuery()
                    .eq(InspPlanSchedule::getPlanId, plan.getId()).eq(InspPlanSchedule::getEnabled, 1)
                    .orderByAsc(InspPlanSchedule::getId));
            plan.setScheduleSummary(schedules.isEmpty() ? null : buildScheduleSummary(schedules.get(0)));
        }
    }

    private String buildScheduleSummary(InspPlanSchedule schedule) {
        if (schedule == null) return null;
        String type = support.upper(schedule.getScheduleType());
        LocalTime time = schedule.getExecutionTime() == null ? LocalTime.of(9, 0) : schedule.getExecutionTime();
        String hm = String.format("%02d:%02d", time.getHour(), time.getMinute());
        if (type == null) return null;
        return switch (type) {
            case "DAILY" -> "每天 " + hm;
            case "WEEKLY" -> "每周 " + weekdaySummary(schedule.getWeekdays()) + " " + hm;
            case "MONTHLY" -> "每月 " + monthDaySummary(schedule.getMonthDays()) + " 日 " + hm;
            case "INTERVAL" -> {
                String unit = support.upper(schedule.getIntervalUnit());
                int v = schedule.getIntervalValue() == null ? 1 : schedule.getIntervalValue();
                if (InspConstants.INTERVAL_HOUR.equals(unit)) {
                    yield "每 " + v + " 小时（自 " + hm + " 起）";
                }
                yield "每 " + v + " 天 " + hm;
            }
            case "ONCE" -> "单次 " + hm;
            default -> type;
        };
    }

    private String weekdaySummary(String json) {
        String[] names = {"", "周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        List<String> parts = new ArrayList<>();
        for (int d = 1; d <= 7; d++) {
            if (containsInt(json, d)) parts.add(names[d]);
        }
        return parts.isEmpty() ? "-" : String.join("、", parts);
    }

    private String monthDaySummary(String json) {
        List<String> parts = new ArrayList<>();
        for (int d = 1; d <= 31; d++) {
            if (containsInt(json, d)) parts.add(String.valueOf(d));
        }
        return parts.isEmpty() ? "-" : String.join("、", parts);
    }

    public InspPlan requirePlan(Long id) {
        InspPlan plan = id == null ? null : planMapper.selectById(id);
        if (plan == null) {
            throw new ServiceException("检查计划不存在：" + id);
        }
        return plan;
    }

    public Map<String, Object> planDetail(Long id) {
        InspPlan plan = requirePlan(id);
        List<InspPlanObject> objects = planObjectMapper.selectList(Wrappers.<InspPlanObject>lambdaQuery()
                .eq(InspPlanObject::getPlanId, id).orderByAsc(InspPlanObject::getId));
        Map<Long, List<InspPlanObjectItem>> objectItems = new LinkedHashMap<>();
        for (InspPlanObject object : objects) {
            objectItems.put(object.getId(), planObjectItemMapper.selectList(Wrappers.<InspPlanObjectItem>lambdaQuery()
                    .eq(InspPlanObjectItem::getPlanObjectId, object.getId()).orderByAsc(InspPlanObjectItem::getSortNo)));
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("plan", plan);
        detail.put("objects", objects);
        detail.put("schedules", scheduleMapper.selectList(Wrappers.<InspPlanSchedule>lambdaQuery()
                .eq(InspPlanSchedule::getPlanId, id).orderByAsc(InspPlanSchedule::getId)));
        detail.put("objectItems", objectItems);
        return detail;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspPlan createPlan(InspPlan input) {
        if (input == null) throw new ServiceException("计划信息不能为空");
        OperatorContext op = operator();
        LocalDateTime now = now();
        InspPlan plan = new InspPlan();
        plan.setPlanCode(StringUtils.hasText(input.getPlanCode())
                ? support.requireText(input.getPlanCode(), "计划编号", 64)
                : numberGenerator.next(InspConstants.NUMBER_PLAN, null));
        requireUniquePlanCode(plan.getPlanCode(), null);
        plan.setPlanName(support.requireText(input.getPlanName(), "计划名称", 128));
        String domain = InspConstants.DOMAIN_ADM;
        String usage = InspConstants.USAGE_INSPECTION;
        if (input.getTemplateId() != null) {
            InspTemplate template = libraryService.requireTemplate(input.getTemplateId());
            domain = template.getBusinessDomain();
            usage = template.getItemUsage() == null ? InspConstants.USAGE_INSPECTION : template.getItemUsage();
            plan.setTemplateId(template.getId());
        } else if (StringUtils.hasText(input.getBusinessDomain())) {
            domain = support.requireEnum(input.getBusinessDomain(), InspConstants.DOMAINS, "业务域");
        }
        plan.setBusinessDomain(domain);
        plan.setItemUsage(usage);
        plan.setScheduleMode(InspConstants.SCHEDULE_MODE_CALENDAR);
        LocalDate startDate = input.getStartDate() == null ? LocalDate.now() : input.getStartDate();
        if (input.getEndDate() != null && input.getEndDate().isBefore(startDate)) {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        plan.setStartDate(startDate);
        plan.setEndDate(input.getEndDate());
        if (input.getDefaultAssigneeId() != null) {
            objectPort.requireUser(input.getDefaultAssigneeId());
            plan.setDefaultAssigneeId(input.getDefaultAssigneeId());
        }
        plan.setOverduePolicy(support.normalizeEnum(input.getOverduePolicy(), InspConstants.OVERDUE_POLICIES,
                "逾期策略", InspConstants.OVERDUE_KEEP_OPEN));
        plan.setGenerationEnabled(support.flag(input.getGenerationEnabled(), 1, "是否自动生成任务"));
        plan.setStatus(InspConstants.PLAN_DRAFT);
        plan.setDescription(support.text(input.getDescription(), "计划说明", 500));
        plan.setCreateBy(op.getOperatorId());
        plan.setCreateTime(now);
        plan.setUpdateBy(op.getOperatorId());
        plan.setUpdateTime(now);
        planMapper.insert(plan);
        return plan;
    }

    @Transactional(rollbackFor = Exception.class)
    public InspPlan updatePlan(Long id, InspPlan input) {
        InspPlan existing = requirePlan(id);
        if (InspConstants.PLAN_CLOSED.equals(existing.getStatus())) {
            throw new ServiceException("已关闭计划不可修改");
        }
        if (input == null) throw new ServiceException("计划信息不能为空");
        OperatorContext op = operator();
        LocalDateTime now = now();
        if (InspConstants.PLAN_ACTIVE.equals(existing.getStatus())) {
            return updateActivePlan(existing, input, op, now);
        }
        // 草稿 / 暂停：全量可编辑
        String planName = input.getPlanName() != null
                ? support.requireText(input.getPlanName(), "计划名称", 128) : existing.getPlanName();
        Long templateId = input.getTemplateId();
        String domain = existing.getBusinessDomain();
        String usage = existing.getItemUsage() == null ? InspConstants.USAGE_INSPECTION : existing.getItemUsage();
        if (templateId != null) {
            InspTemplate template = libraryService.requireTemplate(templateId);
            domain = template.getBusinessDomain();
            usage = template.getItemUsage() == null ? InspConstants.USAGE_INSPECTION : template.getItemUsage();
        } else if (StringUtils.hasText(input.getBusinessDomain())) {
            domain = support.requireEnum(input.getBusinessDomain(), InspConstants.DOMAINS, "业务域");
        }
        LocalDate startDate = input.getStartDate() != null ? input.getStartDate()
                : (existing.getStartDate() == null ? LocalDate.now() : existing.getStartDate());
        LocalDate endDate = input.getEndDate();
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        Long defaultAssigneeId = input.getDefaultAssigneeId();
        if (defaultAssigneeId != null) {
            objectPort.requireUser(defaultAssigneeId);
        }
        String overduePolicy = support.normalizeEnum(input.getOverduePolicy(), InspConstants.OVERDUE_POLICIES,
                "逾期策略", existing.getOverduePolicy() == null ? InspConstants.OVERDUE_KEEP_OPEN : existing.getOverduePolicy());
        int generationEnabled = support.flag(input.getGenerationEnabled(),
                existing.getGenerationEnabled() == null ? 1 : existing.getGenerationEnabled(), "是否自动生成任务");
        String description = support.text(input.getDescription(), "计划说明", 500);
        planMapper.update(null, Wrappers.<InspPlan>lambdaUpdate()
                .eq(InspPlan::getId, id)
                .set(InspPlan::getPlanName, planName)
                .set(InspPlan::getTemplateId, templateId)
                .set(InspPlan::getBusinessDomain, domain)
                .set(InspPlan::getItemUsage, usage)
                .set(InspPlan::getScheduleMode, InspConstants.SCHEDULE_MODE_CALENDAR)
                .set(InspPlan::getStartDate, startDate)
                .set(InspPlan::getEndDate, endDate)
                .set(InspPlan::getDefaultAssigneeId, defaultAssigneeId)
                .set(InspPlan::getOverduePolicy, overduePolicy)
                .set(InspPlan::getGenerationEnabled, generationEnabled)
                .set(InspPlan::getDescription, description)
                .set(InspPlan::getUpdateBy, op.getOperatorId())
                .set(InspPlan::getUpdateTime, now));
        return requirePlan(id);
    }

    private InspPlan updateActivePlan(InspPlan existing, InspPlan input, OperatorContext op, LocalDateTime now) {
        if (input.getTemplateId() != null && !Objects.equals(input.getTemplateId(), existing.getTemplateId())) {
            throw new ServiceException("启用中的计划仅可修改名称、结束日期与备注");
        }
        if (input.getStartDate() != null && !Objects.equals(input.getStartDate(), existing.getStartDate())) {
            throw new ServiceException("启用中的计划仅可修改名称、结束日期与备注");
        }
        if (input.getDefaultAssigneeId() != null && !Objects.equals(input.getDefaultAssigneeId(), existing.getDefaultAssigneeId())) {
            throw new ServiceException("启用中的计划仅可修改名称、结束日期与备注");
        }
        if (input.getOverduePolicy() != null && !Objects.equals(support.upper(input.getOverduePolicy()), existing.getOverduePolicy())) {
            throw new ServiceException("启用中的计划仅可修改名称、结束日期与备注");
        }
        if (input.getGenerationEnabled() != null && !Objects.equals(input.getGenerationEnabled(), existing.getGenerationEnabled())) {
            throw new ServiceException("启用中的计划仅可修改名称、结束日期与备注");
        }
        if (StringUtils.hasText(input.getScheduleMode())
                && !InspConstants.SCHEDULE_MODE_CALENDAR.equals(support.upper(input.getScheduleMode()))) {
            throw new ServiceException("启用中的计划仅可修改名称、结束日期与备注");
        }
        String planName = input.getPlanName() != null
                ? support.requireText(input.getPlanName(), "计划名称", 128) : existing.getPlanName();
        LocalDate endDate = input.getEndDate() != null ? input.getEndDate() : existing.getEndDate();
        if (input.getEndDate() != null) {
            if (endDate.isBefore(LocalDate.now())) {
                throw new ServiceException("结束日期不能早于当天");
            }
            if (existing.getStartDate() != null && endDate.isBefore(existing.getStartDate())) {
                throw new ServiceException("结束日期不能早于开始日期");
            }
        }
        String description = input.getDescription() != null
                ? support.text(input.getDescription(), "计划说明", 500) : existing.getDescription();
        planMapper.update(null, Wrappers.<InspPlan>lambdaUpdate()
                .eq(InspPlan::getId, existing.getId())
                .set(InspPlan::getPlanName, planName)
                .set(InspPlan::getEndDate, endDate)
                .set(InspPlan::getDescription, description)
                .set(InspPlan::getUpdateBy, op.getOperatorId())
                .set(InspPlan::getUpdateTime, now));
        return requirePlan(existing.getId());
    }

    private void requireUniquePlanCode(String planCode, Long excludeId) {
        Long count = planMapper.selectCount(Wrappers.<InspPlan>lambdaQuery()
                .eq(InspPlan::getPlanCode, planCode)
                .ne(excludeId != null, InspPlan::getId, excludeId));
        if (count != null && count > 0) {
            throw new ServiceException("计划编号已存在：" + planCode);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, String targetStatus, String reason) {
        InspPlan plan = requirePlan(id);
        String target = support.requireEnum(targetStatus, InspConstants.PLAN_STATUSES, "目标状态");
        String from = plan.getStatus();
        if (target.equals(from)) {
            return;
        }
        boolean allowed = switch (from) {
            case InspConstants.PLAN_DRAFT -> InspConstants.PLAN_ACTIVE.equals(target)
                    || InspConstants.PLAN_CLOSED.equals(target);
            case InspConstants.PLAN_ACTIVE -> InspConstants.PLAN_SUSPENDED.equals(target)
                    || InspConstants.PLAN_CLOSED.equals(target);
            case InspConstants.PLAN_SUSPENDED -> InspConstants.PLAN_ACTIVE.equals(target)
                    || InspConstants.PLAN_CLOSED.equals(target);
            default -> false;
        };
        if (!allowed) {
            throw new ServiceException("计划状态不允许从 " + from + " 流转到 " + target);
        }
        if (InspConstants.PLAN_ACTIVE.equals(target)) {
            validatePlanActivation(plan);
        }
        OperatorContext op = operator();
        int rows = planMapper.update(null, Wrappers.<InspPlan>lambdaUpdate()
                .eq(InspPlan::getId, id).eq(InspPlan::getStatus, from)
                .set(InspPlan::getStatus, target)
                .set(InspPlan::getUpdateBy, op.getOperatorId())
                .set(InspPlan::getUpdateTime, now()));
        if (rows == 0) {
            throw new ServiceException("计划状态已被他人修改，请刷新后重试");
        }
        auditTrail.logStatus("INSP_PLAN", id, "BUSINESS", from, target, "PLAN_" + target, op, reason);
    }

    private void validatePlanActivation(InspPlan plan) {
        if (plan.getTemplateId() == null) {
            throw new ServiceException("请先为巡检计划选择巡检标准");
        }
        InspTemplate template = libraryService.requireTemplate(plan.getTemplateId());
        if (!InspConstants.TEMPLATE_ACTIVE.equals(template.getStatus())) {
            throw new ServiceException("巡检标准未启用，不能启用巡检计划");
        }
        List<InspPlanObject> objects = planObjectMapper.selectList(Wrappers.<InspPlanObject>lambdaQuery()
                .eq(InspPlanObject::getPlanId, plan.getId()).eq(InspPlanObject::getEnabled, 1));
        if (objects.isEmpty()) {
            throw new ServiceException("计划至少需要配置一个巡检对象才能启用");
        }
        String expectedType = objectTypeOf(template);
        for (InspPlanObject object : objects) {
            if (expectedType != null && !expectedType.equals(object.getObjectType())) {
                throw new ServiceException("巡检对象类型与巡检标准对象类型不一致：" + object.getObjectNameSnapshot());
            }
            Long assigneeId = object.getAssigneeId() != null ? object.getAssigneeId() : plan.getDefaultAssigneeId();
            if (assigneeId == null) {
                throw new ServiceException("巡检对象未指定执行人：" + object.getObjectNameSnapshot());
            }
            objectPort.requireUser(assigneeId);
        }
        List<InspPlanSchedule> schedules = scheduleMapper.selectList(Wrappers.<InspPlanSchedule>lambdaQuery()
                .eq(InspPlanSchedule::getPlanId, plan.getId()).eq(InspPlanSchedule::getEnabled, 1));
        if (schedules.size() != 1) {
            throw new ServiceException("巡检计划必须且只能配置一条启用的周期规则");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDate start = plan.getStartDate() == null ? now.toLocalDate() : plan.getStartDate();
        LocalDateTime next = nextExecutionAfter(schedules.get(0), start, plan.getEndDate(), now);
        if (next == null) {
            throw new ServiceException("周期规则在未来没有可执行的时刻，请调整周期或结束日期");
        }
    }

    private String objectTypeOf(InspTemplate template) {
        JsonNode node = support.readJson(template.getApplicableObjectTypes(), "适用对象类型");
        if (node != null && node.isArray() && !node.isEmpty()) {
            return node.get(0).asText();
        }
        return null;
    }

    private LocalDateTime nextExecutionAfter(InspPlanSchedule schedule, LocalDate planStart, LocalDate planEnd,
                                             LocalDateTime now) {
        LocalDate effStart = planStart;
        if (schedule.getEffectiveFrom() != null && (effStart == null || schedule.getEffectiveFrom().isAfter(effStart))) {
            effStart = schedule.getEffectiveFrom();
        }
        LocalDate effEnd = planEnd;
        if (schedule.getEffectiveTo() != null && (effEnd == null || schedule.getEffectiveTo().isBefore(effEnd))) {
            effEnd = schedule.getEffectiveTo();
        }
        if (effStart == null) effStart = now.toLocalDate();
        if (effEnd != null && effEnd.isBefore(effStart)) return null;
        LocalTime time = schedule.getExecutionTime() == null ? LocalTime.of(9, 0) : schedule.getExecutionTime();
        String type = support.upper(schedule.getScheduleType());
        if (type == null) return null;
        if ("INTERVAL".equals(type) && InspConstants.INTERVAL_HOUR.equals(support.upper(schedule.getIntervalUnit()))) {
            LocalDate base = schedule.getEffectiveFrom() != null ? schedule.getEffectiveFrom() : effStart;
            int interval = schedule.getIntervalValue() == null || schedule.getIntervalValue() <= 0 ? 1 : schedule.getIntervalValue();
            long stepMinutes = (long) interval * 60;
            LocalDateTime anchor = base.atTime(time);
            LocalDateTime candidate;
            if (anchor.isAfter(now)) {
                candidate = anchor;
            } else {
                long diff = java.time.Duration.between(anchor, now).toMinutes();
                candidate = anchor.plusMinutes((diff / stepMinutes + 1) * stepMinutes);
                if (!candidate.isAfter(now)) candidate = candidate.plusMinutes(stepMinutes);
            }
            LocalDateTime minStart = effStart.atStartOfDay();
            while (candidate.isBefore(minStart)) candidate = candidate.plusMinutes(stepMinutes);
            if (effEnd != null && candidate.toLocalDate().isAfter(effEnd)) return null;
            return candidate;
        }
        LocalDate firstDay = effStart.isBefore(now.toLocalDate()) ? now.toLocalDate() : effStart;
        int limitDays = 4000;
        if (effEnd != null) {
            long span = java.time.temporal.ChronoUnit.DAYS.between(firstDay, effEnd);
            if (span < 0) return null;
            limitDays = (int) Math.min(span, 4000);
        }
        for (int i = 0; i <= limitDays; i++) {
            LocalDate day = firstDay.plusDays(i);
            if (effEnd != null && day.isAfter(effEnd)) break;
            List<LocalTime> times = occurrencesOn(schedule, day);
            for (LocalTime t : times) {
                LocalDateTime dt = day.atTime(t);
                if (dt.isAfter(now)) return dt;
            }
        }
        return null;
    }

    @Transactional(rollbackFor = Exception.class)
    public void replacePlanObjects(Long planId, List<InspPlanObject> inputs) {
        InspPlan plan = requirePlan(planId);
        requireEditable(plan);
        OperatorContext op = operator();
        LocalDateTime now = now();
        String expectedType = null;
        if (plan.getTemplateId() != null) {
            InspTemplate template = libraryService.requireTemplate(plan.getTemplateId());
            expectedType = objectTypeOf(template);
        }
        List<InspPlanObject> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (InspPlanObject input : inputs == null ? List.<InspPlanObject>of() : inputs) {
            if (input == null) continue;
            String type = support.requireEnum(input.getObjectType(), InspConstants.OBJECT_TYPES, "对象类型");
            if (expectedType != null && !expectedType.equals(type)) {
                throw new ServiceException("巡检对象类型与巡检标准对象类型不一致");
            }
            if (input.getObjectId() == null) throw new ServiceException("巡检对象不能为空");
            InspObjectRow row = objectPort.requireObject(type, input.getObjectId());
            String uniqueKey = type + ":" + input.getObjectId();
            if (!seen.add(uniqueKey)) throw new ServiceException("计划对象重复：" + row.getName());
            if (input.getAssigneeId() != null) {
                objectPort.requireUser(input.getAssigneeId());
            }
            InspPlanObject object = new InspPlanObject();
            object.setPlanId(planId);
            object.setObjectType(type);
            object.setObjectId(input.getObjectId());
            object.setObjectCodeSnapshot(row.getCode());
            object.setObjectNameSnapshot(row.getName());
            object.setObjectLocationId(InspConstants.OBJECT_LOCATION.equals(type) ? input.getObjectId() : input.getObjectLocationId());
            object.setAssigneeId(input.getAssigneeId());
            object.setConfigSource(InspConstants.CONFIG_TEMPLATE);
            object.setEnabled(1);
            object.setEffectiveFrom(input.getEffectiveFrom());
            object.setEffectiveTo(input.getEffectiveTo());
            if (object.getEffectiveFrom() != null && object.getEffectiveTo() != null
                    && object.getEffectiveTo().isBefore(object.getEffectiveFrom())) {
                throw new ServiceException("对象有效期失效日期不能早于生效日期");
            }
            object.setCreateBy(op.getOperatorId());
            object.setCreateTime(now);
            object.setUpdateBy(op.getOperatorId());
            object.setUpdateTime(now);
            list.add(object);
        }
        List<InspPlanObject> oldObjects = planObjectMapper.selectList(Wrappers.<InspPlanObject>lambdaQuery()
                .eq(InspPlanObject::getPlanId, planId));
        for (InspPlanObject old : oldObjects) {
            planObjectItemMapper.delete(Wrappers.<InspPlanObjectItem>lambdaQuery()
                    .eq(InspPlanObjectItem::getPlanObjectId, old.getId()));
        }
        planObjectMapper.delete(Wrappers.<InspPlanObject>lambdaQuery().eq(InspPlanObject::getPlanId, planId));
        for (InspPlanObject object : list) {
            planObjectMapper.insert(object);
        }
    }

    private void requireEditable(InspPlan plan) {
        if (InspConstants.PLAN_CLOSED.equals(plan.getStatus())) {
            throw new ServiceException("已关闭计划不可修改配置");
        }
        if (InspConstants.PLAN_ACTIVE.equals(plan.getStatus())) {
            throw new ServiceException("启用中的计划请先暂停后再修改配置");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceSchedules(Long planId, List<InspPlanSchedule> inputs) {
        InspPlan plan = requirePlan(planId);
        requireEditable(plan);
        OperatorContext op = operator();
        LocalDateTime now = now();
        List<InspPlanSchedule> list = inputs == null ? List.of() : inputs.stream().filter(Objects::nonNull).toList();
        if (list.size() > 1) {
            throw new ServiceException("巡检计划仅支持一条周期规则");
        }
        Set<String> allowedTypes = Set.of("DAILY", "WEEKLY", "MONTHLY", "INTERVAL");
        List<InspPlanSchedule> rows = new ArrayList<>();
        for (InspPlanSchedule input : list) {
            String type = support.requireEnum(input.getScheduleType(), allowedTypes, "周期类型");
            InspPlanSchedule schedule = new InspPlanSchedule();
            schedule.setPlanId(planId);
            schedule.setScheduleType(type);
            if ("INTERVAL".equals(type)) {
                int value = input.getIntervalValue() == null ? 0 : input.getIntervalValue();
                if (value <= 0) throw new ServiceException("间隔值必须大于 0");
                String unit = support.normalizeEnum(input.getIntervalUnit(), InspConstants.INTERVAL_UNITS,
                        "间隔单位", InspConstants.INTERVAL_HOUR);
                if (InspConstants.INTERVAL_HOUR.equals(unit) && value > 168) {
                    throw new ServiceException("小时间隔不能超过 168 小时");
                }
                if (InspConstants.INTERVAL_DAY.equals(unit) && value > 365) {
                    throw new ServiceException("天间隔不能超过 365 天");
                }
                schedule.setIntervalValue(value);
                schedule.setIntervalUnit(unit);
            }
            if ("WEEKLY".equals(type)) {
                if (!StringUtils.hasText(input.getWeekdays())) throw new ServiceException("每周周期必须选择星期");
                validateIntArray(input.getWeekdays(), 1, 7, "星期");
                schedule.setWeekdays(support.toJson(distinctInts(input.getWeekdays())));
            }
            if ("MONTHLY".equals(type)) {
                if (!StringUtils.hasText(input.getMonthDays())) throw new ServiceException("每月周期必须选择日期");
                validateIntArray(input.getMonthDays(), 1, 31, "每月日期");
                schedule.setMonthDays(support.toJson(distinctInts(input.getMonthDays())));
            }
            schedule.setExecutionTime(input.getExecutionTime() == null ? LocalTime.of(9, 0) : input.getExecutionTime());
            schedule.setExecutionSlot(InspConstants.DEFAULT_SLOT);
            Integer grace = input.getGraceMinutes();
            if (grace == null) {
                grace = InspConstants.GRACE_DEFAULT_MINUTES;
            } else if (grace < InspConstants.GRACE_MIN_MINUTES || grace > InspConstants.GRACE_MAX_MINUTES) {
                throw new ServiceException("最晚完成时限应在 1~10080 分钟之间（最长 7 天）");
            }
            schedule.setGraceMinutes(grace);
            schedule.setTimezone(support.firstNonBlank(input.getTimezone(), "Asia/Shanghai"));
            LocalDate from = input.getEffectiveFrom() == null ? plan.getStartDate() : input.getEffectiveFrom();
            if (from == null) from = LocalDate.now();
            if (input.getEffectiveTo() != null && input.getEffectiveTo().isBefore(from)) {
                throw new ServiceException("规则失效日期不能早于生效日期");
            }
            if (plan.getEndDate() != null && from.isAfter(plan.getEndDate())) {
                throw new ServiceException("规则生效日期不能晚于计划结束日期");
            }
            schedule.setEffectiveFrom(from);
            schedule.setEffectiveTo(input.getEffectiveTo());
            schedule.setEnabled(1);
            schedule.setCreateBy(op.getOperatorId());
            schedule.setCreateTime(now);
            schedule.setUpdateBy(op.getOperatorId());
            schedule.setUpdateTime(now);
            rows.add(schedule);
        }
        scheduleMapper.delete(Wrappers.<InspPlanSchedule>lambdaQuery().eq(InspPlanSchedule::getPlanId, planId));
        for (InspPlanSchedule schedule : rows) {
            scheduleMapper.insert(schedule);
        }
    }

    private List<Integer> distinctInts(String json) {
        TreeSet<Integer> values = new TreeSet<>();
        JsonNode node = support.readJson(json, "排程配置");
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                values.add(item.asInt(-1));
            }
        }
        return new ArrayList<>(values);
    }

    private void validateIntArray(String json, int min, int max, String fieldName) {
        JsonNode node = support.readJson(json, fieldName);
        if (node == null || !node.isArray() || node.isEmpty()) {
            throw new ServiceException(fieldName + "必须是非空 JSON 数组");
        }
        for (JsonNode item : node) {
            int value = item.asInt(-1);
            if (value < min || value > max) {
                throw new ServiceException(fieldName + "取值必须在 " + min + "~" + max + " 之间");
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void replacePlanObjectItems(Long planObjectId, List<InspPlanObjectItem> inputs) {
        InspPlanObject object = planObjectId == null ? null : planObjectMapper.selectById(planObjectId);
        if (object == null) throw new ServiceException("计划对象不存在：" + planObjectId);
        InspPlan plan = requirePlan(object.getPlanId());
        requireEditable(plan);
        OperatorContext op = operator();
        LocalDateTime now = now();
        planObjectItemMapper.delete(Wrappers.<InspPlanObjectItem>lambdaQuery().eq(InspPlanObjectItem::getPlanObjectId, planObjectId));
        Set<Long> seen = new HashSet<>();
        for (InspPlanObjectItem input : inputs == null ? List.<InspPlanObjectItem>of() : inputs) {
            if (input == null) continue;
            InspItem item = libraryService.requireItem(input.getItemId());
            if (!seen.add(item.getId())) throw new ServiceException("计划对象项目重复：" + item.getItemName());
            InspPlanObjectItem row = new InspPlanObjectItem();
            row.setPlanObjectId(planObjectId);
            row.setItemId(item.getId());
            row.setConfigAction(support.normalizeEnum(input.getConfigAction(), InspConstants.CONFIG_ACTIONS, "配置动作",
                    InspConstants.ACTION_ADD));
            row.setSortNo(input.getSortNo() == null ? 0 : input.getSortNo());
            row.setIsRequired(support.flag(input.getIsRequired(), item.getIsRequired() == null ? 1 : item.getIsRequired(), "是否必填"));
            row.setAllowNa(support.flag(input.getAllowNa(), item.getAllowNa() == null ? 0 : item.getAllowNa(), "是否允许不适用"));
            row.setRequirePhoto(support.flag(input.getRequirePhoto(), 0, "是否要求照片"));
            row.setRequireRemark(support.flag(input.getRequireRemark(), 0, "是否要求备注"));
            row.setItemOverride(support.normalizeJson(input.getItemOverride(), "项目覆盖配置", 8000));
            row.setCreateBy(op.getOperatorId());
            row.setCreateTime(now);
            row.setUpdateBy(op.getOperatorId());
            row.setUpdateTime(now);
            planObjectItemMapper.insert(row);
        }
    }

    public static final class ResolvedItem {
        private final InspItem item;
        private final boolean required;
        private final boolean allowNa;
        private final boolean requirePhoto;
        private final boolean requireRemark;
        private final int sortNo;

        public ResolvedItem(InspItem item, boolean required, boolean allowNa,
                            boolean requirePhoto, boolean requireRemark, int sortNo) {
            this.item = item;
            this.required = required;
            this.allowNa = allowNa;
            this.requirePhoto = requirePhoto;
            this.requireRemark = requireRemark;
            this.sortNo = sortNo;
        }

        public InspItem getItem() { return item; }
        public boolean isRequired() { return required; }
        public boolean isAllowNa() { return allowNa; }
        public boolean isRequirePhoto() { return requirePhoto; }
        public boolean isRequireRemark() { return requireRemark; }
        public int getSortNo() { return sortNo; }
    }

    /** 生效项目解析：模板 → 对象配置覆盖 → 计划对象覆盖；所有项快照在任务生成时固化。 */
    public List<ResolvedItem> resolveItems(InspPlan plan, InspPlanObject planObject, LocalDate date) {
        InspObjectConfig objectConfig = libraryService.findActiveObjectConfig(plan.getBusinessDomain(),
                plan.getItemUsage(), planObject.getObjectType(), planObject.getObjectId(), date);
        Long templateId = planObject.getTemplateId() != null ? planObject.getTemplateId()
                : (objectConfig != null && objectConfig.getTemplateId() != null ? objectConfig.getTemplateId()
                : plan.getTemplateId());
        Map<Long, ResolvedItem> resolved = new LinkedHashMap<>();
        if (templateId != null) {
            List<InspTemplateItem> templateItems = templateItemMapper.selectList(Wrappers.<InspTemplateItem>lambdaQuery()
                    .eq(InspTemplateItem::getTemplateId, templateId).orderByAsc(InspTemplateItem::getSortNo));
            for (InspTemplateItem row : templateItems) {
                InspItem item = requireUsableItem(row.getItemId(), plan);
                resolved.put(item.getId(), new ResolvedItem(item,
                        flag(row.getIsRequired(), 1) == 1, flag(row.getAllowNa(), 0) == 1,
                        flag(row.getRequirePhoto(), 0) == 1, flag(row.getRequireRemark(), 0) == 1,
                        row.getSortNo() == null ? 0 : row.getSortNo()));
            }
        }
        if (objectConfig != null) {
            applyOverrides(resolved, plan, objectConfig.getId(), "object");
        }
        applyOverrides(resolved, plan, planObject.getId(), "plan_object");
        if (resolved.isEmpty()) {
            throw new ServiceException("计划对象无可用检查项目：" + planObject.getObjectNameSnapshot());
        }
        List<ResolvedItem> list = new ArrayList<>(resolved.values());
        list.sort(Comparator.comparingInt(ResolvedItem::getSortNo)
                .thenComparing(r -> r.getItem().getId()));
        return list;
    }

    /** 手动任务生效项目解析：模板 + 对象配置，不入计划对象覆盖。 */
    public List<ResolvedItem> resolveManualItems(String domain, String usage, String objectType, Long objectId,
                                                 Long templateId, List<Long> itemIds, LocalDate date) {
        InspPlan pseudoPlan = new InspPlan();
        pseudoPlan.setBusinessDomain(domain);
        pseudoPlan.setItemUsage(usage);
        pseudoPlan.setTemplateId(templateId);
        InspObjectConfig objectConfig = libraryService.findActiveObjectConfig(domain, usage, objectType, objectId, date);
        Long effectiveTemplate = templateId != null ? templateId
                : (objectConfig != null ? objectConfig.getTemplateId() : null);
        Map<Long, ResolvedItem> resolved = new LinkedHashMap<>();
        if (effectiveTemplate != null) {
            List<InspTemplateItem> templateItems = templateItemMapper.selectList(Wrappers.<InspTemplateItem>lambdaQuery()
                    .eq(InspTemplateItem::getTemplateId, effectiveTemplate).orderByAsc(InspTemplateItem::getSortNo));
            for (InspTemplateItem row : templateItems) {
                InspItem item = requireUsableItem(row.getItemId(), pseudoPlan);
                resolved.put(item.getId(), new ResolvedItem(item,
                        flag(row.getIsRequired(), 1) == 1, flag(row.getAllowNa(), 0) == 1,
                        flag(row.getRequirePhoto(), 0) == 1, flag(row.getRequireRemark(), 0) == 1,
                        row.getSortNo() == null ? 0 : row.getSortNo()));
            }
        }
        if (objectConfig != null) {
            applyOverrides(resolved, pseudoPlan, objectConfig.getId(), "object");
        }
        if (itemIds != null && !itemIds.isEmpty()) {
            Set<Long> allowed = new LinkedHashSet<>(itemIds);
            resolved.keySet().removeIf(id -> !allowed.contains(id));
            for (Long wanted : itemIds) {
                if (!resolved.containsKey(wanted)) {
                    InspItem item = requireUsableItem(wanted, pseudoPlan);
                    resolved.put(item.getId(), new ResolvedItem(item, true, false, false, false, 0));
                }
            }
        }
        if (resolved.isEmpty()) {
            throw new ServiceException("未找到可用的检查项目，请检查模板或对象配置");
        }
        List<ResolvedItem> list = new ArrayList<>(resolved.values());
        list.sort(Comparator.comparingInt(ResolvedItem::getSortNo).thenComparing(r -> r.getItem().getId()));
        return list;
    }

    private void applyOverrides(Map<Long, ResolvedItem> resolved, InspPlan plan, Long id, String scope) {
        List<OverrideRow> rows = new ArrayList<>();
        if ("object".equals(scope)) {
            for (InspObjectItem row : objectItemMapper.selectList(Wrappers.<InspObjectItem>lambdaQuery()
                    .eq(InspObjectItem::getObjectConfigId, id).orderByAsc(InspObjectItem::getSortNo))) {
                rows.add(new OverrideRow(row.getItemId(), row.getConfigAction(), row.getSortNo(), row.getIsRequired(),
                        row.getAllowNa(), row.getRequirePhoto(), row.getRequireRemark()));
            }
        } else {
            for (InspPlanObjectItem row : planObjectItemMapper.selectList(Wrappers.<InspPlanObjectItem>lambdaQuery()
                    .eq(InspPlanObjectItem::getPlanObjectId, id).orderByAsc(InspPlanObjectItem::getSortNo))) {
                rows.add(new OverrideRow(row.getItemId(), row.getConfigAction(), row.getSortNo(), row.getIsRequired(),
                        row.getAllowNa(), row.getRequirePhoto(), row.getRequireRemark()));
            }
        }
        for (OverrideRow row : rows) {
            String action = row.action == null ? InspConstants.ACTION_ADD : row.action.toUpperCase();
            if (InspConstants.ACTION_REMOVE.equals(action)) {
                resolved.remove(row.itemId);
                continue;
            }
            InspItem item = requireUsableItem(row.itemId, plan);
            ResolvedItem existing = resolved.get(item.getId());
            int sortNo = row.sortNo != null ? row.sortNo : (existing != null ? existing.getSortNo() : 0);
            boolean required = row.isRequired != null ? row.isRequired == 1 : (existing == null || existing.isRequired());
            boolean allowNa = row.allowNa != null ? row.allowNa == 1 : (existing != null && existing.isAllowNa());
            boolean requirePhoto = row.requirePhoto != null ? row.requirePhoto == 1 : (existing != null && existing.isRequirePhoto());
            boolean requireRemark = row.requireRemark != null ? row.requireRemark == 1 : (existing != null && existing.isRequireRemark());
            resolved.put(item.getId(), new ResolvedItem(item, required, allowNa, requirePhoto, requireRemark, sortNo));
        }
    }

    private InspItem requireUsableItem(Long itemId, InspPlan plan) {
        InspItem item = libraryService.requireItem(itemId);
        if (!InspConstants.STATUS_ACTIVE.equals(item.getStatus())) {
            throw new ServiceException("检查项目已停用：" + item.getItemName());
        }
        if (!Objects.equals(item.getBusinessDomain(), plan.getBusinessDomain())
                || !Objects.equals(item.getItemUsage(), plan.getItemUsage())) {
            throw new ServiceException("项目与计划业务域/用途不匹配：" + item.getItemName());
        }
        return item;
    }

    private int flag(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private static final class OverrideRow {
        private final Long itemId;
        private final String action;
        private final Integer sortNo;
        private final Integer isRequired;
        private final Integer allowNa;
        private final Integer requirePhoto;
        private final Integer requireRemark;

        private OverrideRow(Long itemId, String action, Integer sortNo, Integer isRequired, Integer allowNa,
                            Integer requirePhoto, Integer requireRemark) {
            this.itemId = itemId;
            this.action = action;
            this.sortNo = sortNo;
            this.isRequired = isRequired;
            this.allowNa = allowNa;
            this.requirePhoto = requirePhoto;
            this.requireRemark = requireRemark;
        }
    }

    /** 指定日期命中的执行时刻列表（HH:mm；INTERVAL HOUR 一天可能多次）。 */
    public List<LocalTime> occurrencesOn(InspPlanSchedule schedule, LocalDate date) {
        if (schedule == null || date == null) return List.of();
        if (schedule.getEffectiveFrom() != null && date.isBefore(schedule.getEffectiveFrom())) return List.of();
        if (schedule.getEffectiveTo() != null && date.isAfter(schedule.getEffectiveTo())) return List.of();
        String type = support.upper(schedule.getScheduleType());
        LocalTime time = schedule.getExecutionTime() == null ? LocalTime.of(9, 0) : schedule.getExecutionTime();
        if (type == null) return List.of();
        return switch (type) {
            case "DAILY" -> List.of(time);
            case "WEEKLY" -> containsInt(schedule.getWeekdays(), date.getDayOfWeek().getValue())
                    ? List.of(time) : List.of();
            case "MONTHLY" -> containsInt(schedule.getMonthDays(), date.getDayOfMonth())
                    ? List.of(time) : List.of();
            case "INTERVAL" -> occurrencesForInterval(schedule, date, time);
            case "ONCE" -> schedule.getEffectiveFrom() != null && date.equals(schedule.getEffectiveFrom())
                    ? List.of(time) : List.of();
            default -> List.of();
        };
    }

    private List<LocalTime> occurrencesForInterval(InspPlanSchedule schedule, LocalDate date, LocalTime time) {
        int interval = schedule.getIntervalValue() == null || schedule.getIntervalValue() <= 0
                ? 1 : schedule.getIntervalValue();
        String unit = support.upper(schedule.getIntervalUnit());
        if (InspConstants.INTERVAL_HOUR.equals(unit)) {
            LocalDate base = schedule.getEffectiveFrom() == null ? date : schedule.getEffectiveFrom();
            LocalDateTime anchor = base.atTime(time);
            LocalDateTime dayStart = date.atStartOfDay();
            LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
            long stepMinutes = (long) interval * 60;
            LocalDateTime cursor;
            if (!anchor.isBefore(dayStart)) {
                cursor = anchor;
            } else {
                long diff = java.time.Duration.between(anchor, dayStart).toMinutes();
                long k = diff <= 0 ? 0 : (diff + stepMinutes - 1) / stepMinutes;
                cursor = anchor.plusMinutes(k * stepMinutes);
                while (cursor.isBefore(dayStart)) cursor = cursor.plusMinutes(stepMinutes);
            }
            List<LocalTime> times = new ArrayList<>();
            while (cursor.isBefore(dayEnd)) {
                LocalTime t = cursor.toLocalTime().withSecond(0).withNano(0);
                if (!times.contains(t)) times.add(t);
                cursor = cursor.plusMinutes(stepMinutes);
            }
            times.sort(LocalTime::compareTo);
            return times;
        }
        LocalDate base = schedule.getEffectiveFrom() == null ? date : schedule.getEffectiveFrom();
        if (date.isBefore(base)) return List.of();
        long days = java.time.temporal.ChronoUnit.DAYS.between(base, date);
        return days % interval == 0 ? List.of(time) : List.of();
    }

    /** 指定日期命中的排程（含生效区间与日/周/月/间隔/单次规则）。 */
    public boolean scheduleMatches(InspPlanSchedule schedule, LocalDate date) {
        return !occurrencesOn(schedule, date).isEmpty();
    }

    private boolean containsInt(String json, int target) {
        if (!StringUtils.hasText(json)) return false;
        JsonNode node = support.readJson(json, "排程配置");
        if (node == null || !node.isArray()) return false;
        for (JsonNode item : node) {
            if (item.asInt(-1) == target) return true;
        }
        return false;
    }

    @Transactional(rollbackFor = Exception.class)
    public void softDeleteDraftPlan(Long id) {
        InspPlan plan = requirePlan(id);
        if (!InspConstants.PLAN_DRAFT.equals(plan.getStatus())) {
            throw new ServiceException("仅草稿计划可以删除");
        }
        List<InspPlanObject> objects = planObjectMapper.selectList(Wrappers.<InspPlanObject>lambdaQuery()
                .eq(InspPlanObject::getPlanId, id));
        for (InspPlanObject object : objects) {
            planObjectItemMapper.delete(Wrappers.<InspPlanObjectItem>lambdaQuery()
                    .eq(InspPlanObjectItem::getPlanObjectId, object.getId()));
        }
        planObjectMapper.delete(Wrappers.<InspPlanObject>lambdaQuery().eq(InspPlanObject::getPlanId, id));
        scheduleMapper.delete(Wrappers.<InspPlanSchedule>lambdaQuery().eq(InspPlanSchedule::getPlanId, id));
        planMapper.deleteById(id);
    }
}
