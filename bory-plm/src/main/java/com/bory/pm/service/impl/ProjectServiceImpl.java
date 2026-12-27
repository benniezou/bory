package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.constant.Constants;
import com.bory.common.constant.HttpStatus;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.constant.UserConstants;
import com.bory.material.domain.Material;
import com.bory.material.service.IMaterialService;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.Project;
import com.bory.pm.domain.ProjectBudget;
import com.bory.pm.domain.ProjectCostRecord;
import com.bory.pm.domain.ProjectDeliverable;
import com.bory.pm.domain.ProjectIssue;
import com.bory.pm.domain.ProjectMember;
import com.bory.pm.domain.ProjectStatusLog;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.dto.ProjectStatusDTO;
import com.bory.pm.domain.event.ProjectLifecycleEvent;
import com.bory.pm.domain.vo.ProjectOverviewVO;
import com.bory.pm.mapper.ProjectBudgetMapper;
import com.bory.pm.mapper.ProjectCostRecordMapper;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.mapper.ProjectIssueMapper;
import com.bory.pm.mapper.ProjectMapper;
import com.bory.pm.mapper.ProjectMemberMapper;
import com.bory.pm.mapper.ProjectStatusLogMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.service.IProjectService;
import com.bory.pm.service.CustomerLookup;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IRoleService;
import com.bory.system.service.IUserService;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 项目主档服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class ProjectServiceImpl implements IProjectService
{
    private final ProjectMapper projectMapper;
    private final ProjectStatusLogMapper statusLogMapper;
    private final ProjectTaskMapper taskMapper;
    private final ProjectMemberMapper memberMapper;
    private final ProjectIssueMapper issueMapper;
    private final ProjectDeliverableMapper deliverableMapper;
    private final ProjectCostRecordMapper costRecordMapper;
    private final ProjectBudgetMapper budgetMapper;
    private final CustomerLookup customerLookup;
    private final IMaterialService materialService;
    private final IUserService userService;
    private final IRoleService roleService;
    private final BusinessNumberService businessNumberService;

    @Autowired(required = false)
    private com.bory.common.event.BoryDomainEventBus eventBus;

    public ProjectServiceImpl(ProjectMapper projectMapper,
                                ProjectStatusLogMapper statusLogMapper,
                                ProjectTaskMapper taskMapper,
                                ProjectMemberMapper memberMapper,
                                ProjectIssueMapper issueMapper,
                                ProjectDeliverableMapper deliverableMapper,
                                ProjectCostRecordMapper costRecordMapper,
                                ProjectBudgetMapper budgetMapper,
                                CustomerLookup customerLookup,
                                IMaterialService materialService,
                                IUserService userService,
                                IRoleService roleService,
                                BusinessNumberService businessNumberService)
    {
        this.projectMapper = projectMapper;
        this.statusLogMapper = statusLogMapper;
        this.taskMapper = taskMapper;
        this.memberMapper = memberMapper;
        this.issueMapper = issueMapper;
        this.deliverableMapper = deliverableMapper;
        this.costRecordMapper = costRecordMapper;
        this.budgetMapper = budgetMapper;
        this.customerLookup = customerLookup;
        this.materialService = materialService;
        this.userService = userService;
        this.roleService = roleService;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<Project> pageProjects(Page<Project> page, Project query)
    {
        LambdaQueryWrapper<Project> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.like(StringUtils.hasText(query.getProjectNo()), Project::getProjectNo, query.getProjectNo())
                    .like(StringUtils.hasText(query.getProjectName()), Project::getProjectName, query.getProjectName())
                    .eq(StringUtils.hasText(query.getStatus()), Project::getStatus, query.getStatus())
                    .eq(query.getCustomerId() != null, Project::getCustomerId, query.getCustomerId())
                    .eq(query.getOwnerUserId() != null, Project::getOwnerUserId, query.getOwnerUserId())
                    .eq(StringUtils.hasText(query.getProjectTypeCode()), Project::getProjectTypeCode, query.getProjectTypeCode())
                    .eq(StringUtils.hasText(query.getPriority()), Project::getPriority, query.getPriority());
        }
        Long userId = SecurityUtils.getUserId();
        if (!hasAllProjectDataScope(userId))
        {
            // 非管理员/非全量数据权限：仅本人负责或本人在项（ACTIVE 成员）的项目
            wrapper.and(w -> w.eq(Project::getOwnerUserId, userId)
                    .or()
                    .inSql(Project::getId,
                            "select project_id from pm_project_member where user_id = " + userId
                                    + " and member_status = 'ACTIVE' and is_deleted = 0"));
        }
        wrapper.orderByDesc(Project::getGmtCreate);
        return projectMapper.selectPage(page, wrapper);
    }

    @Override
    public IPage<Project> pageMyProjects(Page<Project> page, Project query, Long userId)
    {
        LambdaQueryWrapper<Project> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.like(StringUtils.hasText(query.getProjectName()), Project::getProjectName, query.getProjectName())
                    .eq(StringUtils.hasText(query.getStatus()), Project::getStatus, query.getStatus());
        }
        wrapper.and(w -> w.eq(Project::getOwnerUserId, userId)
                        .or()
                        .inSql(Project::getId,
                                "select project_id from pm_project_member where user_id = " + userId
                                        + " and member_status = 'ACTIVE' and is_deleted = 0"))
                .orderByDesc(Project::getGmtCreate);
        return projectMapper.selectPage(page, wrapper);
    }

    @Override
    public boolean canReadProject(Long projectId)
    {
        if (projectId == null)
        {
            return false;
        }
        Long userId = SecurityUtils.getUserId();
        if (hasAllProjectDataScope(userId))
        {
            return true;
        }
        Project project = projectMapper.selectById(projectId);
        if (project == null)
        {
            return false;
        }
        return hasProjectAccess(project, userId);
    }

    @Override
    public boolean canWriteProject(Long projectId)
    {
        // BORY-12-0331：写侧与读侧同口径（管理员/全量数据权限、负责人、ACTIVE 成员）
        return canReadProject(projectId);
    }

    @Override
    public void requireProjectWriteAccess(Long projectId)
    {
        if (!canWriteProject(projectId))
        {
            throw new ServiceException("无权操作该项目", HttpStatus.FORBIDDEN);
        }
    }

    @Override
    public void requireProjectReadAccess(Long projectId)
    {
        if (!canReadProject(projectId))
        {
            throw new ServiceException("无权访问该项目", HttpStatus.FORBIDDEN);
        }
    }

    /** 负责人或 ACTIVE 成员（不含管理员/全量数据权限判定，由调用方处理） */
    private boolean hasProjectAccess(Project project, Long userId)
    {
        if (Objects.equals(project.getOwnerUserId(), userId))
        {
            return true;
        }
        LambdaQueryWrapper<ProjectMember> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectMember::getProjectId, project.getId())
                .eq(ProjectMember::getUserId, userId)
                .eq(ProjectMember::getMemberStatus, ProjectConstants.MEMBER_ACTIVE);
        return memberMapper.selectCount(wrapper) > 0;
    }

    /** 写侧归属守卫：非管理员/全量数据权限时，要求负责人或 ACTIVE 成员，否则抛 403 */
    private void requireProjectParticipant(Project project)
    {
        Long userId = SecurityUtils.getUserId();
        if (!hasAllProjectDataScope(userId) && !hasProjectAccess(project, userId))
        {
            throw new ServiceException("无权操作该项目：「" + project.getProjectName() + "」", HttpStatus.FORBIDDEN);
        }
    }

    @Override
    public List<Long> listReadableProjectIds()
    {
        Long userId = SecurityUtils.getUserId();
        if (hasAllProjectDataScope(userId))
        {
            return null;
        }
        List<Long> projectIds = new ArrayList<>();
        LambdaQueryWrapper<Project> ownerWrapper = Wrappers.lambdaQuery();
        ownerWrapper.select(Project::getId)
                .eq(Project::getOwnerUserId, userId);
        for (Project project : projectMapper.selectList(ownerWrapper))
        {
            projectIds.add(project.getId());
        }
        LambdaQueryWrapper<ProjectMember> memberWrapper = Wrappers.lambdaQuery();
        memberWrapper.select(ProjectMember::getProjectId)
                .eq(ProjectMember::getUserId, userId)
                .eq(ProjectMember::getMemberStatus, ProjectConstants.MEMBER_ACTIVE);
        for (ProjectMember member : memberMapper.selectList(memberWrapper))
        {
            if (!projectIds.contains(member.getProjectId()))
            {
                projectIds.add(member.getProjectId());
            }
        }
        return projectIds;
    }

    /** 管理员或任一角色为全部数据权限时不受项目级数据范围限制 */
    private boolean hasAllProjectDataScope(Long userId)
    {
        if (userId == null)
        {
            return false;
        }
        if (SecurityUtils.isAdmin(userId))
        {
            return true;
        }
        List<Long> roleIds = roleService.selectRoleListByUserId(userId);
        if (roleIds == null || roleIds.isEmpty())
        {
            return false;
        }
        for (Long roleId : roleIds)
        {
            Role role = roleService.selectRoleById(roleId);
            if (role != null && Constants.Dept.DATA_SCOPE_ALL.equals(role.getDataScope()))
            {
                return true;
            }
        }
        return false;
    }

    @Override
    public Project getProjectById(Long id)
    {
        Project project = projectMapper.selectById(id);
        if (project == null)
        {
            throw new ServiceException("项目不存在或已删除");
        }
        return project;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProject(Project project)
    {
        if (project == null || !StringUtils.hasText(project.getProjectName()))
        {
            throw new ServiceException("项目名称不能为空");
        }
        if (project.getCustomerId() == null)
        {
            throw new ServiceException("项目必须关联客户");
        }
        if (project.getPlanStartDate() != null && project.getPlanEndDate() != null
                && project.getPlanEndDate().isBefore(project.getPlanStartDate()))
        {
            throw new ServiceException("计划结束日期不能早于计划开始日期");
        }
        CustomerLookup.CustomerSnapshot customer = customerLookup.findById(project.getCustomerId());
        if (customer == null)
        {
            throw new ServiceException("客户不存在或已停用");
        }
        project.setCustomerCode(customer.customerCode());
        project.setCustomerName(customer.customerName());
        if (project.getProductId() != null)
        {
            Material material = materialService.selectMaterialById(project.getProductId());
            if (material == null)
            {
                throw new ServiceException("项目产品物料不存在");
            }
            project.setProductCode(material.getMaterialCode());
            project.setProductName(material.getMaterialName());
        }
        if (project.getOwnerUserId() != null)
        {
            User owner = userService.selectUserById(project.getOwnerUserId());
            if (owner == null || "2".equals(owner.getIsDeleted()))
            {
                throw new ServiceException("项目负责人不存在");
            }
            if (!UserConstants.NORMAL.equals(owner.getStatus()))
            {
                throw new ServiceException("项目负责人已停用");
            }
            project.setOwnerDeptId(owner.getDeptId());
        }
        if (project.getCompanyId() == null)
        {
            project.setCompanyId(ProjectConstants.DEFAULT_COMPANY_ID);
        }
        if (!StringUtils.hasText(project.getBaseCurrency()))
        {
            project.setBaseCurrency("CNY");
        }
        if (!StringUtils.hasText(project.getProjectTypeCode()))
        {
            project.setProjectTypeCode("GENERAL");
        }
        if (!StringUtils.hasText(project.getProjectSource()))
        {
            project.setProjectSource("CUSTOMER");
        }
        if (!StringUtils.hasText(project.getPriority()))
        {
            project.setPriority("NORMAL");
        }
        project.setId(null);
        project.setProjectNo(businessNumberService.generate(ProjectConstants.NUMBER_PROJECT, Map.of()));
        project.setStatus(ProjectConstants.PROJECT_DRAFT);
        project.setClosureStatus(ProjectConstants.CLOSURE_NOT_STARTED);
        project.setProgressPercent(BigDecimal.ZERO);
        projectMapper.insert(project);
        writeStatusLog(project.getId(), null, ProjectConstants.PROJECT_DRAFT, ProjectConstants.ACTION_CREATE, "创建项目");
        return project.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateProject(Project project)
    {
        if (project == null || project.getId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        OptimisticLockUtils.requireVersion(project.getVersion(), "项目");
        Project existing = getProjectById(project.getId());
        requireProjectParticipant(existing);
        if (ProjectConstants.PROJECT_CLOSED.equals(existing.getStatus())
                || ProjectConstants.PROJECT_CANCELLED.equals(existing.getStatus()))
        {
            throw new ServiceException("项目已结项或已取消，禁止修改");
        }
        if (project.getPlanStartDate() != null && project.getPlanEndDate() != null
                && project.getPlanEndDate().isBefore(project.getPlanStartDate()))
        {
            throw new ServiceException("计划结束日期不能早于计划开始日期");
        }
        if (project.getCustomerId() != null
                && !Objects.equals(project.getCustomerId(), existing.getCustomerId()))
        {
            CustomerLookup.CustomerSnapshot customer = customerLookup.findById(project.getCustomerId());
            if (customer == null)
            {
                throw new ServiceException("客户不存在或已停用");
            }
            existing.setCustomerId(project.getCustomerId());
            existing.setCustomerCode(customer.customerCode());
            existing.setCustomerName(customer.customerName());
        }
        if (project.getCustomerContactId() != null)
        {
            existing.setCustomerContactId(project.getCustomerContactId());
        }
        if (project.getProductId() != null && !Objects.equals(project.getProductId(), existing.getProductId()))
        {
            Material material = materialService.selectMaterialById(project.getProductId());
            if (material == null)
            {
                throw new ServiceException("项目产品物料不存在");
            }
            existing.setProductId(project.getProductId());
            existing.setProductCode(material.getMaterialCode());
            existing.setProductName(material.getMaterialName());
        }
        if (project.getOwnerUserId() != null
                && !Objects.equals(project.getOwnerUserId(), existing.getOwnerUserId()))
        {
            User owner = userService.selectUserById(project.getOwnerUserId());
            if (owner == null || "2".equals(owner.getIsDeleted()))
            {
                throw new ServiceException("项目负责人不存在");
            }
            if (!UserConstants.NORMAL.equals(owner.getStatus()))
            {
                throw new ServiceException("项目负责人已停用");
            }
            existing.setOwnerUserId(project.getOwnerUserId());
            existing.setOwnerDeptId(owner.getDeptId());
        }
        if (StringUtils.hasText(project.getProjectName()))
        {
            existing.setProjectName(project.getProjectName());
        }
        if (StringUtils.hasText(project.getProjectTypeCode()))
        {
            existing.setProjectTypeCode(project.getProjectTypeCode());
        }
        if (StringUtils.hasText(project.getProjectSource()))
        {
            existing.setProjectSource(project.getProjectSource());
        }
        if (StringUtils.hasText(project.getPriority()))
        {
            existing.setPriority(project.getPriority());
        }
        if (StringUtils.hasText(project.getBaseCurrency()))
        {
            existing.setBaseCurrency(project.getBaseCurrency());
        }
        if (project.getPlanStartDate() != null)
        {
            existing.setPlanStartDate(project.getPlanStartDate());
        }
        if (project.getPlanEndDate() != null)
        {
            existing.setPlanEndDate(project.getPlanEndDate());
        }
        if (project.getDescription() != null)
        {
            existing.setDescription(project.getDescription());
        }
        existing.setVersion(project.getVersion());
        int rows = projectMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "项目");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteProjects(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的项目");
        }
        for (Long id : ids)
        {
            Project existing = getProjectById(id);
            requireProjectParticipant(existing);
            if (!ProjectConstants.PROJECT_DRAFT.equals(existing.getStatus()))
            {
                throw new ServiceException("仅草稿状态的项目允许删除：「" + existing.getProjectName() + "」");
            }
        }
        for (Long id : ids)
        {
            projectMapper.deleteById(id);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long id, ProjectStatusDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getAction()))
        {
            throw new ServiceException("状态动作不能为空");
        }
        Project existing = getProjectById(id);
        requireProjectParticipant(existing);
        String from = existing.getStatus();
        String to;
        String action = dto.getAction();
        switch (action)
        {
            case ProjectConstants.ACTION_SUBMIT:
                to = ProjectConstants.PROJECT_ACTIVE;
                if (!ProjectConstants.PROJECT_DRAFT.equals(from))
                {
                    throw new ServiceException("仅草稿项目可以启动");
                }
                if (existing.getOwnerUserId() == null)
                {
                    throw new ServiceException("启动项目前必须指定项目负责人");
                }
                if (existing.getPlanStartDate() == null || existing.getPlanEndDate() == null)
                {
                    throw new ServiceException("启动项目前必须填写计划开始/结束日期");
                }
                break;
            case ProjectConstants.ACTION_PAUSE:
                to = ProjectConstants.PROJECT_ON_HOLD;
                if (!ProjectConstants.PROJECT_ACTIVE.equals(from))
                {
                    throw new ServiceException("仅进行中的项目可以暂停");
                }
                requireReason(dto.getReason(), "暂停");
                break;
            case ProjectConstants.ACTION_RESUME:
                to = ProjectConstants.PROJECT_ACTIVE;
                if (!ProjectConstants.PROJECT_ON_HOLD.equals(from))
                {
                    throw new ServiceException("仅暂停中的项目可以恢复");
                }
                break;
            case ProjectConstants.ACTION_CANCEL:
                to = ProjectConstants.PROJECT_CANCELLED;
                if (!ProjectConstants.PROJECT_DRAFT.equals(from)
                        && !ProjectConstants.PROJECT_ACTIVE.equals(from)
                        && !ProjectConstants.PROJECT_ON_HOLD.equals(from))
                {
                    throw new ServiceException("当前状态不允许取消");
                }
                requireReason(dto.getReason(), "取消");
                break;
            default:
                throw new ServiceException("不支持的状态动作：" + action);
        }
        LambdaUpdateWrapper<Project> update = Wrappers.lambdaUpdate();
        update.set(Project::getStatus, to).eq(Project::getId, id).eq(Project::getStatus, from);
        if (ProjectConstants.PROJECT_ACTIVE.equals(to) && existing.getActualStartDate() == null)
        {
            update.set(Project::getActualStartDate, LocalDate.now());
        }
        int rows = projectMapper.update(null, update);
        if (rows <= 0)
        {
            throw new ServiceException("项目状态已被他人变更，请刷新后重试");
        }
        writeStatusLog(id, from, to, action, dto.getReason());
        return true;
    }

    @Override
    public List<ProjectStatusLog> listStatusLog(Long projectId)
    {
        requireProjectReadAccess(projectId);
        LambdaQueryWrapper<ProjectStatusLog> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectStatusLog::getProjectId, projectId)
                .orderByDesc(ProjectStatusLog::getOperatedAt);
        return statusLogMapper.selectList(wrapper);
    }

    @Override
    public ProjectOverviewVO getOverview(Long projectId)
    {
        requireProjectReadAccess(projectId);
        Project project = getProjectById(projectId);
        ProjectOverviewVO vo = new ProjectOverviewVO();

        LambdaQueryWrapper<ProjectTask> taskWrapper = Wrappers.lambdaQuery();
        taskWrapper.eq(ProjectTask::getProjectId, projectId);
        List<ProjectTask> tasks = taskMapper.selectList(taskWrapper);
        vo.setTaskTotal(tasks.size());
        vo.setTaskCompleted((int) tasks.stream()
                .filter(t -> ProjectConstants.TASK_COMPLETED.equals(t.getStatus())).count());
        vo.setTaskInProgress((int) tasks.stream()
                .filter(t -> ProjectConstants.TASK_IN_PROGRESS.equals(t.getStatus())).count());
        vo.setTaskBlocked((int) tasks.stream()
                .filter(t -> ProjectConstants.TASK_BLOCKED.equals(t.getStatus())).count());

        LambdaQueryWrapper<com.bory.pm.domain.ProjectMember> memberWrapper = Wrappers.lambdaQuery();
        memberWrapper.eq(com.bory.pm.domain.ProjectMember::getProjectId, projectId)
                .eq(com.bory.pm.domain.ProjectMember::getMemberStatus, ProjectConstants.MEMBER_ACTIVE);
        vo.setMemberCount(Math.toIntExact(memberMapper.selectCount(memberWrapper)));

        LambdaQueryWrapper<ProjectIssue> issueWrapper = Wrappers.lambdaQuery();
        issueWrapper.eq(ProjectIssue::getProjectId, projectId)
                .notIn(ProjectIssue::getStatus, ProjectConstants.ISSUE_RESOLVED,
                        ProjectConstants.ISSUE_CLOSED, ProjectConstants.ISSUE_CANCELLED);
        vo.setOpenIssueCount(Math.toIntExact(issueMapper.selectCount(issueWrapper)));

        LambdaQueryWrapper<ProjectDeliverable> deliverableWrapper = Wrappers.lambdaQuery();
        deliverableWrapper.eq(ProjectDeliverable::getProjectId, projectId);
        List<ProjectDeliverable> deliverables = deliverableMapper.selectList(deliverableWrapper);
        vo.setDeliverableTotal(deliverables.size());
        vo.setDeliverableDelivered((int) deliverables.stream()
                .filter(d -> ProjectConstants.DELIVERY_VALID.contains(d.getDeliveryStatus())).count());

        QueryWrapper<ProjectCostRecord> costQuery = new QueryWrapper<>();
        costQuery.select("COALESCE(SUM(base_amount), 0) AS total")
                .eq("project_id", projectId)
                .eq("approval_status", ProjectConstants.COST_CONFIRMED);
        List<Map<String, Object>> costRows = costRecordMapper.selectMaps(costQuery);
        BigDecimal confirmed = BigDecimal.ZERO;
        if (!costRows.isEmpty() && costRows.get(0).get("total") != null)
        {
            confirmed = new BigDecimal(costRows.get(0).get("total").toString());
        }
        vo.setConfirmedCostAmount(confirmed);

        LambdaQueryWrapper<ProjectBudget> budgetWrapper = Wrappers.lambdaQuery();
        budgetWrapper.eq(ProjectBudget::getProjectId, projectId)
                .in(ProjectBudget::getStatus, ProjectConstants.BUDGET_ACTIVE,
                        ProjectConstants.BUDGET_FROZEN, ProjectConstants.BUDGET_CLOSED)
                .orderByDesc(ProjectBudget::getBudgetVersion)
                .last("LIMIT 1");
        List<ProjectBudget> budgets = budgetMapper.selectList(budgetWrapper);
        vo.setBudgetTotalAmount(budgets.isEmpty() ? null : budgets.get(0).getTotalBudgetAmount());
        vo.setClosureStatus(project.getClosureStatus());
        return vo;
    }

    @Override
    public Project requireEditableProject(Long projectId)
    {
        Project project = getProjectById(projectId);
        // BORY-12-0331：写侧统一接入归属校验，任务/预算/成本/阶段/变更/研发等域经此收敛
        requireProjectParticipant(project);
        if (ProjectConstants.PROJECT_CLOSED.equals(project.getStatus()))
        {
            throw new ServiceException("项目已结项，数据只读");
        }
        if (ProjectConstants.PROJECT_CANCELLED.equals(project.getStatus()))
        {
            throw new ServiceException("项目已取消，禁止修改");
        }
        return project;
    }

    @Override
    public void recalcProjectProgress(Long projectId)
    {
        LambdaQueryWrapper<ProjectTask> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ProjectTask::getProjectId, projectId)
                .isNull(ProjectTask::getParentTaskId)
                .ne(ProjectTask::getStatus, ProjectConstants.TASK_CANCELLED);
        List<ProjectTask> tasks = taskMapper.selectList(wrapper);
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        for (ProjectTask task : tasks)
        {
            BigDecimal weight = task.getWeight() == null ? BigDecimal.ONE : task.getWeight();
            BigDecimal progress = task.getProgressPercent() == null ? BigDecimal.ZERO : task.getProgressPercent();
            weightedSum = weightedSum.add(weight.multiply(progress));
            weightSum = weightSum.add(weight);
        }
        BigDecimal projectProgress = weightSum.signum() == 0
                ? BigDecimal.ZERO
                : weightedSum.divide(weightSum, 2, RoundingMode.HALF_UP);
        LambdaUpdateWrapper<Project> update = Wrappers.lambdaUpdate();
        update.set(Project::getProgressPercent, projectProgress).eq(Project::getId, projectId);
        projectMapper.update(null, update);
    }

    private void requireReason(String reason, String actionLabel)
    {
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException(actionLabel + "原因不能为空");
        }
    }

    private void writeStatusLog(Long projectId, String from, String to, String action, String reason)
    {
        ProjectStatusLog statusLog = new ProjectStatusLog();
        statusLog.setProjectId(projectId);
        statusLog.setFromStatus(from);
        statusLog.setToStatus(to);
        statusLog.setActionCode(action);
        statusLog.setReason(reason);
        statusLog.setOperatorUserId(SecurityUtils.getUserId());
        statusLog.setOperatedAt(LocalDateTime.now());
        statusLog.setTraceId(MDC.get(TraceIdFilter.TRACE_ID_KEY));
        statusLogMapper.insert(statusLog);
        publishLifecycle(statusLog);
    }

    /** A02-007 一期：生命周期事件经门面发布，裸构造单测（事件总线缺席）静默跳过 */
    private void publishLifecycle(ProjectStatusLog statusLog)
    {
        if (eventBus == null)
        {
            return;
        }
        eventBus.publishEvent(ProjectLifecycleEvent.statusChanged(statusLog.getProjectId(),
                statusLog.getFromStatus(), statusLog.getToStatus(), statusLog.getActionCode(),
                statusLog.getOperatorUserId(), statusLog.getOperatedAt(), statusLog.getTraceId()));
    }
}
