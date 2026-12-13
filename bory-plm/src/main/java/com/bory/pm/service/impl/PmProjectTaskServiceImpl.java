package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.PmProjectTask;
import com.bory.pm.domain.PmProjectTaskDependency;
import com.bory.pm.domain.PmProjectTaskLog;
import com.bory.pm.domain.PmProjectTaskMember;
import com.bory.pm.domain.dto.PmTaskActionDTO;
import com.bory.pm.domain.dto.PmTaskDependencyDTO;
import com.bory.pm.domain.dto.PmTaskMemberSaveDTO;
import com.bory.pm.domain.dto.PmTaskSaveDTO;
import com.bory.pm.domain.vo.PmTaskDetailVO;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.mapper.PmProjectTaskDependencyMapper;
import com.bory.pm.mapper.PmProjectTaskLogMapper;
import com.bory.pm.mapper.PmProjectTaskMapper;
import com.bory.pm.mapper.PmProjectTaskMemberMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.IPmProjectTaskService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目任务服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmProjectTaskServiceImpl implements IPmProjectTaskService
{
    private final PmProjectTaskMapper taskMapper;
    private final PmProjectTaskMemberMapper memberMapper;
    private final PmProjectTaskDependencyMapper dependencyMapper;
    private final PmProjectTaskLogMapper taskLogMapper;
    private final PmProjectPhaseMapper phaseMapper;
    private final IPmProjectService projectService;
    private final BusinessNumberService businessNumberService;
    private final ISysUserService userService;

    public PmProjectTaskServiceImpl(PmProjectTaskMapper taskMapper,
                                    PmProjectTaskMemberMapper memberMapper,
                                    PmProjectTaskDependencyMapper dependencyMapper,
                                    PmProjectTaskLogMapper taskLogMapper,
                                    PmProjectPhaseMapper phaseMapper,
                                    IPmProjectService projectService,
                                    BusinessNumberService businessNumberService,
                                    ISysUserService userService)
    {
        this.taskMapper = taskMapper;
        this.memberMapper = memberMapper;
        this.dependencyMapper = dependencyMapper;
        this.taskLogMapper = taskLogMapper;
        this.phaseMapper = phaseMapper;
        this.projectService = projectService;
        this.businessNumberService = businessNumberService;
        this.userService = userService;
    }

    @Override
    public IPage<PmProjectTask> pageTasks(Page<PmProjectTask> page, PmProjectTask query)
    {
        LambdaQueryWrapper<PmProjectTask> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectTask::getProjectId, query.getProjectId())
                    .eq(StringUtils.hasText(query.getStatus()), PmProjectTask::getStatus, query.getStatus())
                    .eq(StringUtils.hasText(query.getTaskType()), PmProjectTask::getTaskType, query.getTaskType())
                    .eq(query.getOwnerUserId() != null, PmProjectTask::getOwnerUserId, query.getOwnerUserId())
                    .eq(query.getPhaseId() != null, PmProjectTask::getPhaseId, query.getPhaseId())
                    .like(StringUtils.hasText(query.getTaskNo()), PmProjectTask::getTaskNo, query.getTaskNo())
                    .like(StringUtils.hasText(query.getTaskName()), PmProjectTask::getTaskName, query.getTaskName());
        }
        if (query != null && query.getProjectId() != null)
        {
            projectService.requireProjectReadAccess(query.getProjectId());
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmProjectTask::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectTask::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByAsc(PmProjectTask::getSortOrder).orderByDesc(PmProjectTask::getGmtCreate);
        return taskMapper.selectPage(page, wrapper);
    }

    @Override
    public PmTaskDetailVO getTaskDetail(Long id)
    {
        PmProjectTask task = requireTask(id);
        projectService.requireProjectReadAccess(task.getProjectId());
        PmTaskDetailVO vo = new PmTaskDetailVO();
        vo.setTask(task);
        LambdaQueryWrapper<PmProjectTaskMember> memberWrapper = Wrappers.lambdaQuery();
        memberWrapper.eq(PmProjectTaskMember::getTaskId, id)
                .orderByDesc(PmProjectTaskMember::getIsPrimary)
                .orderByAsc(PmProjectTaskMember::getGmtCreate);
        vo.setMembers(memberMapper.selectList(memberWrapper));
        LambdaQueryWrapper<PmProjectTaskDependency> depWrapper = Wrappers.lambdaQuery();
        depWrapper.eq(PmProjectTaskDependency::getProjectId, task.getProjectId())
                .and(w -> w.eq(PmProjectTaskDependency::getPredecessorTaskId, id)
                        .or().eq(PmProjectTaskDependency::getSuccessorTaskId, id));
        vo.setDependencies(dependencyMapper.selectList(depWrapper));
        LambdaQueryWrapper<PmProjectTaskLog> logWrapper = Wrappers.lambdaQuery();
        logWrapper.eq(PmProjectTaskLog::getTaskId, id)
                .orderByDesc(PmProjectTaskLog::getOperatedAt);
        vo.setLogs(taskLogMapper.selectList(logWrapper));
        return vo;
    }

    @Override
    public List<PmProjectTask> listProjectTasks(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectTask> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectTask::getProjectId, projectId)
                .orderByAsc(PmProjectTask::getSortOrder)
                .orderByAsc(PmProjectTask::getGmtCreate);
        return taskMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTask(PmTaskSaveDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        if (!StringUtils.hasText(dto.getTaskName()))
        {
            throw new ServiceException("任务名称不能为空");
        }
        Long projectId = validateTaskContext(dto.getProjectId(), dto.getPhaseId(), dto.getParentTaskId(), null);
        if (dto.getPlannedStartAt() != null && dto.getPlannedEndAt() != null
                && dto.getPlannedEndAt().isBefore(dto.getPlannedStartAt()))
        {
            throw new ServiceException("计划结束时间不能早于计划开始时间");
        }
        Long ownerUserId = dto.getOwnerUserId();
        if (ownerUserId == null && dto.getMembers() != null)
        {
            for (PmTaskMemberSaveDTO member : dto.getMembers())
            {
                if (member != null && member.getUserId() != null
                        && (Integer.valueOf(1).equals(member.getIsPrimary())
                        || PmConstants.MEMBER_ROLE_RESPONSIBLE.equals(member.getRoleCode())))
                {
                    ownerUserId = member.getUserId();
                    break;
                }
            }
        }
        if (ownerUserId == null)
        {
            throw new ServiceException("任务负责人不能为空");
        }
        requireActiveUser(ownerUserId, "任务负责人");
        PmProjectTask task = new PmProjectTask();
        task.setProjectId(dto.getProjectId());
        task.setPhaseId(dto.getPhaseId());
        task.setParentTaskId(dto.getParentTaskId());
        task.setTaskNo(businessNumberService.generate(PmConstants.NUMBER_TASK, Map.of()));
        task.setTaskName(dto.getTaskName());
        task.setTaskType(dto.getTaskType());
        task.setDescription(dto.getDescription());
        task.setOwnerUserId(ownerUserId);
        task.setPlannedStartAt(dto.getPlannedStartAt());
        task.setPlannedEndAt(dto.getPlannedEndAt());
        task.setEstimatedHours(dto.getEstimatedHours());
        task.setActualHours(BigDecimal.ZERO);
        task.setWeight(dto.getWeight() == null ? BigDecimal.ONE : dto.getWeight());
        task.setProgressPercent(BigDecimal.ZERO);
        task.setStatus(PmConstants.TASK_TODO);
        task.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        taskMapper.insert(task);
        if (dto.getMembers() != null)
        {
            replaceMembers(task, dto.getMembers());
        }
        writeTaskLog(task, PmConstants.TASK_LOG_CREATE, null, PmConstants.TASK_TODO,
                null, BigDecimal.ZERO, "创建任务");
        projectService.recalcProjectProgress(projectId);
        return task.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTask(PmTaskSaveDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("任务ID不能为空");
        }
        OptimisticLockUtils.requireVersion(dto.getVersion(), "任务");
        PmProjectTask task = requireTask(dto.getId());
        if (PmConstants.TASK_COMPLETED.equals(task.getStatus())
                || PmConstants.TASK_CANCELLED.equals(task.getStatus()))
        {
            throw new ServiceException("已完成或已取消的任务不允许修改");
        }
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), task.getProjectId()))
        {
            throw new ServiceException("任务不允许跨项目移动");
        }
        validateTaskContext(task.getProjectId(), dto.getPhaseId(), dto.getParentTaskId(), task.getId());
        // 日期先后按合并态校验：单边提交不得绕过与库内另一端值的比较
        LocalDateTime effectiveStart = dto.getPlannedStartAt() != null
                ? dto.getPlannedStartAt() : task.getPlannedStartAt();
        LocalDateTime effectiveEnd = dto.getPlannedEndAt() != null
                ? dto.getPlannedEndAt() : task.getPlannedEndAt();
        if (effectiveStart != null && effectiveEnd != null && effectiveEnd.isBefore(effectiveStart))
        {
            throw new ServiceException("计划结束时间不能早于计划开始时间");
        }
        if (StringUtils.hasText(dto.getTaskName()))
        {
            task.setTaskName(dto.getTaskName());
        }
        if (dto.getPhaseId() != null)
        {
            task.setPhaseId(dto.getPhaseId());
        }
        if (dto.getParentTaskId() != null)
        {
            task.setParentTaskId(dto.getParentTaskId());
        }
        if (StringUtils.hasText(dto.getTaskType()))
        {
            task.setTaskType(dto.getTaskType());
        }
        if (dto.getDescription() != null)
        {
            task.setDescription(dto.getDescription());
        }
        if (dto.getOwnerUserId() != null)
        {
            requireActiveUser(dto.getOwnerUserId(), "任务负责人");
            task.setOwnerUserId(dto.getOwnerUserId());
        }
        if (dto.getPlannedStartAt() != null)
        {
            task.setPlannedStartAt(dto.getPlannedStartAt());
        }
        if (dto.getPlannedEndAt() != null)
        {
            task.setPlannedEndAt(dto.getPlannedEndAt());
        }
        if (dto.getEstimatedHours() != null)
        {
            task.setEstimatedHours(dto.getEstimatedHours());
        }
        if (dto.getWeight() != null)
        {
            task.setWeight(dto.getWeight());
        }
        if (dto.getSortOrder() != null)
        {
            task.setSortOrder(dto.getSortOrder());
        }
        task.setVersion(dto.getVersion());
        int rows = taskMapper.updateById(task);
        OptimisticLockUtils.checkUpdated(rows, "任务");
        if (dto.getMembers() != null)
        {
            replaceMembers(task, dto.getMembers());
        }
        writeTaskLog(task, PmConstants.TASK_LOG_EDIT, task.getStatus(), task.getStatus(),
                task.getProgressPercent(), task.getProgressPercent(), "编辑任务");
        projectService.recalcProjectProgress(task.getProjectId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTasks(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的任务");
        }
        for (Long id : ids)
        {
            PmProjectTask task = requireTask(id);
            projectService.requireEditableProject(task.getProjectId());
            if (!PmConstants.TASK_TODO.equals(task.getStatus())
                    && !PmConstants.TASK_CANCELLED.equals(task.getStatus()))
            {
                throw new ServiceException("仅未开始或已取消的任务允许删除：「" + task.getTaskName() + "」");
            }
        }
        for (Long id : ids)
        {
            PmProjectTask task = requireTask(id);
            LambdaQueryWrapper<PmProjectTaskMember> memberWrapper = Wrappers.lambdaQuery();
            memberWrapper.eq(PmProjectTaskMember::getTaskId, id);
            memberMapper.delete(memberWrapper);
            LambdaQueryWrapper<PmProjectTaskDependency> depWrapper = Wrappers.lambdaQuery();
            depWrapper.eq(PmProjectTaskDependency::getProjectId, task.getProjectId())
                    .and(w -> w.eq(PmProjectTaskDependency::getPredecessorTaskId, id)
                            .or().eq(PmProjectTaskDependency::getSuccessorTaskId, id));
            dependencyMapper.delete(depWrapper);
            taskMapper.deleteById(id);
            projectService.recalcProjectProgress(task.getProjectId());
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean action(Long id, PmTaskActionDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getAction()))
        {
            throw new ServiceException("任务动作不能为空");
        }
        PmProjectTask task = requireTask(id);
        projectService.requireEditableProject(task.getProjectId());
        String from = task.getStatus();
        BigDecimal fromProgress = task.getProgressPercent();
        String to = from;
        String logRemark = dto.getRemark();
        switch (dto.getAction())
        {
            case PmConstants.TASK_LOG_START:
                if (!PmConstants.TASK_TODO.equals(from))
                {
                    throw new ServiceException("仅未开始的任务可以开始");
                }
                to = PmConstants.TASK_IN_PROGRESS;
                if (task.getActualStartAt() == null)
                {
                    task.setActualStartAt(LocalDateTime.now());
                }
                break;
            case PmConstants.TASK_LOG_PROGRESS:
                if (!PmConstants.TASK_IN_PROGRESS.equals(from))
                {
                    throw new ServiceException("仅进行中的任务可以更新进度");
                }
                if (dto.getProgressPercent() == null
                        || dto.getProgressPercent().signum() < 0
                        || dto.getProgressPercent().compareTo(new BigDecimal("99")) > 0)
                {
                    throw new ServiceException("进度必须在 0-99 之间，完成请走完成任务动作");
                }
                task.setProgressPercent(dto.getProgressPercent());
                break;
            case PmConstants.TASK_LOG_BLOCK:
                if (!PmConstants.TASK_IN_PROGRESS.equals(from))
                {
                    throw new ServiceException("仅进行中的任务可以标记阻塞");
                }
                if (!StringUtils.hasText(dto.getBlockedReason()))
                {
                    throw new ServiceException("阻塞原因不能为空");
                }
                to = PmConstants.TASK_BLOCKED;
                task.setBlockedReason(dto.getBlockedReason());
                break;
            case PmConstants.TASK_LOG_RESUME:
                if (!PmConstants.TASK_BLOCKED.equals(from))
                {
                    throw new ServiceException("仅阻塞中的任务可以恢复");
                }
                to = PmConstants.TASK_IN_PROGRESS;
                task.setBlockedReason(null);
                if (task.getActualStartAt() == null)
                {
                    task.setActualStartAt(LocalDateTime.now());
                }
                break;
            case PmConstants.TASK_LOG_COMPLETE:
                if (!PmConstants.TASK_IN_PROGRESS.equals(from))
                {
                    throw new ServiceException("仅进行中的任务可以完成");
                }
                requireAllResponsibleCompleted(task);
                to = PmConstants.TASK_COMPLETED;
                task.setProgressPercent(new BigDecimal("100"));
                task.setActualEndAt(LocalDateTime.now());
                task.setCompletedRemark(dto.getCompletedRemark());
                break;
            case PmConstants.TASK_LOG_REOPEN:
                if (!PmConstants.TASK_COMPLETED.equals(from))
                {
                    throw new ServiceException("仅已完成的任务可以重新打开");
                }
                to = PmConstants.TASK_IN_PROGRESS;
                task.setProgressPercent(BigDecimal.ZERO);
                task.setActualEndAt(null);
                task.setCompletedRemark(null);
                break;
            case PmConstants.ACTION_CANCEL:
                if (PmConstants.TASK_COMPLETED.equals(from) || PmConstants.TASK_CANCELLED.equals(from))
                {
                    throw new ServiceException("已完成或已取消的任务不能取消");
                }
                to = PmConstants.TASK_CANCELLED;
                if (!StringUtils.hasText(logRemark))
                {
                    throw new ServiceException("取消任务必须填写原因");
                }
                break;
            default:
                throw new ServiceException("不支持的任务动作：" + dto.getAction());
        }
        task.setStatus(to);
        int rows = taskMapper.updateById(task);
        OptimisticLockUtils.checkUpdated(rows, "任务");
        writeTaskLog(task, dto.getAction(), from, to, fromProgress,
                task.getProgressPercent(), logRemark);
        projectService.recalcProjectProgress(task.getProjectId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addDependency(PmTaskDependencyDTO dto)
    {
        if (dto == null || dto.getPredecessorTaskId() == null || dto.getSuccessorTaskId() == null)
        {
            throw new ServiceException("前置任务与后置任务不能为空");
        }
        if (Objects.equals(dto.getPredecessorTaskId(), dto.getSuccessorTaskId()))
        {
            throw new ServiceException("任务不能依赖自身");
        }
        PmProjectTask predecessor = requireTask(dto.getPredecessorTaskId());
        PmProjectTask successor = requireTask(dto.getSuccessorTaskId());
        if (!Objects.equals(predecessor.getProjectId(), successor.getProjectId()))
        {
            throw new ServiceException("依赖关系必须在同一项目内");
        }
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), predecessor.getProjectId()))
        {
            throw new ServiceException("项目ID与任务不一致");
        }
        projectService.requireEditableProject(predecessor.getProjectId());
        LambdaQueryWrapper<PmProjectTaskDependency> dupWrapper = Wrappers.lambdaQuery();
        dupWrapper.eq(PmProjectTaskDependency::getProjectId, predecessor.getProjectId())
                .eq(PmProjectTaskDependency::getPredecessorTaskId, dto.getPredecessorTaskId())
                .eq(PmProjectTaskDependency::getSuccessorTaskId, dto.getSuccessorTaskId());
        if (dependencyMapper.selectCount(dupWrapper) > 0)
        {
            throw new ServiceException("该依赖关系已存在");
        }
        List<PmProjectTaskDependency> edges = listDependencies(predecessor.getProjectId());
        if (wouldCreateCycle(edges, dto.getPredecessorTaskId(), dto.getSuccessorTaskId()))
        {
            throw new ServiceException("该依赖会形成环路，已阻止");
        }
        String type = StringUtils.hasText(dto.getDependencyType()) ? dto.getDependencyType() : "FS";
        if (!List.of("FS", "SS", "FF", "SF").contains(type))
        {
            throw new ServiceException("依赖类型仅支持 FS/SS/FF/SF");
        }
        PmProjectTaskDependency dependency = new PmProjectTaskDependency();
        dependency.setProjectId(predecessor.getProjectId());
        dependency.setPredecessorTaskId(dto.getPredecessorTaskId());
        dependency.setSuccessorTaskId(dto.getSuccessorTaskId());
        dependency.setDependencyType(type);
        dependency.setLagDays(dto.getLagDays() == null ? 0 : dto.getLagDays());
        dependencyMapper.insert(dependency);
        return dependency.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeDependency(Long id)
    {
        PmProjectTaskDependency dependency = dependencyMapper.selectById(id);
        if (dependency == null)
        {
            throw new ServiceException("依赖关系不存在或已删除");
        }
        projectService.requireEditableProject(dependency.getProjectId());
        dependencyMapper.deleteById(id);
        return true;
    }

    @Override
    public List<PmProjectTaskDependency> listDependencies(Long projectId)
    {
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmProjectTaskDependency> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectTaskDependency::getProjectId, projectId);
        return dependencyMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMemberStatus(Long taskId, Long memberId, String memberStatus, String remark)
    {
        if (!PmConstants.MEMBER_COMPLETED.equals(memberStatus)
                && !PmConstants.MEMBER_WITHDRAWN.equals(memberStatus))
        {
            throw new ServiceException("成员状态仅支持 COMPLETED / WITHDRAWN");
        }
        PmProjectTask task = requireTask(taskId);
        projectService.requireEditableProject(task.getProjectId());
        PmProjectTaskMember member = memberMapper.selectById(memberId);
        if (member == null || !Objects.equals(member.getTaskId(), taskId))
        {
            throw new ServiceException("任务成员不存在");
        }
        if (!PmConstants.MEMBER_ACTIVE.equals(member.getMemberStatus()))
        {
            throw new ServiceException("仅 ACTIVE 状态的成员可以变更个人责任状态");
        }
        member.setMemberStatus(memberStatus);
        member.setCompletedAt(PmConstants.MEMBER_COMPLETED.equals(memberStatus)
                ? LocalDateTime.now() : null);
        int rows = memberMapper.updateById(member);
        OptimisticLockUtils.checkUpdated(rows, "任务成员");
        writeTaskLog(task, PmConstants.TASK_LOG_ASSIGN, task.getStatus(), task.getStatus(),
                task.getProgressPercent(), task.getProgressPercent(),
                "成员 " + member.getUserId() + " 标记为 " + memberStatus
                        + (StringUtils.hasText(remark) ? "：" + remark : ""));
        return true;
    }

    /* ================= 内部方法 ================= */

    private PmProjectTask requireTask(Long id)
    {
        PmProjectTask task = taskMapper.selectById(id);
        if (task == null)
        {
            throw new ServiceException("任务不存在或已删除");
        }
        return task;
    }

    /**
     * 校验项目可编辑、阶段与父任务归属本项目，返回项目ID。
     */
    private Long validateTaskContext(Long projectId, Long phaseId, Long parentTaskId, Long selfId)
    {
        projectService.requireEditableProject(projectId);
        if (phaseId != null)
        {
            PmProjectPhase phase = phaseMapper.selectById(phaseId);
            if (phase == null || !Objects.equals(phase.getProjectId(), projectId))
            {
                throw new ServiceException("阶段不存在或不属于该项目");
            }
        }
        if (parentTaskId != null)
        {
            if (Objects.equals(parentTaskId, selfId))
            {
                throw new ServiceException("任务不能以自身为父任务");
            }
            PmProjectTask parent = taskMapper.selectById(parentTaskId);
            if (parent == null || !Objects.equals(parent.getProjectId(), projectId))
            {
                throw new ServiceException("父任务不存在或不属于该项目");
            }
            Set<Long> visited = new HashSet<>();
            visited.add(selfId == null ? -1L : selfId);
            PmProjectTask cursor = parent;
            while (cursor != null)
            {
                if (!visited.add(cursor.getId()))
                {
                    throw new ServiceException("父任务链形成环路，已阻止");
                }
                if (cursor.getParentTaskId() == null)
                {
                    break;
                }
                cursor = taskMapper.selectById(cursor.getParentTaskId());
            }
        }
        return projectId;
    }

    /**
     * 负责人/成员必须是存在且未停用的系统用户，停用或已删除用户不得被指派。
     */
    private void requireActiveUser(Long userId, String label)
    {
        SysUser user = userService.selectUserById(userId);
        if (user == null || "2".equals(user.getIsDeleted()))
        {
            throw new ServiceException(label + "用户不存在：" + userId);
        }
        if (!UserConstants.NORMAL.equals(user.getStatus()))
        {
            throw new ServiceException(label + "用户已停用：" + userId);
        }
    }

    /**
     * 整体替换任务成员：软删现有行后重建；is_primary 最多一人，主联系人同步为任务负责人。
     */
    private void replaceMembers(PmProjectTask task, List<PmTaskMemberSaveDTO> members)
    {
        List<PmTaskMemberSaveDTO> validMembers = new ArrayList<>();
        Set<Long> userIds = new HashSet<>();
        Integer primaryCount = 0;
        for (PmTaskMemberSaveDTO member : members)
        {
            if (member == null || member.getUserId() == null)
            {
                throw new ServiceException("任务成员的用户ID不能为空");
            }
            requireActiveUser(member.getUserId(), "任务成员");
            if (!userIds.add(member.getUserId()))
            {
                throw new ServiceException("任务成员重复：" + member.getUserId());
            }
            String role = StringUtils.hasText(member.getRoleCode())
                    ? member.getRoleCode() : PmConstants.MEMBER_ROLE_RESPONSIBLE;
            if (!PmConstants.MEMBER_ROLE_RESPONSIBLE.equals(role)
                    && !PmConstants.MEMBER_ROLE_COLLABORATOR.equals(role))
            {
                throw new ServiceException("成员角色仅支持 RESPONSIBLE / COLLABORATOR");
            }
            member.setRoleCode(role);
            if (Integer.valueOf(1).equals(member.getIsPrimary()))
            {
                primaryCount++;
            }
            validMembers.add(member);
        }
        if (primaryCount > 1)
        {
            throw new ServiceException("同一任务最多一名主联系人");
        }
        LambdaQueryWrapper<PmProjectTaskMember> deleteWrapper = Wrappers.lambdaQuery();
        deleteWrapper.eq(PmProjectTaskMember::getTaskId, task.getId());
        memberMapper.delete(deleteWrapper);
        Long primaryUserId = null;
        Long firstResponsible = null;
        for (PmTaskMemberSaveDTO member : validMembers)
        {
            PmProjectTaskMember row = new PmProjectTaskMember();
            row.setProjectId(task.getProjectId());
            row.setTaskId(task.getId());
            row.setUserId(member.getUserId());
            row.setRoleCode(member.getRoleCode());
            row.setIsPrimary(Integer.valueOf(1).equals(member.getIsPrimary()) ? 1 : 0);
            row.setResponsibility(member.getResponsibility());
            row.setAssignedBy(SecurityUtils.getUserId());
            row.setAssignedAt(LocalDateTime.now());
            row.setMemberStatus(PmConstants.MEMBER_ACTIVE);
            memberMapper.insert(row);
            if (row.getIsPrimary() == 1)
            {
                primaryUserId = member.getUserId();
            }
            if (firstResponsible == null && PmConstants.MEMBER_ROLE_RESPONSIBLE.equals(member.getRoleCode()))
            {
                firstResponsible = member.getUserId();
            }
        }
        Long ownerUserId = primaryUserId != null ? primaryUserId : firstResponsible;
        if (ownerUserId == null)
        {
            // 未配置共同负责人时保留任务负责人，owner_user_id 不允许置空
            return;
        }
        LambdaUpdateWrapper<PmProjectTask> updateWrapper = Wrappers.lambdaUpdate();
        updateWrapper.set(PmProjectTask::getOwnerUserId, ownerUserId)
                .eq(PmProjectTask::getId, task.getId());
        taskMapper.update(null, updateWrapper);
        task.setOwnerUserId(ownerUserId);
    }

    /**
     * 完成规则：所有 ACTIVE 的 RESPONSIBLE 成员都必须已标记个人责任完成；无共同责任人时视为负责人独立完成。
     */
    private void requireAllResponsibleCompleted(PmProjectTask task)
    {
        LambdaQueryWrapper<PmProjectTaskMember> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmProjectTaskMember::getTaskId, task.getId())
                .eq(PmProjectTaskMember::getRoleCode, PmConstants.MEMBER_ROLE_RESPONSIBLE)
                .eq(PmProjectTaskMember::getMemberStatus, PmConstants.MEMBER_ACTIVE);
        long unfinished = memberMapper.selectCount(wrapper);
        if (unfinished > 0)
        {
            throw new ServiceException("还有 " + unfinished + " 名共同负责人未完成个人责任，不能完成任务");
        }
    }

    /**
     * 新增边 pred→succ 是否会成环：从 succ 沿依赖正向遍历，若能到达 pred 即成环。
     */
    private boolean wouldCreateCycle(List<PmProjectTaskDependency> edges, Long predecessorId, Long successorId)
    {
        Deque<Long> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        queue.add(successorId);
        while (!queue.isEmpty())
        {
            Long current = queue.poll();
            if (!visited.add(current))
            {
                continue;
            }
            if (Objects.equals(current, predecessorId))
            {
                return true;
            }
            for (PmProjectTaskDependency edge : edges)
            {
                if (Objects.equals(edge.getPredecessorTaskId(), current))
                {
                    queue.add(edge.getSuccessorTaskId());
                }
            }
        }
        return false;
    }

    private void writeTaskLog(PmProjectTask task, String action, String fromStatus, String toStatus,
                              BigDecimal fromProgress, BigDecimal toProgress, String remark)
    {
        PmProjectTaskLog log = new PmProjectTaskLog();
        log.setProjectId(task.getProjectId());
        log.setTaskId(task.getId());
        log.setActionCode(action);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setFromProgress(fromProgress);
        log.setToProgress(toProgress);
        log.setActionRemark(remark);
        log.setOperatorUserId(SecurityUtils.getUserId());
        log.setOperatedAt(LocalDateTime.now());
        taskLogMapper.insert(log);
    }
}
