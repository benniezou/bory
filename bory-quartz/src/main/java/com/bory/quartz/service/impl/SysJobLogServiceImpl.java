package com.bory.quartz.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.quartz.domain.SysJobLog;
import com.bory.quartz.mapper.SysJobLogMapper;
import com.bory.quartz.service.ISysJobLogService;

/**
 * 定时任务调度日志信息 服务层
 * <p>
 * 有意不继承 ServiceImpl<SysJobLogMapper, SysJobLog>：ServiceImpl 的泛型上界是
 * M extends BaseMapper&lt;T&gt;，而 SysJobLogMapper 因 sys_job_log 缺审计列被豁免掉
 * BaseMapper（见闸门 R09 的 NO_BASE_MAPPER），绑上来直接编译不过。
 * 该服务只提供 insert / 删除 / 清空，MP 的 IService 批量契约在这里没有使用方。
 * 
 * @author bory
 */
@Service
public class SysJobLogServiceImpl implements ISysJobLogService
{
    @Autowired
    private SysJobLogMapper jobLogMapper;

    /**
     * 获取quartz调度器日志的计划任务
     * 
     * @param jobLog 调度日志信息
     * @return 调度任务日志集合
     */
    @Override
    public List<SysJobLog> selectJobLogList(SysJobLog jobLog)
    {
        return jobLogMapper.selectJobLogList(jobLog);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     */
    @Override
    public IPage<SysJobLog> selectJobLogPage(IPage<SysJobLog> page, SysJobLog jobLog)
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
    public SysJobLog selectJobLogById(Long jobLogId)
    {
        return jobLogMapper.selectJobLogById(jobLogId);
    }

    /**
     * 新增任务日志
     * 
     * @param jobLog 调度日志信息
     */
    @Override
    public void addJobLog(SysJobLog jobLog)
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
     * 清空任务日志
     */
    @Override
    public void cleanJobLog()
    {
        jobLogMapper.cleanJobLog();
    }
}
