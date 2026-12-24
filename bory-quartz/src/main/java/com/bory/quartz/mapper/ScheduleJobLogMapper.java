package com.bory.quartz.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.quartz.domain.ScheduleJobLog;

/**
 * 调度任务日志信息 数据层
 * <p>
 * 有意不绑 BaseMapper：sys_job_log 只有 create_time，缺 create_by/update_by/update_time/remark，
 * 而实体继承 BaseEntity，MP 的自动 SQL 会把这些不存在的列拼进 insert/select（见闸门 R09 豁免表）。
 * 分页照旧走 XML，只是把 IPage 放进方法签名让拦截器改写 SQL。
 * 
 * @author bory
 */
public interface ScheduleJobLogMapper
{
    /**
     * 获取quartz调度器日志的计划任务
     * 
     * @param jobLog 调度日志信息
     * @return 调度任务日志集合
     */
    public List<ScheduleJobLog> selectJobLogList(ScheduleJobLog jobLog);

    /**
     * 分页查询调度任务日志列表
     * <p>
     * page 必须是**第一个**参数：MP 的分页拦截器只在方法签名里出现 IPage 时才改写 SQL；
     * 查询对象要加 @Param，否则多参数被打成 ParamMap，XML 里的裸属性名解析不到、
     * test 条件静默恒假（闸门 R27）。selectJobLogList 保留给导出不分页用。
     */
    public List<ScheduleJobLog> selectJobLogPage(IPage<ScheduleJobLog> page, @Param("jobLog") ScheduleJobLog jobLog);

    /**
     * 查询所有调度任务日志
     *
     * @return 调度任务日志列表
     */
    public List<ScheduleJobLog> selectJobLogAll();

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
     * @return 结果
     */
    public int insertJobLog(ScheduleJobLog jobLog);

    /**
     * 批量删除调度日志信息
     * 
     * @param logIds 需要删除的数据ID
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
     * 删除保留期之前的调度日志（单批上限 limit，供服务层循环分批）
     *
     * @param cutoffDays 保留天数（只删该天数之前的行）
     * @param limit 单批删除上限
     * @return 删除行数
     */
    public int cleanJobLogBefore(@Param("cutoffDays") int cutoffDays, @Param("limit") int limit);
}
