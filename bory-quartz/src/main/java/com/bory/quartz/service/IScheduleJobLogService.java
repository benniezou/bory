package com.bory.quartz.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.quartz.domain.ScheduleJobLog;

/**
 * 定时任务调度日志信息信息 服务层
 * 
 * @author bory
 */
public interface IScheduleJobLogService
{
    /**
     * 获取quartz调度器日志的计划任务
     * 
     * @param jobLog 调度日志信息
     * @return 调度任务日志集合
     */
    public List<ScheduleJobLog> selectJobLogList(ScheduleJobLog jobLog);

    /**
     * 分页查询调度日志列表（page 透传到 Mapper，拦截器在此改写 SQL）
     */
    public IPage<ScheduleJobLog> selectJobLogPage(IPage<ScheduleJobLog> page, ScheduleJobLog jobLog);

    /**
     * 通过调度任务日志ID查询调度信息
     * 
     * @param jobLogId 调度任务日志ID
     * @return 调度任务日志对象信息
     */
    public ScheduleJobLog selectJobLogById(Long jobLogId);

    /**
     * 新增任务日志
     * 
     * @param jobLog 调度日志信息
     */
    public void addJobLog(ScheduleJobLog jobLog);

    /**
     * 批量删除调度日志信息
     * 
     * @param logIds 需要删除的日志ID
     * @return 结果
     */
    public int deleteJobLogByIds(Long[] logIds);

    /**
     * 删除任务日志
     * 
     * @param jobId 调度日志ID
     * @return 结果
     */
    public int deleteJobLogById(Long jobId);

    /**
     * 清理保留期之前的调度日志（分批删除）
     *
     * @param retentionDays 保留天数（30~3650）
     * @return 删除行数
     */
    public int cleanJobLog(int retentionDays);
}
