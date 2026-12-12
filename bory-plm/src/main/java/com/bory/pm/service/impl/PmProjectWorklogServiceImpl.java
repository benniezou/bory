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
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectTask;
import com.bory.pm.domain.PmProjectWorklog;
import com.bory.pm.mapper.PmProjectTaskMapper;
import com.bory.pm.mapper.PmProjectWorklogMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.IPmProjectWorklogService;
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
public class PmProjectWorklogServiceImpl implements IPmProjectWorklogService
{
    private final PmProjectWorklogMapper worklogMapper;
    private final PmProjectTaskMapper taskMapper;
    private final IPmProjectService projectService;

    public PmProjectWorklogServiceImpl(PmProjectWorklogMapper worklogMapper,
                                       PmProjectTaskMapper taskMapper,
                                       IPmProjectService projectService)
    {
        this.worklogMapper = worklogMapper;
        this.taskMapper = taskMapper;
        this.projectService = projectService;
    }

    @Override
    public IPage<PmProjectWorklog> pageWorklogs(Page<PmProjectWorklog> page, PmProjectWorklog query,
                                                String beginDate, String endDate)
    {
        LambdaQueryWrapper<PmProjectWorklog> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmProjectWorklog::getProjectId, query.getProjectId())
                    .eq(query.getTaskId() != null, PmProjectWorklog::getTaskId, query.getTaskId())
                    .eq(query.getUserId() != null, PmProjectWorklog::getUserId, query.getUserId())
                    .eq(StringUtils.hasText(query.getRecordStatus()), PmProjectWorklog::getRecordStatus, query.getRecordStatus());
        }
        if (StringUtils.hasText(beginDate))
        {
            wrapper.ge(PmProjectWorklog::getWorkDate, parseDate(beginDate, "开始日期"));
        }
        if (StringUtils.hasText(endDate))
        {
            wrapper.le(PmProjectWorklog::getWorkDate, parseDate(endDate, "结束日期"));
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
                    wrapper.eq(PmProjectWorklog::getProjectId, -1L);
                }
                else
                {
                    wrapper.in(PmProjectWorklog::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmProjectWorklog::getWorkDate).orderByDesc(PmProjectWorklog::getGmtCreate);
        return worklogMapper.selectPage(page, wrapper);
    }

    @Override
    public PmProjectWorklog getWorklogById(Long id)
    {
        PmProjectWorklog worklog = worklogMapper.selectById(id);
        if (worklog == null)
        {
            throw new ServiceException("工时记录不存在或已删除");
        }
        return worklog;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createWorklog(PmProjectWorklog worklog)
    {
        if (worklog == null || worklog.getTaskId() == null)
        {
            throw new ServiceException("工时必须关联任务");
        }
        PmProjectTask task = taskMapper.selectById(worklog.getTaskId());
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
        worklog.setRecordStatus(PmConstants.WORKLOG_DRAFT);
        worklog.setSourceType("MANUAL");
        worklogMapper.insert(worklog);
        return worklog.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateWorklog(PmProjectWorklog worklog)
    {
        if (worklog == null || worklog.getId() == null)
        {
            throw new ServiceException("工时记录ID不能为空");
        }
        OptimisticLockUtils.requireVersion(worklog.getVersion(), "工时记录");
        PmProjectWorklog existing = getWorklogById(worklog.getId());
        projectService.requireEditableProject(existing.getProjectId());
        if (!PmConstants.WORKLOG_DRAFT.equals(existing.getRecordStatus()))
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
        PmProjectWorklog worklog = getWorklogById(id);
        projectService.requireEditableProject(worklog.getProjectId());
        if (!PmConstants.WORKLOG_DRAFT.equals(worklog.getRecordStatus()))
        {
            throw new ServiceException("仅草稿状态的工时可以确认");
        }
        worklog.setRecordStatus(PmConstants.WORKLOG_CONFIRMED);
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
        PmProjectWorklog worklog = getWorklogById(id);
        projectService.requireEditableProject(worklog.getProjectId());
        if (PmConstants.WORKLOG_VOID.equals(worklog.getRecordStatus()))
        {
            throw new ServiceException("工时记录已作废");
        }
        worklog.setRecordStatus(PmConstants.WORKLOG_VOID);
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
            PmProjectWorklog worklog = getWorklogById(id);
            if (!PmConstants.WORKLOG_DRAFT.equals(worklog.getRecordStatus()))
            {
                throw new ServiceException("仅草稿状态的工时可以删除，已确认的请作废");
            }
        }
        for (Long id : ids)
        {
            PmProjectWorklog worklog = getWorklogById(id);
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
        QueryWrapper<PmProjectWorklog> query = new QueryWrapper<>();
        query.select("COALESCE(SUM(work_hours), 0) AS total")
                .eq("task_id", taskId)
                .eq("record_status", PmConstants.WORKLOG_CONFIRMED);
        List<Map<String, Object>> rows = worklogMapper.selectMaps(query);
        BigDecimal total = BigDecimal.ZERO;
        if (!rows.isEmpty() && rows.get(0).get("total") != null)
        {
            total = new BigDecimal(rows.get(0).get("total").toString());
        }
        LambdaUpdateWrapper<PmProjectTask> update = Wrappers.lambdaUpdate();
        update.set(PmProjectTask::getActualHours, total).eq(PmProjectTask::getId, taskId);
        taskMapper.update(null, update);
    }

    private void validateHoursAndDate(PmProjectWorklog worklog)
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
