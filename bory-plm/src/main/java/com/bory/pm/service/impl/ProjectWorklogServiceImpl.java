package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.ProjectWorklog;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.mapper.ProjectWorklogMapper;
import com.bory.pm.service.IProjectService;
import com.bory.pm.service.IProjectWorklogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 项目工时服务实现
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class ProjectWorklogServiceImpl implements IProjectWorklogService
{
    private final ProjectWorklogMapper worklogMapper;
    private final ProjectTaskMapper taskMapper;
    private final IProjectService projectService;

    public ProjectWorklogServiceImpl(ProjectWorklogMapper worklogMapper,
                                       ProjectTaskMapper taskMapper,
                                       IProjectService projectService)
    {
        this.worklogMapper = worklogMapper;
        this.taskMapper = taskMapper;
        this.projectService = projectService;
    }

    @Override
    public IPage<ProjectWorklog> pageWorklogs(Page<ProjectWorklog> page, ProjectWorklog query,
                                                String beginDate, String endDate)
    {
        LambdaQueryWrapper<ProjectWorklog> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, ProjectWorklog::getProjectId, query.getProjectId())
                    .eq(query.getTaskId() != null, ProjectWorklog::getTaskId, query.getTaskId())
                    .eq(query.getUserId() != null, ProjectWorklog::getUserId, query.getUserId())
                    .eq(StringUtils.hasText(query.getRecordStatus()), ProjectWorklog::getRecordStatus, query.getRecordStatus());
        }
        if (StringUtils.hasText(beginDate))
        {
            wrapper.ge(ProjectWorklog::getWorkDate, parseDate(beginDate, "开始日期"));
        }
        if (StringUtils.hasText(endDate))
        {
            wrapper.le(ProjectWorklog::getWorkDate, parseDate(endDate, "结束日期"));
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
                    wrapper.eq(ProjectWorklog::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(ProjectWorklog::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(ProjectWorklog::getWorkDate).orderByDesc(ProjectWorklog::getGmtCreate);
        return worklogMapper.selectPage(page, wrapper);
    }

    @Override
    public ProjectWorklog getWorklogById(Long id)
    {
        ProjectWorklog worklog = worklogMapper.selectById(id);
        if (worklog == null)
        {
            throw new ServiceException("工时记录不存在或已删除");
        }
        return worklog;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createWorklog(ProjectWorklog worklog)
    {
        if (worklog == null || worklog.getTaskId() == null)
        {
            throw new ServiceException("工时必须关联任务");
        }
        ProjectTask task = taskMapper.selectById(worklog.getTaskId());
        if (task == null)
        {
            throw new ServiceException("任务不存在或已删除");
        }
        projectService.requireEditableProject(task.getProjectId());
        if (worklog.getProjectId() != null && !Objects.equals(worklog.getProjectId(), task.getProjectId()))
        {
            throw new ServiceException("项目ID与任务不一致");
        }
        validateHoursAndDate(worklog);
        worklog.setProjectId(task.getProjectId());
        if (worklog.getUserId() == null)
        {
            worklog.setUserId(SecurityUtils.getUserId());
        }
        worklog.setRecordStatus(ProjectConstants.WORKLOG_DRAFT);
        worklog.setSourceType("MANUAL");
        worklogMapper.insert(worklog);
        return worklog.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateWorklog(ProjectWorklog worklog)
    {
        if (worklog == null || worklog.getId() == null)
        {
            throw new ServiceException("工时记录ID不能为空");
        }
        OptimisticLockUtils.requireVersion(worklog.getVersion(), "工时记录");
        ProjectWorklog existing = getWorklogById(worklog.getId());
        projectService.requireEditableProject(existing.getProjectId());
        if (!ProjectConstants.WORKLOG_DRAFT.equals(existing.getRecordStatus()))
        {
            throw new ServiceException("仅草稿状态的工时可以修改");
        }
        if (worklog.getWorkDate() != null)
        {
            existing.setWorkDate(worklog.getWorkDate());
        }
        if (worklog.getWorkHours() != null)
        {
            existing.setWorkHours(worklog.getWorkHours());
        }
        if (worklog.getWorkContent() != null)
        {
            existing.setWorkContent(worklog.getWorkContent());
        }
        if (StringUtils.hasText(worklog.getWorkType()))
        {
            existing.setWorkType(worklog.getWorkType());
        }
        validateHoursAndDate(existing);
        existing.setVersion(worklog.getVersion());
        int rows = worklogMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, "工时记录");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmWorklog(Long id)
    {
        ProjectWorklog worklog = getWorklogById(id);
        projectService.requireEditableProject(worklog.getProjectId());
        if (!ProjectConstants.WORKLOG_DRAFT.equals(worklog.getRecordStatus()))
        {
            throw new ServiceException("仅草稿状态的工时可以确认");
        }
        worklog.setRecordStatus(ProjectConstants.WORKLOG_CONFIRMED);
        worklog.setConfirmedBy(SecurityUtils.getUserId());
        worklog.setConfirmedAt(LocalDateTime.now());
        int rows = worklogMapper.updateById(worklog);
        OptimisticLockUtils.checkUpdated(rows, "工时记录");
        recalcTaskActualHours(worklog.getTaskId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean voidWorklog(Long id, String reason)
    {
        ProjectWorklog worklog = getWorklogById(id);
        projectService.requireEditableProject(worklog.getProjectId());
        if (ProjectConstants.WORKLOG_VOID.equals(worklog.getRecordStatus()))
        {
            throw new ServiceException("工时记录已作废");
        }
        worklog.setRecordStatus(ProjectConstants.WORKLOG_VOID);
        if (StringUtils.hasText(reason))
        {
            worklog.setRemark(reason);
        }
        int rows = worklogMapper.updateById(worklog);
        OptimisticLockUtils.checkUpdated(rows, "工时记录");
        recalcTaskActualHours(worklog.getTaskId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteWorklogs(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的工时记录");
        }
        for (Long id : ids)
        {
            ProjectWorklog worklog = getWorklogById(id);
            if (!ProjectConstants.WORKLOG_DRAFT.equals(worklog.getRecordStatus()))
            {
                throw new ServiceException("仅草稿状态的工时可以删除，已确认的请作废");
            }
        }
        for (Long id : ids)
        {
            ProjectWorklog worklog = getWorklogById(id);
            projectService.requireEditableProject(worklog.getProjectId());
            worklogMapper.deleteById(id);
            recalcTaskActualHours(worklog.getTaskId());
        }
        return true;
    }

    /**
     * 任务实际工时 = 该任务 CONFIRMED 工时之和（回写 pm_project_task.actual_hours）。
     */
    private void recalcTaskActualHours(Long taskId)
    {
        if (taskId == null)
        {
            return;
        }
        QueryWrapper<ProjectWorklog> query = new QueryWrapper<>();
        query.select("COALESCE(SUM(work_hours), 0) AS total")
                .eq("task_id", taskId)
                .eq("record_status", ProjectConstants.WORKLOG_CONFIRMED);
        List<Map<String, Object>> rows = worklogMapper.selectMaps(query);
        BigDecimal total = BigDecimal.ZERO;
        if (!rows.isEmpty() && rows.get(0).get("total") != null)
        {
            total = new BigDecimal(rows.get(0).get("total").toString());
        }
        LambdaUpdateWrapper<ProjectTask> update = Wrappers.lambdaUpdate();
        update.set(ProjectTask::getActualHours, total).eq(ProjectTask::getId, taskId);
        taskMapper.update(null, update);
    }

    private void validateHoursAndDate(ProjectWorklog worklog)
    {
        if (worklog.getWorkHours() == null || worklog.getWorkHours().signum() <= 0)
        {
            throw new ServiceException("工时必须大于 0");
        }
        if (worklog.getWorkDate() == null)
        {
            throw new ServiceException("工时日期不能为空");
        }
        if (worklog.getWorkDate().isAfter(LocalDate.now()))
        {
            throw new ServiceException("工时日期不能是未来日期");
        }
    }

    private LocalDate parseDate(String value, String label)
    {
        try
        {
            return LocalDate.parse(value);
        }
        catch (DateTimeParseException e)
        {
            throw new ServiceException(label + "格式必须为 yyyy-MM-dd");
        }
    }
}
