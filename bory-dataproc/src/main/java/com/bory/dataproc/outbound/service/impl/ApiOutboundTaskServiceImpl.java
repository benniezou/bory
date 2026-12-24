package com.bory.dataproc.outbound.service.impl;

import java.util.Date;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.domain.ApiOutboundAttempt;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.mapper.ApiOutboundAttemptMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundTaskMapper;
import com.bory.dataproc.outbound.service.IApiOutboundTaskService;

/**
 * 外呼任务查询与处置实现。
 *
 * <p>重推/取消都走「条件 UPDATE + 影响行数」而不是先读后写：状态可能在上一次读取与本次写入之间
 * 被调度器改变，先读后写在并发下会把正在执行的任务改成 PENDING，导致同一请求发两次。
 *
 * @author bory
 */
@Service
public class ApiOutboundTaskServiceImpl implements IApiOutboundTaskService
{
    private final ApiOutboundTaskMapper taskMapper;
    private final ApiOutboundAttemptMapper attemptMapper;

    public ApiOutboundTaskServiceImpl(ApiOutboundTaskMapper taskMapper, ApiOutboundAttemptMapper attemptMapper)
    {
        this.taskMapper = taskMapper;
        this.attemptMapper = attemptMapper;
    }

    @Override
    public List<ApiOutboundTask> selectTaskList(ApiOutboundTask query)
    {
        return taskMapper.selectList(buildListWrapper(query));
    }

    @Override
    public IPage<ApiOutboundTask> selectTaskPage(Page<ApiOutboundTask> page, ApiOutboundTask query)
    {
        return taskMapper.selectPage(page, buildListWrapper(query));
    }

    private LambdaQueryWrapper<ApiOutboundTask> buildListWrapper(ApiOutboundTask query)
    {
        LambdaQueryWrapper<ApiOutboundTask> w = Wrappers.lambdaQuery();
        if (query != null)
        {
            w.eq(notBlank(query.getTenantId()), ApiOutboundTask::getTenantId, trim(query.getTenantId()));
            w.eq(notBlank(query.getStatus()), ApiOutboundTask::getStatus, trim(query.getStatus()));
            w.eq(notBlank(query.getTargetHost()), ApiOutboundTask::getTargetHost, trim(query.getTargetHost()));
            w.eq(notBlank(query.getBizType()), ApiOutboundTask::getBizType, trim(query.getBizType()));
            w.eq(notBlank(query.getBizTraceId()), ApiOutboundTask::getBizTraceId, trim(query.getBizTraceId()));
            w.eq(query.getTaskId() != null, ApiOutboundTask::getTaskId, query.getTaskId());
        }
        // 稳定排序：运维页翻第二页时若只按 create_time 排序，同一秒内的行会重复/漏行
        w.orderByDesc(ApiOutboundTask::getGmtCreate).orderByDesc(ApiOutboundTask::getTaskId);
        return w;
    }

    @Override
    public ApiOutboundTask selectTaskById(Long taskId)
    {
        if (taskId == null)
        {
            throw new ServiceException("任务号不能为空");
        }
        return taskMapper.selectById(taskId);
    }

    @Override
    public List<ApiOutboundAttempt> selectAttempts(Long taskId)
    {
        if (taskId == null)
        {
            throw new ServiceException("任务号不能为空");
        }
        return attemptMapper.selectList(Wrappers.<ApiOutboundAttempt>lambdaQuery()
                .eq(ApiOutboundAttempt::getTaskId, taskId)
                .orderByAsc(ApiOutboundAttempt::getAttemptNo));
    }

    @Override
    public long countByStatus(String status, String tenantId)
    {
        return taskMapper.selectCount(Wrappers.<ApiOutboundTask>lambdaQuery()
                .eq(notBlank(status), ApiOutboundTask::getStatus, trim(status))
                .eq(notBlank(tenantId), ApiOutboundTask::getTenantId, trim(tenantId)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int requeueForReplay(Long taskId, String operator)
    {
        if (taskId == null)
        {
            throw new ServiceException("任务号不能为空");
        }
        Date now = taskMapper.selectDbNow();
        return taskMapper.requeueForReplay(taskId, now, operator == null ? "SYSTEM" : operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancel(Long taskId, String operator)
    {
        if (taskId == null)
        {
            throw new ServiceException("任务号不能为空");
        }
        Date now = taskMapper.selectDbNow();
        return taskMapper.cancelTask(taskId, now, operator == null ? "SYSTEM" : operator);
    }

    private static boolean notBlank(String s)
    {
        return s != null && !s.isBlank();
    }

    private static String trim(String s)
    {
        return s == null ? null : s.trim();
    }
}
