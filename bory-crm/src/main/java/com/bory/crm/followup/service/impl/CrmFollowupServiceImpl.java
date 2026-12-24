package com.bory.crm.followup.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.crm.common.domain.CrmAuditEntity;
import com.bory.crm.common.support.CrmCodeValidator;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.common.support.CrmOptionSets;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.followup.domain.CrmCustomerActivity;
import com.bory.crm.followup.domain.CrmCustomerActivityContact;
import com.bory.crm.followup.domain.CrmCustomerActivityEmployee;
import com.bory.crm.followup.domain.CrmFollowupPlan;
import com.bory.crm.followup.dto.CrmFollowupDtos;
import com.bory.crm.followup.mapper.CrmCustomerActivityContactMapper;
import com.bory.crm.followup.mapper.CrmCustomerActivityEmployeeMapper;
import com.bory.crm.followup.mapper.CrmCustomerActivityMapper;
import com.bory.crm.followup.mapper.CrmFollowupPlanMapper;
import com.bory.crm.followup.service.ICrmFollowupService;
import com.bory.crm.followup.vo.CrmActivityContactVO;
import com.bory.crm.followup.vo.CrmActivityEmployeeVO;
import com.bory.crm.followup.vo.CrmCustomerActivityVO;
import com.bory.crm.followup.vo.CrmFollowupPlanVO;
import com.bory.crm.followup.vo.CrmTimelineItemVO;

@Service
public class CrmFollowupServiceImpl implements ICrmFollowupService
{
    private static final String PERMISSION_READ = "crm:customer:list";
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String ACTIVITY_NORMAL = "NORMAL";
    private static final String ACTIVITY_VOIDED = "VOIDED";
    private static final String DEFAULT_PRIORITY = "NORMAL";
    private static final String DEFAULT_CONTACT_ROLE = "ATTENDEE";
    private static final String DEFAULT_EMPLOYEE_ROLE = "ATTENDEE";
    private static final int FLAG_NO = 0;
    private static final int FLAG_YES = 1;
    private static final int DEFAULT_TIMELINE_LIMIT = 200;
    private static final int MAX_TIMELINE_LIMIT = 1000;

    private final CrmFollowupPlanMapper planMapper;
    private final CrmCustomerActivityMapper activityMapper;
    private final CrmCustomerActivityContactMapper activityContactMapper;
    private final CrmCustomerActivityEmployeeMapper activityEmployeeMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerContactMapper customerContactMapper;
    private final CrmCompanyContext companyContext;
    private final CrmDataScopeSupport dataScopeSupport;
    private final CrmEmployeeValidator employeeValidator;
    private final CrmNumberService numberService;

    public CrmFollowupServiceImpl(CrmFollowupPlanMapper planMapper, CrmCustomerActivityMapper activityMapper,
            CrmCustomerActivityContactMapper activityContactMapper,
            CrmCustomerActivityEmployeeMapper activityEmployeeMapper, CrmCustomerMapper customerMapper,
            CrmCustomerContactMapper customerContactMapper, CrmCompanyContext companyContext,
            CrmDataScopeSupport dataScopeSupport, CrmEmployeeValidator employeeValidator,
            CrmNumberService numberService)
    {
        this.planMapper = planMapper;
        this.activityMapper = activityMapper;
        this.activityContactMapper = activityContactMapper;
        this.activityEmployeeMapper = activityEmployeeMapper;
        this.customerMapper = customerMapper;
        this.customerContactMapper = customerContactMapper;
        this.companyContext = companyContext;
        this.dataScopeSupport = dataScopeSupport;
        this.employeeValidator = employeeValidator;
        this.numberService = numberService;
    }

    @Override
    public IPage<CrmFollowupPlanVO> pagePlans(Page<CrmFollowupPlan> page, CrmFollowupDtos.PlanQuery query)
    {
        CrmFollowupDtos.PlanQuery effective = query == null ? new CrmFollowupDtos.PlanQuery() : query;
        dataScopeSupport.applyListScope(effective, "p", PERMISSION_READ);
        IPage<CrmFollowupPlan> result = planMapper.selectPlanPage(page, effective,
                companyContext.currentCompanyId());
        Map<Long, String> customerNames = loadCustomerNames(
                result.getRecords().stream().map(CrmFollowupPlan::getCustomerId).toList());
        Page<CrmFollowupPlanVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream()
                .map(plan -> CrmFollowupPlanVO.from(plan, customerNames.get(plan.getCustomerId())))
                .toList());
        return voPage;
    }

    @Override
    public CrmFollowupPlanVO getPlan(Long id)
    {
        Long companyId = companyContext.currentCompanyId();
        return toPlanVO(requireAccessiblePlan(id, companyId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmFollowupPlanVO createPlan(CrmFollowupDtos.PlanSaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("跟进计划参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmCustomer customer = requireAccessibleCustomer(request.customerId(), companyId);
        CrmFollowupPlan plan = new CrmFollowupPlan();
        plan.setId(IdWorker.getId());
        plan.setCompanyId(companyId);
        applyPlanFields(plan, request, customer, companyId);
        plan.setPlanStatus(STATUS_PENDING);
        plan.setPlanNo(numberService.next("CRM_FOLLOWUP_PLAN", plan.getId()));
        LocalDateTime now = LocalDateTime.now();
        prepareInsertAudit(plan, operatorId, now);
        plan.setVersion(1);
        planMapper.insert(plan);
        return toPlanVO(planMapper.selectById(plan.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmFollowupPlanVO updatePlan(Long id, CrmFollowupDtos.PlanSaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("跟进计划参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmFollowupPlan existing = requireAccessiblePlan(id, companyId);
        if (!STATUS_PENDING.equals(existing.getPlanStatus())
                && !STATUS_IN_PROGRESS.equals(existing.getPlanStatus()))
        {
            throw new ServiceException("已完成或已取消的计划不允许修改");
        }
        OptimisticLockUtils.requireVersion(request.version(), "跟进计划");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("跟进计划已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        if (!Objects.equals(existing.getCustomerId(), request.customerId()))
        {
            throw new ServiceException("不能修改跟进计划所属客户");
        }
        CrmCustomer customer = requireAccessibleCustomer(existing.getCustomerId(), companyId);
        applyPlanFields(existing, request, customer, companyId);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(LocalDateTime.now());
        existing.setVersion(request.version());
        int rows = planMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "跟进计划");
        return toPlanVO(planMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmFollowupPlanVO startPlan(Long id, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmFollowupPlan existing = requireAccessiblePlan(id, companyId);
        if (STATUS_IN_PROGRESS.equals(existing.getPlanStatus()))
        {
            throw new ServiceException("跟进计划已在处理中");
        }
        if (!STATUS_PENDING.equals(existing.getPlanStatus()))
        {
            throw new ServiceException("当前计划状态不允许开始处理");
        }
        LocalDateTime now = LocalDateTime.now();
        existing.setPlanStatus(STATUS_IN_PROGRESS);
        existing.setStartedAt(now);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        int rows = planMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "跟进计划");
        return toPlanVO(planMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmFollowupPlanVO completePlan(Long id, CrmFollowupDtos.PlanCompleteRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmFollowupPlan existing = requireAccessiblePlan(id, companyId);
        if (STATUS_COMPLETED.equals(existing.getPlanStatus()))
        {
            throw new ServiceException("跟进计划已完成");
        }
        if (STATUS_CANCELLED.equals(existing.getPlanStatus()))
        {
            throw new ServiceException("已取消的计划不允许完成");
        }
        boolean hasActivityId = request != null && request.activityId() != null;
        boolean hasNewActivity = request != null && request.activity() != null;
        if (hasActivityId && hasNewActivity)
        {
            throw new ServiceException("不能同时选择已有活动与新增活动");
        }
        LocalDateTime now = LocalDateTime.now();
        if (hasActivityId)
        {
            linkExistingActivity(existing, request.activityId(), companyId, operatorId, now);
        }
        else if (hasNewActivity)
        {
            CrmFollowupDtos.ActivitySaveRequest activityRequest = request.activity();
            if (!Objects.equals(existing.getCustomerId(), activityRequest.customerId()))
            {
                throw new ServiceException("活动与跟进计划的客户不一致");
            }
            CrmCustomer customer = requireCustomer(existing.getCustomerId(), companyId);
            createActivityInternal(activityRequest, operatorId, existing, customer, companyId, now);
        }
        else if (activityMapper.countNormalByPlan(existing.getId(), companyId) <= 0)
        {
            throw new ServiceException("完成计划必须关联或新增活动记录");
        }
        existing.setPlanStatus(STATUS_COMPLETED);
        existing.setCompletedAt(now);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        int rows = planMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "跟进计划");
        return toPlanVO(planMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmFollowupPlanVO cancelPlan(Long id, CrmFollowupDtos.PlanCancelRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmFollowupPlan existing = requireAccessiblePlan(id, companyId);
        if (STATUS_COMPLETED.equals(existing.getPlanStatus()))
        {
            throw new ServiceException("已完成的计划不允许取消");
        }
        if (STATUS_CANCELLED.equals(existing.getPlanStatus()))
        {
            throw new ServiceException("跟进计划已取消");
        }
        String reason = CrmCodeValidator.requireText(request == null ? null : request.cancelReason(), "取消原因");
        LocalDateTime now = LocalDateTime.now();
        existing.setPlanStatus(STATUS_CANCELLED);
        existing.setCancelledAt(now);
        existing.setCancelReason(reason);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        int rows = planMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "跟进计划");
        return toPlanVO(planMapper.selectById(id));
    }

    @Override
    public IPage<CrmCustomerActivityVO> pageActivities(Page<CrmCustomerActivity> page,
            CrmFollowupDtos.ActivityQuery query)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmFollowupDtos.ActivityQuery effective = query == null ? new CrmFollowupDtos.ActivityQuery() : query;
        dataScopeSupport.applyListScope(effective, "a", PERMISSION_READ);
        IPage<CrmCustomerActivity> result = activityMapper.selectActivityPage(page, effective, companyId);
        List<CrmCustomerActivity> records = result.getRecords();
        Map<Long, String> customerNames = loadCustomerNames(
                records.stream().map(CrmCustomerActivity::getCustomerId).toList());
        List<Long> activityIds = records.stream().map(CrmCustomerActivity::getId).toList();
        Map<Long, List<CrmActivityContactVO>> contactMap = loadContactVOs(activityIds, companyId);
        Map<Long, List<CrmActivityEmployeeVO>> employeeMap = loadEmployeeVOs(activityIds, companyId);
        Page<CrmCustomerActivityVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(records.stream()
                .map(activity -> CrmCustomerActivityVO.from(activity, customerNames.get(activity.getCustomerId()),
                        contactMap.getOrDefault(activity.getId(), List.of()),
                        employeeMap.getOrDefault(activity.getId(), List.of())))
                .toList());
        return voPage;
    }

    @Override
    public CrmCustomerActivityVO getActivity(Long id)
    {
        Long companyId = companyContext.currentCompanyId();
        return toActivityVO(requireAccessibleActivity(id, companyId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerActivityVO createActivity(CrmFollowupDtos.ActivitySaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("活动参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmCustomer customer = requireAccessibleCustomer(request.customerId(), companyId);
        LocalDateTime now = LocalDateTime.now();
        CrmCustomerActivity activity = createActivityInternal(request, operatorId, null, customer, companyId, now);
        return toActivityVO(activityMapper.selectById(activity.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerActivityVO updateActivity(Long id, CrmFollowupDtos.ActivitySaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("活动参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmCustomerActivity existing = requireAccessibleActivity(id, companyId);
        if (ACTIVITY_VOIDED.equals(existing.getActivityStatus()))
        {
            throw new ServiceException("作废活动不允许修改");
        }
        OptimisticLockUtils.requireVersion(request.version(), "活动记录");
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("活动记录已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        if (!Objects.equals(existing.getCustomerId(), request.customerId()))
        {
            throw new ServiceException("不能修改活动所属客户");
        }
        CrmCustomer customer = requireAccessibleCustomer(existing.getCustomerId(), companyId);
        CrmFollowupPlan plan = request.followupPlanId() == null ? null
                : validatePlanForActivity(request.followupPlanId(), customer, companyId);
        Long ownerEmployeeId = request.ownerEmployeeId() != null ? request.ownerEmployeeId()
                : existing.getOwnerEmployeeId();
        if (ownerEmployeeId == null)
        {
            throw new ServiceException("活动负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(ownerEmployeeId, "活动负责人");
        List<CrmCustomerActivityContact> contacts = buildContactRelations(id, request.contacts(), customer, companyId);
        List<CrmCustomerActivityEmployee> employees = buildEmployeeRelations(id, request.employees(), companyId);
        LocalDateTime now = LocalDateTime.now();
        existing.setFollowupPlanId(plan != null ? plan.getId() : null);
        existing.setOwnerEmployeeId(ownerEmployeeId);
        existing.setDeptId(request.deptId());
        applyActivityContentFields(existing, request);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        existing.setVersion(request.version());
        int rows = activityMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "活动记录");
        replaceActivityRelations(id, companyId, contacts, employees, operatorId, now);
        customerMapper.touchLastActivity(customer.getId(), companyId, existing.getActivityStartAt(), operatorId);
        return toActivityVO(activityMapper.selectById(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmCustomerActivityVO voidActivity(Long id, CrmFollowupDtos.VoidRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmCustomerActivity existing = requireAccessibleActivity(id, companyId);
        if (ACTIVITY_VOIDED.equals(existing.getActivityStatus()))
        {
            throw new ServiceException("活动记录已作废");
        }
        String reason = CrmCodeValidator.requireText(request == null ? null : request.voidReason(), "作废原因");
        LocalDateTime now = LocalDateTime.now();
        existing.setActivityStatus(ACTIVITY_VOIDED);
        existing.setVoidReason(reason);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        int rows = activityMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "活动记录");
        return toActivityVO(activityMapper.selectById(id));
    }

    @Override
    public List<CrmTimelineItemVO> timeline(Long customerId, Integer limit)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmCustomer customer = requireAccessibleCustomer(customerId, companyId);
        int max = resolveTimelineLimit(limit);
        List<CrmFollowupPlan> plans = planMapper.selectList(new LambdaQueryWrapper<CrmFollowupPlan>()
                .eq(CrmFollowupPlan::getCompanyId, companyId)
                .eq(CrmFollowupPlan::getCustomerId, customer.getId())
                .orderByDesc(CrmFollowupPlan::getPlannedStartAt));
        List<CrmCustomerActivity> activities = activityMapper.selectList(new LambdaQueryWrapper<CrmCustomerActivity>()
                .eq(CrmCustomerActivity::getCompanyId, companyId)
                .eq(CrmCustomerActivity::getCustomerId, customer.getId())
                .orderByDesc(CrmCustomerActivity::getActivityStartAt));
        List<Long> activityIds = activities.stream().map(CrmCustomerActivity::getId).toList();
        Map<Long, List<CrmActivityContactVO>> contactMap = loadContactVOs(activityIds, companyId);
        Map<Long, List<CrmActivityEmployeeVO>> employeeMap = loadEmployeeVOs(activityIds, companyId);
        List<CrmTimelineItemVO> items = new ArrayList<>();
        for (CrmFollowupPlan plan : plans)
        {
            items.add(CrmTimelineItemVO.plan(CrmFollowupPlanVO.from(plan, customer.getCustomerName())));
        }
        for (CrmCustomerActivity activity : activities)
        {
            items.add(CrmTimelineItemVO.activity(CrmCustomerActivityVO.from(activity, customer.getCustomerName(),
                    contactMap.getOrDefault(activity.getId(), List.of()),
                    employeeMap.getOrDefault(activity.getId(), List.of()))));
        }
        items.sort((left, right) -> {
            LocalDateTime leftTime = left.occurredAt();
            LocalDateTime rightTime = right.occurredAt();
            int compared;
            if (leftTime == null && rightTime == null)
            {
                compared = 0;
            }
            else if (leftTime == null)
            {
                compared = 1;
            }
            else if (rightTime == null)
            {
                compared = -1;
            }
            else
            {
                compared = rightTime.compareTo(leftTime);
            }
            if (compared != 0)
            {
                return compared;
            }
            Long leftId = left.itemId();
            Long rightId = right.itemId();
            return Long.compare(rightId == null ? 0L : rightId, leftId == null ? 0L : leftId);
        });
        if (items.size() > max)
        {
            return new ArrayList<>(items.subList(0, max));
        }
        return items;
    }

    private void linkExistingActivity(CrmFollowupPlan plan, Long activityId, Long companyId, Long operatorId,
            LocalDateTime now)
    {
        CrmCustomerActivity activity = activityMapper.selectById(activityId);
        if (activity == null || !companyId.equals(activity.getCompanyId()))
        {
            throw new ServiceException("活动记录不存在");
        }
        if (!Objects.equals(plan.getCustomerId(), activity.getCustomerId()))
        {
            throw new ServiceException("活动与跟进计划的客户不一致");
        }
        if (ACTIVITY_VOIDED.equals(activity.getActivityStatus()))
        {
            throw new ServiceException("作废活动不能用于完成计划");
        }
        if (activity.getFollowupPlanId() != null && !plan.getId().equals(activity.getFollowupPlanId()))
        {
            throw new ServiceException("活动已关联其他跟进计划");
        }
        if (activity.getFollowupPlanId() == null)
        {
            activity.setFollowupPlanId(plan.getId());
            activity.setUpdateBy(operatorId);
            activity.setUpdateTime(now);
            int rows = activityMapper.updateById(activity);
            OptimisticLockUtils.checkUpdated(rows, "活动记录");
        }
    }

    private CrmCustomerActivity createActivityInternal(CrmFollowupDtos.ActivitySaveRequest request, Long operatorId,
            CrmFollowupPlan forcedPlan, CrmCustomer customer, Long companyId, LocalDateTime now)
    {
        CrmFollowupPlan plan = forcedPlan;
        if (plan == null && request.followupPlanId() != null)
        {
            plan = validatePlanForActivity(request.followupPlanId(), customer, companyId);
        }
        else if (plan != null && request.followupPlanId() != null && !plan.getId().equals(request.followupPlanId()))
        {
            throw new ServiceException("活动关联的跟进计划与当前计划不一致");
        }
        Long ownerEmployeeId = request.ownerEmployeeId() != null ? request.ownerEmployeeId()
                : (plan != null ? plan.getOwnerEmployeeId() : null);
        if (ownerEmployeeId == null)
        {
            throw new ServiceException("活动负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(ownerEmployeeId, "活动负责人");
        Long deptId = request.deptId() != null ? request.deptId() : (plan != null ? plan.getDeptId() : null);
        Long activityId = IdWorker.getId();
        List<CrmCustomerActivityContact> contacts = buildContactRelations(activityId, request.contacts(), customer,
                companyId);
        List<CrmCustomerActivityEmployee> employees = buildEmployeeRelations(activityId, request.employees(), companyId);
        CrmCustomerActivity activity = new CrmCustomerActivity();
        activity.setId(activityId);
        activity.setCompanyId(companyId);
        activity.setCustomerId(customer.getId());
        activity.setFollowupPlanId(plan != null ? plan.getId() : null);
        activity.setOwnerEmployeeId(ownerEmployeeId);
        activity.setDeptId(deptId);
        applyActivityContentFields(activity, request);
        activity.setActivityStatus(ACTIVITY_NORMAL);
        activity.setVoidReason(null);
        activity.setActivityNo(numberService.next("CRM_CUSTOMER_ACTIVITY", activity.getId()));
        prepareInsertAudit(activity, operatorId, now);
        activity.setVersion(1);
        activityMapper.insert(activity);
        insertRelations(contacts, employees, operatorId, now);
        customerMapper.touchLastActivity(customer.getId(), companyId, activity.getActivityStartAt(), operatorId);
        return activity;
    }

    private void replaceActivityRelations(Long activityId, Long companyId,
            List<CrmCustomerActivityContact> contacts, List<CrmCustomerActivityEmployee> employees,
            Long operatorId, LocalDateTime now)
    {
        activityContactMapper.deleteByActivity(activityId, companyId);
        activityEmployeeMapper.deleteByActivity(activityId, companyId);
        insertRelations(contacts, employees, operatorId, now);
    }

    private void insertRelations(List<CrmCustomerActivityContact> contacts,
            List<CrmCustomerActivityEmployee> employees, Long operatorId, LocalDateTime now)
    {
        for (CrmCustomerActivityContact relation : contacts)
        {
            prepareInsertAudit(relation, operatorId, now);
            activityContactMapper.insert(relation);
        }
        for (CrmCustomerActivityEmployee relation : employees)
        {
            prepareInsertAudit(relation, operatorId, now);
            activityEmployeeMapper.insert(relation);
        }
    }

    private List<CrmCustomerActivityContact> buildContactRelations(Long activityId,
            List<CrmFollowupDtos.ActivityContactInput> inputs, CrmCustomer customer, Long companyId)
    {
        List<CrmCustomerActivityContact> rows = new ArrayList<>();
        if (inputs == null || inputs.isEmpty())
        {
            return rows;
        }
        Set<Long> seen = new HashSet<>();
        int primaryCount = 0;
        for (CrmFollowupDtos.ActivityContactInput input : inputs)
        {
            if (input == null || input.contactId() == null)
            {
                throw new ServiceException("参与联系人不能为空");
            }
            if (!seen.add(input.contactId()))
            {
                throw new ServiceException("参与联系人不能重复");
            }
            validateContactOfCustomer(input.contactId(), customer.getId(), companyId);
            String role = CrmCodeValidator.trimToNull(input.participantRole()) == null ? DEFAULT_CONTACT_ROLE
                    : CrmCodeValidator.requireAllowed(input.participantRole(), CrmOptionSets.ACTIVITY_CONTACT_ROLE,
                            "联系人参与角色");
            int primary = validateFlag(input.isPrimary(), "主要联系人标识", FLAG_NO);
            if (primary == FLAG_YES && ++primaryCount > 1)
            {
                throw new ServiceException("一次活动只能指定一名主要联系人");
            }
            CrmCustomerActivityContact row = new CrmCustomerActivityContact();
            row.setId(IdWorker.getId());
            row.setCompanyId(companyId);
            row.setActivityId(activityId);
            row.setContactId(input.contactId());
            row.setParticipantRole(role);
            row.setIsPrimary(primary);
            rows.add(row);
        }
        return rows;
    }

    private List<CrmCustomerActivityEmployee> buildEmployeeRelations(Long activityId,
            List<CrmFollowupDtos.ActivityEmployeeInput> inputs, Long companyId)
    {
        List<CrmCustomerActivityEmployee> rows = new ArrayList<>();
        if (inputs == null || inputs.isEmpty())
        {
            return rows;
        }
        Set<Long> seen = new HashSet<>();
        for (CrmFollowupDtos.ActivityEmployeeInput input : inputs)
        {
            if (input == null || input.employeeId() == null)
            {
                throw new ServiceException("参与员工不能为空");
            }
            if (!seen.add(input.employeeId()))
            {
                throw new ServiceException("参与员工不能重复");
            }
            employeeValidator.requireActiveEmployee(input.employeeId(), "参与员工");
            String role = CrmCodeValidator.trimToNull(input.participantRole()) == null ? DEFAULT_EMPLOYEE_ROLE
                    : CrmCodeValidator.requireAllowed(input.participantRole(), CrmOptionSets.ACTIVITY_EMPLOYEE_ROLE,
                            "员工参与角色");
            CrmCustomerActivityEmployee row = new CrmCustomerActivityEmployee();
            row.setId(IdWorker.getId());
            row.setCompanyId(companyId);
            row.setActivityId(activityId);
            row.setEmployeeId(input.employeeId());
            row.setParticipantRole(role);
            rows.add(row);
        }
        return rows;
    }

    private void applyPlanFields(CrmFollowupPlan plan, CrmFollowupDtos.PlanSaveRequest request, CrmCustomer customer,
            Long companyId)
    {
        if (request.plannedStartAt() == null)
        {
            throw new ServiceException("计划开始时间不能为空");
        }
        if (request.plannedEndAt() != null && request.plannedEndAt().isBefore(request.plannedStartAt()))
        {
            throw new ServiceException("计划结束时间不能早于计划开始时间");
        }
        if (request.contactId() != null)
        {
            validateContactOfCustomer(request.contactId(), customer.getId(), companyId);
        }
        if (request.sourceActivityId() != null)
        {
            validateSourceActivity(request.sourceActivityId(), customer.getId(), companyId);
        }
        if (request.ownerEmployeeId() == null)
        {
            throw new ServiceException("计划负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(request.ownerEmployeeId(), "计划负责人");
        String planType = CrmCodeValidator.requireAllowed(request.planType(), CrmOptionSets.PLAN_TYPE, "计划类型");
        String planTitle = CrmCodeValidator.requireText(request.planTitle(), "计划标题");
        String priority = CrmCodeValidator.trimToNull(request.priority()) == null ? DEFAULT_PRIORITY
                : CrmCodeValidator.requireAllowed(request.priority(), CrmOptionSets.PLAN_PRIORITY, "优先级");
        int remindEnabled = validateFlag(request.remindEnabled(), "提醒启用标识", FLAG_YES);
        plan.setCustomerId(customer.getId());
        plan.setContactId(request.contactId());
        plan.setOwnerEmployeeId(request.ownerEmployeeId());
        plan.setDeptId(request.deptId());
        plan.setSourceActivityId(request.sourceActivityId());
        plan.setPlanType(planType);
        plan.setPlanTitle(planTitle);
        plan.setPlannedStartAt(request.plannedStartAt());
        plan.setPlannedEndAt(request.plannedEndAt());
        plan.setRemindEnabled(remindEnabled);
        plan.setRemindAt(remindEnabled == FLAG_YES ? request.remindAt() : null);
        plan.setPriority(priority);
        plan.setPlanContent(CrmCodeValidator.trimToNull(request.planContent()));
        plan.setRemarks(CrmCodeValidator.trimToNull(request.remarks()));
    }

    private void applyActivityContentFields(CrmCustomerActivity activity, CrmFollowupDtos.ActivitySaveRequest request)
    {
        if (request.activityStartAt() == null)
        {
            throw new ServiceException("活动开始时间不能为空");
        }
        if (request.activityEndAt() != null && request.activityEndAt().isBefore(request.activityStartAt()))
        {
            throw new ServiceException("活动结束时间不能早于活动开始时间");
        }
        if (request.durationMinutes() != null && request.durationMinutes() < 0)
        {
            throw new ServiceException("活动时长不能为负数");
        }
        activity.setActivityType(CrmCodeValidator.requireAllowed(request.activityType(), CrmOptionSets.ACTIVITY_TYPE,
                "活动类型"));
        activity.setActivityDirection(CrmCodeValidator.optionalAllowed(request.activityDirection(),
                CrmOptionSets.ACTIVITY_DIRECTION, "活动方向"));
        activity.setSubject(CrmCodeValidator.requireText(request.subject(), "活动主题"));
        activity.setActivityStartAt(request.activityStartAt());
        activity.setActivityEndAt(request.activityEndAt());
        activity.setDurationMinutes(request.durationMinutes());
        activity.setActivityLocation(CrmCodeValidator.trimToNull(request.activityLocation()));
        activity.setActivityContent(CrmCodeValidator.requireText(request.activityContent(), "活动内容"));
        activity.setActivityResult(CrmCodeValidator.trimToNull(request.activityResult()));
        activity.setNextAction(CrmCodeValidator.trimToNull(request.nextAction()));
        activity.setNextFollowupAt(request.nextFollowupAt());
    }

    private void validateContactOfCustomer(Long contactId, Long customerId, Long companyId)
    {
        CrmCustomerContact contact = customerContactMapper.selectById(contactId);
        if (contact == null || !companyId.equals(contact.getCompanyId())
                || !customerId.equals(contact.getCustomerId()))
        {
            throw new ServiceException("联系人不存在或不属于该客户");
        }
    }

    private void validateSourceActivity(Long sourceActivityId, Long customerId, Long companyId)
    {
        CrmCustomerActivity activity = activityMapper.selectById(sourceActivityId);
        if (activity == null || !companyId.equals(activity.getCompanyId())
                || !customerId.equals(activity.getCustomerId()))
        {
            throw new ServiceException("来源活动不存在或不属于该客户");
        }
        if (ACTIVITY_VOIDED.equals(activity.getActivityStatus()))
        {
            throw new ServiceException("作废活动不能作为计划来源");
        }
    }

    private CrmFollowupPlan validatePlanForActivity(Long planId, CrmCustomer customer, Long companyId)
    {
        CrmFollowupPlan plan = planMapper.selectById(planId);
        if (plan == null || !companyId.equals(plan.getCompanyId()))
        {
            throw new ServiceException("跟进计划不存在");
        }
        if (!Objects.equals(customer.getId(), plan.getCustomerId()))
        {
            throw new ServiceException("活动与跟进计划的客户不一致");
        }
        if (STATUS_CANCELLED.equals(plan.getPlanStatus()))
        {
            throw new ServiceException("已取消的跟进计划不能关联活动");
        }
        return plan;
    }

    private CrmFollowupPlan requireAccessiblePlan(Long id, Long companyId)
    {
        CrmFollowupPlan plan = planMapper.selectById(id);
        if (plan == null || !companyId.equals(plan.getCompanyId()))
        {
            throw new ServiceException("跟进计划不存在");
        }
        dataScopeSupport.assertAccessible(companyId, plan.getDeptId(), plan.getOwnerEmployeeId(), PERMISSION_READ);
        return plan;
    }

    private CrmCustomerActivity requireAccessibleActivity(Long id, Long companyId)
    {
        CrmCustomerActivity activity = activityMapper.selectById(id);
        if (activity == null || !companyId.equals(activity.getCompanyId()))
        {
            throw new ServiceException("活动记录不存在");
        }
        dataScopeSupport.assertAccessible(companyId, activity.getDeptId(), activity.getOwnerEmployeeId(),
                PERMISSION_READ);
        return activity;
    }

    private CrmCustomer requireAccessibleCustomer(Long customerId, Long companyId)
    {
        CrmCustomer customer = requireCustomer(customerId, companyId);
        dataScopeSupport.assertAccessible(companyId, customer.getDeptId(), customer.getOwnerEmployeeId(),
                PERMISSION_READ);
        return customer;
    }

    private CrmCustomer requireCustomer(Long customerId, Long companyId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户不能为空");
        }
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null || !companyId.equals(customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在");
        }
        return customer;
    }

    private CrmFollowupPlanVO toPlanVO(CrmFollowupPlan plan)
    {
        if (plan == null)
        {
            return null;
        }
        String customerName = null;
        if (plan.getCustomerId() != null)
        {
            CrmCustomer customer = customerMapper.selectById(plan.getCustomerId());
            if (customer != null)
            {
                customerName = customer.getCustomerName();
            }
        }
        return CrmFollowupPlanVO.from(plan, customerName);
    }

    private CrmCustomerActivityVO toActivityVO(CrmCustomerActivity activity)
    {
        if (activity == null)
        {
            return null;
        }
        Long companyId = activity.getCompanyId();
        String customerName = null;
        if (activity.getCustomerId() != null)
        {
            CrmCustomer customer = customerMapper.selectById(activity.getCustomerId());
            if (customer != null)
            {
                customerName = customer.getCustomerName();
            }
        }
        Map<Long, List<CrmActivityContactVO>> contactMap = loadContactVOs(List.of(activity.getId()), companyId);
        Map<Long, List<CrmActivityEmployeeVO>> employeeMap = loadEmployeeVOs(List.of(activity.getId()), companyId);
        return CrmCustomerActivityVO.from(activity, customerName,
                contactMap.getOrDefault(activity.getId(), List.of()),
                employeeMap.getOrDefault(activity.getId(), List.of()));
    }

    private Map<Long, String> loadCustomerNames(Collection<Long> customerIds)
    {
        Map<Long, String> names = new HashMap<>();
        Set<Long> distinct = customerIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinct.isEmpty())
        {
            return names;
        }
        for (CrmCustomer customer : customerMapper.selectBatchIds(distinct))
        {
            names.put(customer.getId(), customer.getCustomerName());
        }
        return names;
    }

    private Map<Long, List<CrmActivityContactVO>> loadContactVOs(List<Long> activityIds, Long companyId)
    {
        Map<Long, List<CrmActivityContactVO>> result = new HashMap<>();
        if (activityIds == null || activityIds.isEmpty())
        {
            return result;
        }
        List<CrmCustomerActivityContact> rows = activityContactMapper.selectList(
                new LambdaQueryWrapper<CrmCustomerActivityContact>()
                        .eq(CrmCustomerActivityContact::getCompanyId, companyId)
                        .in(CrmCustomerActivityContact::getActivityId, activityIds)
                        .orderByDesc(CrmCustomerActivityContact::getIsPrimary)
                        .orderByAsc(CrmCustomerActivityContact::getId));
        for (CrmCustomerActivityContact row : rows)
        {
            result.computeIfAbsent(row.getActivityId(), key -> new ArrayList<>())
                    .add(CrmActivityContactVO.from(row));
        }
        return result;
    }

    private Map<Long, List<CrmActivityEmployeeVO>> loadEmployeeVOs(List<Long> activityIds, Long companyId)
    {
        Map<Long, List<CrmActivityEmployeeVO>> result = new HashMap<>();
        if (activityIds == null || activityIds.isEmpty())
        {
            return result;
        }
        List<CrmCustomerActivityEmployee> rows = activityEmployeeMapper.selectList(
                new LambdaQueryWrapper<CrmCustomerActivityEmployee>()
                        .eq(CrmCustomerActivityEmployee::getCompanyId, companyId)
                        .in(CrmCustomerActivityEmployee::getActivityId, activityIds)
                        .orderByAsc(CrmCustomerActivityEmployee::getId));
        for (CrmCustomerActivityEmployee row : rows)
        {
            result.computeIfAbsent(row.getActivityId(), key -> new ArrayList<>())
                    .add(CrmActivityEmployeeVO.from(row));
        }
        return result;
    }

    private int resolveTimelineLimit(Integer limit)
    {
        if (limit == null || limit <= 0)
        {
            return DEFAULT_TIMELINE_LIMIT;
        }
        return Math.min(limit, MAX_TIMELINE_LIMIT);
    }

    private int validateFlag(Integer value, String label, int defaultValue)
    {
        if (value == null)
        {
            return defaultValue;
        }
        if (value != FLAG_NO && value != FLAG_YES)
        {
            throw new ServiceException(label + "仅支持0或1");
        }
        return value;
    }

    private void prepareInsertAudit(CrmAuditEntity entity, Long operatorId, LocalDateTime now)
    {
        entity.setCreateBy(operatorId);
        entity.setCreateTime(now);
        entity.setUpdateBy(operatorId);
        entity.setUpdateTime(now);
        entity.setDelFlag("0");
    }
}
