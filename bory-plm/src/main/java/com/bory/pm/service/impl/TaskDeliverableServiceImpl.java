package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.DeliverableVersion;
import com.bory.pm.domain.ProjectDeliverable;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.TaskDeliverable;
import com.bory.pm.domain.dto.TaskDeliverableLinkDTO;
import com.bory.pm.mapper.DeliverableVersionMapper;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.mapper.TaskDeliverableMapper;
import com.bory.pm.service.IProjectService;
import com.bory.pm.service.ITaskDeliverableService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 任务-交付物关系服务实现（pm-spec §1.4/§3，A03 §8.1 四关系 + 五条完成规则）
 *
 * @author bory
 * @date 2026-12-27
 */
@Service
public class TaskDeliverableServiceImpl implements ITaskDeliverableService
{
    private final TaskDeliverableMapper linkMapper;
    private final ProjectTaskMapper taskMapper;
    private final ProjectDeliverableMapper deliverableMapper;
    private final DeliverableVersionMapper versionMapper;
    private final IProjectService projectService;

    public TaskDeliverableServiceImpl(TaskDeliverableMapper linkMapper,
                                        ProjectTaskMapper taskMapper,
                                        ProjectDeliverableMapper deliverableMapper,
                                        DeliverableVersionMapper versionMapper,
                                        IProjectService projectService)
    {
        this.linkMapper = linkMapper;
        this.taskMapper = taskMapper;
        this.deliverableMapper = deliverableMapper;
        this.versionMapper = versionMapper;
        this.projectService = projectService;
    }

    @Override
    public List<TaskDeliverable> listByTask(Long taskId)
    {
        ProjectTask task = requireTask(taskId);
        projectService.requireProjectReadAccess(task.getProjectId());
        LambdaQueryWrapper<TaskDeliverable> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(TaskDeliverable::getTaskId, taskId)
                .orderByDesc(TaskDeliverable::getLinkedAt);
        return linkMapper.selectList(wrapper);
    }

    @Override
    public List<TaskDeliverable> listByDeliverable(Long deliverableId)
    {
        ProjectDeliverable deliverable = deliverableMapper.selectById(deliverableId);
        if (deliverable == null)
        {
            throw new ServiceException("交付物不存在或已删除");
        }
        projectService.requireProjectReadAccess(deliverable.getProjectId());
        LambdaQueryWrapper<TaskDeliverable> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(TaskDeliverable::getDeliverableId, deliverableId)
                .orderByDesc(TaskDeliverable::getLinkedAt);
        return linkMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long link(Long taskId, TaskDeliverableLinkDTO dto)
    {
        if (dto == null || dto.getDeliverableId() == null)
        {
            throw new ServiceException("交付物ID不能为空");
        }
        String relation = dto.getRelationType();
        if (!ProjectConstants.TASK_DELIVERABLE_RELATIONS.contains(relation))
        {
            throw new ServiceException("关系类型仅支持 PRODUCES/CONTRIBUTES/USES/VERIFIES");
        }
        ProjectTask task = requireTask(taskId);
        projectService.requireEditableProject(task.getProjectId());
        ProjectDeliverable deliverable = deliverableMapper.selectById(dto.getDeliverableId());
        if (deliverable == null)
        {
            throw new ServiceException("交付物不存在或已删除");
        }
        if (!Objects.equals(deliverable.getProjectId(), task.getProjectId()))
        {
            throw new ServiceException("交付物与任务不属于同一项目");
        }
        // 一期两列唯一（AUDIT-002 §六，§9 C6 采用值）
        LambdaQueryWrapper<TaskDeliverable> dup = Wrappers.lambdaQuery();
        dup.eq(TaskDeliverable::getTaskId, taskId)
                .eq(TaskDeliverable::getDeliverableId, dto.getDeliverableId());
        if (linkMapper.selectCount(dup) > 0)
        {
            throw new ServiceException("该任务已关联此交付物（一期 task_id+deliverable_id 两列唯一）");
        }
        boolean primary = Integer.valueOf(1).equals(dto.getPrimaryFlag());
        if (primary)
        {
            // 完成规则①④：进度归属仅 PRODUCES 主关系，且同一交付物全项目仅一条 primary，防重复计入
            if (!ProjectConstants.RELATION_PRODUCES.equals(relation))
            {
                throw new ServiceException("primary_flag=1 仅允许用于 PRODUCES 关系");
            }
            LambdaQueryWrapper<TaskDeliverable> occupied = Wrappers.lambdaQuery();
            occupied.eq(TaskDeliverable::getDeliverableId, dto.getDeliverableId())
                    .eq(TaskDeliverable::getPrimaryFlag, 1);
            if (linkMapper.selectCount(occupied) > 0)
            {
                throw new ServiceException("该交付物已被其他任务设为进度归属主关系（primary_flag 防重复计算）");
            }
        }
        TaskDeliverable link = new TaskDeliverable();
        link.setTaskId(taskId);
        link.setDeliverableId(dto.getDeliverableId());
        link.setRelationType(relation);
        link.setPrimaryFlag(primary ? 1 : 0);
        link.setLinkedBy(SecurityUtils.getUsername());
        link.setLinkedAt(LocalDateTime.now());
        link.setRemark(dto.getRemark());
        try
        {
            linkMapper.insert(link);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该任务已关联此交付物（两列唯一键冲突）");
        }
        return link.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlink(Long id)
    {
        TaskDeliverable link = linkMapper.selectById(id);
        if (link == null)
        {
            throw new ServiceException("任务-交付物关系不存在或已删除");
        }
        ProjectTask task = requireTask(link.getTaskId());
        projectService.requireEditableProject(task.getProjectId());
        int rows = linkMapper.deleteById(id);
        OptimisticLockUtils.checkUpdated(rows, "任务-交付物关系");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlink(Long taskId, Long id)
    {
        TaskDeliverable link = linkMapper.selectById(id);
        if (link == null)
        {
            throw new ServiceException("任务-交付物关系不存在或已删除");
        }
        if (!Objects.equals(link.getTaskId(), taskId))
        {
            throw new ServiceException("任务-交付物关系不属于指定任务");
        }
        return unlink(id);
    }

    @Override
    public List<Long> listUnsatisfiedProduces(Long taskId)
    {
        ProjectTask task = requireTask(taskId);
        projectService.requireProjectReadAccess(task.getProjectId());
        LambdaQueryWrapper<TaskDeliverable> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(TaskDeliverable::getTaskId, taskId)
                .eq(TaskDeliverable::getRelationType, ProjectConstants.RELATION_PRODUCES);
        List<TaskDeliverable> produces = linkMapper.selectList(wrapper);
        if (produces.isEmpty())
        {
            return List.of();
        }
        List<Long> deliverableIds = produces.stream()
                .map(TaskDeliverable::getDeliverableId).collect(Collectors.toList());
        LambdaQueryWrapper<ProjectDeliverable> dWrapper = Wrappers.lambdaQuery();
        dWrapper.in(ProjectDeliverable::getId, deliverableIds);
        List<ProjectDeliverable> deliverables = deliverableMapper.selectList(dWrapper);
        LambdaQueryWrapper<DeliverableVersion> vWrapper = Wrappers.lambdaQuery();
        vWrapper.in(DeliverableVersion::getDeliverableId, deliverableIds)
                .eq(DeliverableVersion::getSubmitStatus, ProjectConstants.VERSION_ACCEPTED);
        Set<Long> acceptedIds = versionMapper.selectList(vWrapper).stream()
                .map(DeliverableVersion::getDeliverableId).collect(Collectors.toSet());
        return deliverables.stream()
                // 完成规则①：PRODUCES 且达交付要求（ACCEPTED 版本行，或存量有效交付状态兼容）；
                // 规则⑤：WAIVED 豁免后视为满足（DELIVERY_VALID 已含 WAIVED）
                .filter(d -> !acceptedIds.contains(d.getId())
                        && !ProjectConstants.DELIVERY_VALID.contains(d.getDeliveryStatus()))
                .map(ProjectDeliverable::getId)
                .collect(Collectors.toList());
    }

    private ProjectTask requireTask(Long taskId)
    {
        ProjectTask task = taskMapper.selectById(taskId);
        if (task == null)
        {
            throw new ServiceException("任务不存在或已删除");
        }
        return task;
    }
}
