package com.bory.quartz.service.impl;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.exception.ServiceException;
import com.bory.quartz.domain.ScheduleJobLog;
import com.bory.quartz.mapper.ScheduleJobLogMapper;
import com.bory.quartz.service.IScheduleJobLogService;

/**
 * 定时任务调度日志信息 服务层
 * <p>
 * 有意不继承 ServiceImpl<ScheduleJobLogMapper, ScheduleJobLog>：ServiceImpl 的泛型上界是
 * M extends BaseMapper&lt;T&gt;，而 ScheduleJobLogMapper 因 sys_job_log 缺审计列被豁免掉
 * BaseMapper（见闸门 R09 的 NO_BASE_MAPPER），绑上来直接编译不过。
 * 该服务只提供 insert / 删除 / 清空，MP 的 IService 批量契约在这里没有使用方。
 * 
 * @author bory
 */
@Service
public class ScheduleJobLogServiceImpl implements IScheduleJobLogService
{
    /** 日志留存天数下限，防止误清空 */
    private static final int MIN_RETENTION_DAYS = 30;
    /** 日志留存天数上限 */
    private static final int MAX_RETENTION_DAYS = 3650;
    /** 单批删除行数，避免长事务锁表 */
    private static final int CLEAN_BATCH_SIZE = 5000;
    /** 单请求最多批数，防止无限删除 */
    private static final int MAX_CLEAN_ROUNDS = 200;

    private static final Logger log = LoggerFactory.getLogger(ScheduleJobLogServiceImpl.class);

    @Autowired
    private ScheduleJobLogMapper jobLogMapper;

    /**
     * 获取quartz调度器日志的计划任务
     * 
     * @param jobLog 调度日志信息
     * @return 调度任务日志集合
     */
    @Override
    public List<ScheduleJobLog> selectJobLogList(ScheduleJobLog jobLog)
    {
        return jobLogMapper.selectJobLogList(jobLog);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     */
    @Override
    public IPage<ScheduleJobLog> selectJobLogPage(IPage<ScheduleJobLog> page, ScheduleJobLog jobLog)
    {
        page.setRecords(jobLogMapper.selectJobLogPage(page, jobLog));
        return page;
    }

    /**
     * 通过调度任务日志ID查询调度信息
     * 
     * @param jobLogId 调度任务日志ID
     * @return 调度任务日志对象信息
     */
    @Override
    public ScheduleJobLog selectJobLogById(Long jobLogId)
    {
        return jobLogMapper.selectJobLogById(jobLogId);
    }

    /**
     * 新增任务日志
     * 
     * @param jobLog 调度日志信息
     */
    @Override
    public void addJobLog(ScheduleJobLog jobLog)
    {
        jobLogMapper.insertJobLog(jobLog);
    }

    /**
     * 批量删除调度日志信息
     * 
     * @param logIds 需要删除的数据ID
     * @return 结果
     */
    @Override
    public int deleteJobLogByIds(Long[] logIds)
    {
        return jobLogMapper.deleteJobLogByIds(logIds);
    }

    /**
     * 删除任务日志
     * 
     * @param jobId 调度日志ID
     */
    @Override
    public int deleteJobLogById(Long jobId)
    {
        return jobLogMapper.deleteJobLogById(jobId);
    }

    /**
     * 清理保留期之前的调度日志（分批删除，只删不整表清空）
     */
    @Override
    public int cleanJobLog(int retentionDays)
    {
        if (retentionDays < MIN_RETENTION_DAYS || retentionDays > MAX_RETENTION_DAYS)
        {
            throw new ServiceException("日志留存天数必须在 " + MIN_RETENTION_DAYS + "~" + MAX_RETENTION_DAYS + " 天之间");
        }
        int total = 0;
        for (int round = 0; round < MAX_CLEAN_ROUNDS; round++)
        {
            int deleted = jobLogMapper.cleanJobLogBefore(retentionDays, CLEAN_BATCH_SIZE);
            if (deleted <= 0)
            {
                break;
            }
            total += deleted;
        }
        log.info("调度日志按期清理完成：retentionDays={}，deletedRows={}", retentionDays, total);
        return total;
    }
}
