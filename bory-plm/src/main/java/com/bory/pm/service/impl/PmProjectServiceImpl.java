package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.constant.Constants;
import com.bory.common.constant.HttpStatus;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.constant.UserConstants;
import com.bory.customer.domain.Customer;
import com.bory.customer.service.ICustomerService;
import com.bory.material.domain.Material;
import com.bory.material.service.IMaterialService;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProject;
import com.bory.pm.domain.PmProjectBudget;
import com.bory.pm.domain.PmProjectCostRecord;
import com.bory.pm.domain.PmProjectDeliverable;
import com.bory.pm.domain.PmProjectIssue;
import com.bory.pm.domain.PmProjectMember;
import com.bory.pm.domain.PmProjectStatusLog;
import com.bory.pm.domain.PmProjectTask;
import com.bory.pm.domain.dto.PmProjectStatusDTO;
import com.bory.pm.domain.vo.PmProjectOverviewVO;
import com.bory.pm.mapper.PmProjectBudgetMapper;
import com.bory.pm.mapper.PmProjectCostRecordMapper;
import com.bory.pm.mapper.PmProjectDeliverableMapper;
import com.bory.pm.mapper.PmProjectIssueMapper;
import com.bory.pm.mapper.PmProjectMapper;
import com.bory.pm.mapper.PmProjectMemberMapper;
import com.bory.pm.mapper.PmProjectStatusLogMapper;
import com.bory.pm.mapper.PmProjectTaskMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;
import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.core.domain.entity.SysUser;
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
public class PmProjectServiceImpl implements IPmProjectService
{
    private final PmProjectMapper projectMapper;
    private final PmProjectStatusLogMapper statusLogMapper;
    private final PmProjectTaskMapper taskMapper;
    private final PmProjectMemberMapper memberMapper;
    private final PmProjectIssueMapper issueMapper;
    private final PmProjectDeliverableMapper deliverableMapper;
    private final PmProjectCostRecordMapper costRecordMapper;
    private final PmProjectBudgetMapper budgetMapper;
    private final ICustomerService customerService;
    private final IMaterialService materialService;
    private final ISysUserService userService;
    private final ISysRoleService roleService;
    private final BusinessNumberService businessNumberService;

    public PmProjectServiceImpl(PmProjectMapper projectMapper,
                                PmProjectStatusLogMapper statusLogMapper,
                                PmProjectTaskMapper taskMapper,
                                PmProjectMemberMapper memberMapper,
                                PmProjectIssueMapper issueMapper,
                                PmProjectDeliverableMapper deliverableMapper,
                                PmProjectCostRecordMapper costRecordMapper,
                                PmProjectBudgetMapper budgetMapper,
                                ICustomerService customerService,
                                IMaterialService materialService,
                                ISysUserService userService,
                                ISysRoleService roleService,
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
        this.customerService = customerService;
        this.materialService = materialService;
        this.userService = userService;
        this.roleService = roleService;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<PmProject> pageProjects(Page<PmProject> page, PmProject query)
    {
        LambdaQueryWrapper<PmProject> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.like(StringUtils.hasText(query.getProjectNo()), PmProject::getProjectNo, query.getProjectNo())
                    .like(StringUtils.hasText(query.getProjectName()), PmProject::getProjectName, query.getProjectName())
                    .eq(StringUtils.hasText(query.getStatus()), PmProject::getStatus, query.getStatus())
                    .eq(query.getCustomerId() != null, PmProject::getCustomerId, query.getCustomerId())
                    .eq(query.getOwnerUserId() != null, PmProject::getOwnerUserId, query.getOwnerUserId())
                    .eq(StringUtils.hasText(query.getProjectTypeCode()), PmProject::getProjectTypeCode, query.getProjectTypeCode())
                    .eq(StringUtils.hasText(query.getPriority()), PmProject::getPriority, query.getPriority());
        }
        Long userId = SecurityUtils.getUserId();
        if (!hasAllProjectDataScope(userId))
        {
            // 非管理员/非全量数据权限：仅本人负责或本人在项（ACTIVE 成员）的项目
            wrapper.and(w -> w.eq(PmProject::getOwnerUserId, userId)
                    .or()
                    .inSql(PmProject::getId,
                            "select project_id from pm_project_member where user_id = " + userId
                                    + " and member_status = 'ACTIVE' and is_deleted = 0"));
        }
        wrapper.orderByDesc(PmProject::getGmtCreate);
        return projectMapper.selectPage(page, wrapper);
    }

    @Override
    public IPage<PmProject> pageMyProjects(Page<PmProject> page, PmProject query, Long userId)
    {
        LambdaQueryWrapper<PmProject> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.like(StringUtils.hasText(query.getProjectName()), PmProject::getProjectName, query.getProjectName())
                    .eq(StringUtils.hasText(query.getStatus()), PmProject::getStatus, query.getStatus());
        }
        wrapper.and(w -> w.eq(PmProject::getOwnerUserId, userId)
                        .or()
                        .inSql(PmProject::getId,
                                "select project_id from pm_project_member where user_id = " + userId
                                        + " and member_status = 'ACTIVE' and is_deleted = 0"))
                .orderByDesc(PmProject::getGmtCreate);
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
        PmProject project = projectMapper.selectById(projectId);
        if (project == null)
        {
            return false;
        }
        if (Objects.equals(project.getOwnerUserId(), userId))
        {
            return true;
        }
        LambdaQueryWrapper<PmProjectMember> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectMember::getProjectId, projectId)
                .eq(PmProjectMember::getUserId, userId)
                .eq(PmProjectMember::getMemberStatus, PmConstants.MEMBER_ACTIVE);
        return memberMapper.selectCount(wrapper) > 0;
    }

    @Override
    public void requireProjectReadAccess(Long projectId)
    {
        if (!canReadProject(projectId))
        {
            throw new ServiceException("无权访问该项目", HttpStatus.FORBIDDEN);
        }
    }

    @Override
    public boolean canWriteProject(Long projectId)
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
        PmProject project = projectMapper.selectById(projectId);
        if (project == null)
        {
            return false;
        }
        if (Objects.equals(project.getOwnerUserId(), userId))
        {
            return true;
        }
        LambdaQueryWrapper<PmProjectMember> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectMember::getProjectId, projectId)
                .eq(PmProjectMember::getUserId, userId)
                .eq(PmProjectMember::getMemberStatus, PmConstants.MEMBER_ACTIVE);
        return memberMapper.selectCount(wrapper) > 0;
    }

    @Override
    public void requireProjectWriteAccess(Long projectId)
    {
        if (!canWriteProject(projectId))
        {
            throw new ServiceException("无权修改该项目数据", HttpStatus.FORBIDDEN);
        }
    }

    @Override
    public boolean canAdminProject(Long projectId)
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
        PmProject project = projectMapper.selectById(projectId);
        return project != null && Objects.equals(project.getOwnerUserId(), userId);
    }

    @Override
    public void requireProjectAdminAccess(Long projectId)
    {
        if (!canAdminProject(projectId))
        {
            throw new ServiceException("无权管理该项目", HttpStatus.FORBIDDEN);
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
        LambdaQueryWrapper<PmProject> ownerWrapper = Wrappers.lambdaQuery();
        ownerWrapper.select(PmProject::getId)
                .eq(PmProject::getOwnerUserId, userId);
        for (PmProject project : projectMapper.selectList(ownerWrapper))
        {
            projectIds.add(project.getId());
        }
        LambdaQueryWrapper<PmProjectMember> memberWrapper = Wrappers.lambdaQuery();
        memberWrapper.select(PmProjectMember::getProjectId)
                .eq(PmProjectMember::getUserId, userId)
                .eq(PmProjectMember::getMemberStatus, PmConstants.MEMBER_ACTIVE);
        for (PmProjectMember member : memberMapper.selectList(memberWrapper))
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
            SysRole role = roleService.selectRoleById(roleId);
            if (role != null && Constants.Dept.DATA_SCOPE_ALL.equals(role.getDataScope()))
            {
                return true;
            }
        }
        return false;
    }

    @Override
    public PmProject getProjectById(Long id)
    {
        PmProject project = projectMapper.selectById(id);
        if (project == null)
        {
            throw new ServiceException("项目不存在或已删除");
        }
        return project;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProject(PmProject project)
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
        Customer customer = customerService.selectCustomerById(project.getCustomerId());
        if (customer == null)
        {
            throw new ServiceException("客户不存在或已停用");
        }
        project.setCustomerCode(customer.getCustomerCode());
        project.setCustomerName(customer.getCustomerName());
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
            SysUser owner = userService.selectUserById(project.getOwnerUserId());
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
            project.setCompanyId(PmConstants.DEFAULT_COMPANY_ID);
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
        project.setProjectNo(businessNumberService.generate(PmConstants.NUMBER_PROJECT, Map.of()));
        project.setStatus(PmConstants.PROJECT_DRAFT);
        project.setClosureStatus(PmConstants.CLOSURE_NOT_STARTED);
        project.setProgressPercent(BigDecimal.ZERO);
        projectMapper.insert(project);
        writeStatusLog(project.getId(), null, PmConstants.PROJECT_DRAFT, PmConstants.ACTION_CREATE, "创建项目");
        return project.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateProject(PmProject project)
    {
        if (project == null || project.getId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        requireProjectAdminAccess(project.getId());
        OptimisticLockUtils.requireVersion(project.getVersion(), "项目");
        PmProject existing = getProjectById(project.getId());
        if (PmConstants.PROJECT_CLOSED.equals(existing.getStatus())
                || PmConstants.PROJECT_CANCELLED.equals(existing.getStatus()))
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
            Customer customer = customerService.selectCustomerById(project.getCustomerId());
            if (customer == null)
            {
                throw new ServiceException("客户不存在或已停用");
            }
            existing.setCustomerId(project.getCustomerId());
            existing.setCustomerCode(customer.getCustomerCode());
            existing.setCustomerName(customer.getCustomerName());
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
            SysUser owner = userService.selectUserById(project.getOwnerUserId());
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
            requireProjectAdminAccess(id);
            PmProject existing = getProjectById(id);
            if (!PmConstants.PROJECT_DRAFT.equals(existing.getStatus()))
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
    public boolean changeStatus(Long id, PmProjectStatusDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getAction()))
        {
            throw new ServiceException("状态动作不能为空");
        }
        requireProjectAdminAccess(id);
        PmProject existing = getProjectById(id);
        String from = existing.getStatus();
        String to;
        String action = dto.getAction();
        switch (action)
        {
            case PmConstants.ACTION_SUBMIT:
                to = PmConstants.PROJECT_ACTIVE;
                if (!PmConstants.PROJECT_DRAFT.equals(from))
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
            case PmConstants.ACTION_PAUSE:
                to = PmConstants.PROJECT_ON_HOLD;
                if (!PmConstants.PROJECT_ACTIVE.equals(from))
                {
                    throw new ServiceException("仅进行中的项目可以暂停");
                }
                requireReason(dto.getReason(), "暂停");
                break;
            case PmConstants.ACTION_RESUME:
                to = PmConstants.PROJECT_ACTIVE;
                if (!PmConstants.PROJECT_ON_HOLD.equals(from))
                {
                    throw new ServiceException("仅暂停中的项目可以恢复");
                }
                break;
            case PmConstants.ACTION_CANCEL:
                to = PmConstants.PROJECT_CANCELLED;
                if (!PmConstants.PROJECT_DRAFT.equals(from)
                        && !PmConstants.PROJECT_ACTIVE.equals(from)
                        && !PmConstants.PROJECT_ON_HOLD.equals(from))
                {
                    throw new ServiceException("当前状态不允许取消");
                }
                requireReason(dto.getReason(), "取消");
                break;
            default:
                throw new ServiceException("不支持的状态动作：" + action);
        }
        LambdaUpdateWrapper<PmProject> update = Wrappers.lambdaUpdate();
        update.set(PmProject::getStatus, to).eq(PmProject::getId, id).eq(PmProject::getStatus, from);
        if (PmConstants.PROJECT_ACTIVE.equals(to) && existing.getActualStartDate() == null)
        {
            update.set(PmProject::getActualStartDate, LocalDate.now());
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
    public List<PmProjectStatusLog> listStatusLog(Long projectId)
    {
        requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectStatusLog> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectStatusLog::getProjectId, projectId)
                .orderByDesc(PmProjectStatusLog::getOperatedAt);
        return statusLogMapper.selectList(wrapper);
    }

    @Override
    public PmProjectOverviewVO getOverview(Long projectId)
    {
        requireProjectReadAccess(projectId);
        PmProject project = getProjectById(projectId);
        PmProjectOverviewVO vo = new PmProjectOverviewVO();

        LambdaQueryWrapper<PmProjectTask> taskWrapper = Wrappers.lambdaQuery();
        taskWrapper.eq(PmProjectTask::getProjectId, projectId);
        List<PmProjectTask> tasks = taskMapper.selectList(taskWrapper);
        vo.setTaskTotal(tasks.size());
        vo.setTaskCompleted((int) tasks.stream()
                .filter(t -> PmConstants.TASK_COMPLETED.equals(t.getStatus())).count());
        vo.setTaskInProgress((int) tasks.stream()
                .filter(t -> PmConstants.TASK_IN_PROGRESS.equals(t.getStatus())).count());
        vo.setTaskBlocked((int) tasks.stream()
                .filter(t -> PmConstants.TASK_BLOCKED.equals(t.getStatus())).count());

        LambdaQueryWrapper<com.bory.pm.domain.PmProjectMember> memberWrapper = Wrappers.lambdaQuery();
        memberWrapper.eq(com.bory.pm.domain.PmProjectMember::getProjectId, projectId)
                .eq(com.bory.pm.domain.PmProjectMember::getMemberStatus, PmConstants.MEMBER_ACTIVE);
        vo.setMemberCount(Math.toIntExact(memberMapper.selectCount(memberWrapper)));

        LambdaQueryWrapper<PmProjectIssue> issueWrapper = Wrappers.lambdaQuery();
        issueWrapper.eq(PmProjectIssue::getProjectId, projectId)
                .notIn(PmProjectIssue::getStatus, PmConstants.ISSUE_RESOLVED,
                        PmConstants.ISSUE_CLOSED, PmConstants.ISSUE_CANCELLED);
        vo.setOpenIssueCount(Math.toIntExact(issueMapper.selectCount(issueWrapper)));

        LambdaQueryWrapper<PmProjectDeliverable> deliverableWrapper = Wrappers.lambdaQuery();
        deliverableWrapper.eq(PmProjectDeliverable::getProjectId, projectId);
        List<PmProjectDeliverable> deliverables = deliverableMapper.selectList(deliverableWrapper);
        vo.setDeliverableTotal(deliverables.size());
        vo.setDeliverableDelivered((int) deliverables.stream()
                .filter(d -> PmConstants.DELIVERY_VALID.contains(d.getDeliveryStatus())).count());

        QueryWrapper<PmProjectCostRecord> costQuery = new QueryWrapper<>();
        costQuery.select("COALESCE(SUM(base_amount), 0) AS total")
                .eq("project_id", projectId)
                .eq("approval_status", PmConstants.COST_CONFIRMED);
        List<Map<String, Object>> costRows = costRecordMapper.selectMaps(costQuery);
        BigDecimal confirmed = BigDecimal.ZERO;
        if (!costRows.isEmpty() && costRows.get(0).get("total") != null)
        {
            confirmed = new BigDecimal(costRows.get(0).get("total").toString());
        }
        vo.setConfirmedCostAmount(confirmed);

        LambdaQueryWrapper<PmProjectBudget> budgetWrapper = Wrappers.lambdaQuery();
        budgetWrapper.eq(PmProjectBudget::getProjectId, projectId)
                .in(PmProjectBudget::getStatus, PmConstants.BUDGET_ACTIVE,
                        PmConstants.BUDGET_FROZEN, PmConstants.BUDGET_CLOSED)
                .orderByDesc(PmProjectBudget::getBudgetVersion)
                .last("LIMIT 1");
        List<PmProjectBudget> budgets = budgetMapper.selectList(budgetWrapper);
        vo.setBudgetTotalAmount(budgets.isEmpty() ? null : budgets.get(0).getTotalBudgetAmount());
        vo.setClosureStatus(project.getClosureStatus());
        return vo;
    }

    @Override
    public PmProject requireEditableProject(Long projectId)
    {
        requireProjectWriteAccess(projectId);
        PmProject project = getProjectById(projectId);
        if (PmConstants.PROJECT_CLOSED.equals(project.getStatus()))
        {
            throw new ServiceException("项目已结项，数据只读");
        }
        if (PmConstants.PROJECT_CANCELLED.equals(project.getStatus()))
        {
            throw new ServiceException("项目已取消，禁止修改");
        }
        return project;
    }

    @Override
    public void recalcProjectProgress(Long projectId)
    {
        LambdaQueryWrapper<PmProjectTask> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectTask::getProjectId, projectId)
                .isNull(PmProjectTask::getParentTaskId)
                .ne(PmProjectTask::getStatus, PmConstants.TASK_CANCELLED);
        List<PmProjectTask> tasks = taskMapper.selectList(wrapper);
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        for (PmProjectTask task : tasks)
        {
            BigDecimal weight = task.getWeight() == null ? BigDecimal.ONE : task.getWeight();
            BigDecimal progress = task.getProgressPercent() == null ? BigDecimal.ZERO : task.getProgressPercent();
            weightedSum = weightedSum.add(weight.multiply(progress));
            weightSum = weightSum.add(weight);
        }
        BigDecimal projectProgress = weightSum.signum() == 0
                ? BigDecimal.ZERO
                : weightedSum.divide(weightSum, 2, RoundingMode.HALF_UP);
        LambdaUpdateWrapper<PmProject> update = Wrappers.lambdaUpdate();
        update.set(PmProject::getProgressPercent, projectProgress).eq(PmProject::getId, projectId);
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
        PmProjectStatusLog statusLog = new PmProjectStatusLog();
        statusLog.setProjectId(projectId);
        statusLog.setFromStatus(from);
        statusLog.setToStatus(to);
        statusLog.setActionCode(action);
        statusLog.setReason(reason);
        statusLog.setOperatorUserId(SecurityUtils.getUserId());
        statusLog.setOperatedAt(LocalDateTime.now());
        statusLogMapper.insert(statusLog);
    }
}
