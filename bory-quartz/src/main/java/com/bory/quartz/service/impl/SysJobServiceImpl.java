package com.bory.quartz.service.impl;

import java.util.List;
import jakarta.annotation.PostConstruct;
import org.quartz.JobDataMap;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.bory.common.constant.ScheduleConstants;
import com.bory.common.exception.job.TaskException;
import com.bory.common.utils.StringUtils;
import com.bory.quartz.domain.SysJob;
import com.bory.quartz.mapper.SysJobMapper;
import com.bory.quartz.service.ISysJobService;
import com.bory.quartz.util.CronUtils;
import com.bory.quartz.util.ScheduleUtils;

/**
 * 定时任务调度信息 服务层
 * 
 * @author bory
 */
@Service
public class SysJobServiceImpl extends ServiceImpl<SysJobMapper, SysJob> implements ISysJobService
{
    private static final Logger log = LoggerFactory.getLogger(SysJobServiceImpl.class);

    @Autowired
    private Scheduler scheduler;

    @Autowired
    private SysJobMapper jobMapper;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    /**
     * 项目启动时，初始化定时器 主要是防止手动修改数据库导致未同步到定时任务处理（注：不能手动修改数据库ID和任务组名，否则会导致脏数据）
     *
     * <p>逐条容错：单条任务 cron 非法或注册失败只记日志，不阻断应用启动。</p>
     */
    @PostConstruct
    public void init() throws SchedulerException
    {
        if (!schedulerEnabled)
        {
            log.warn("bory.scheduler.enabled=false：本节点不加载定时任务，调度由唯一调度节点负责");
            return;
        }
        scheduler.clear();
        List<SysJob> jobList = jobMapper.selectJobAll();
        int failed = 0;
        int paused = 0;
        for (SysJob job : jobList)
        {
            if (StringUtils.isEmpty(job.getCronExpression()) || !CronUtils.isValid(job.getCronExpression()))
            {
                failed++;
                log.warn("定时任务跳过：cron 表达式无效, jobId={}, jobName={}, cron={}",
                        job.getJobId(), job.getJobName(), job.getCronExpression());
                continue;
            }
            try
            {
                ScheduleUtils.createScheduleJob(scheduler, job);
                if (ScheduleConstants.Status.PAUSE.getValue().equals(job.getStatus()))
                {
                    paused++;
                }
            }
            catch (Exception e)
            {
                failed++;
                log.error("定时任务恢复失败, jobId={}, jobName={}", job.getJobId(), job.getJobName(), e);
            }
        }
        log.info("定时任务初始化完成, 总数={}, 暂停={}, 失败={}", jobList.size(), paused, failed);
    }

    /**
     * 获取quartz调度器的计划任务列表
     * 
     * @param job 调度信息
     * @return
     */
    @Override
    public List<SysJob> selectJobList(SysJob job)
    {
        return jobMapper.selectJobList(job);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     */
    @Override
    public IPage<SysJob> selectJobPage(IPage<SysJob> page, SysJob job)
    {
        page.setRecords(baseMapper.selectJobPage(page, job));
        return page;
    }

    /**
     * 通过调度任务ID查询调度信息
     * 
     * @param jobId 调度任务ID
     * @return 调度任务对象信息
     */
    @Override
    public SysJob selectJobById(Long jobId)
    {
        return jobMapper.selectJobById(jobId);
    }

    /**
     * 按组名+任务名精确查询：数据调度每次保存都要核对一次，
     * 用 selectJobList 的 like 查询再内存过滤会多扫同组全部任务。
     */
    @Override
    public SysJob selectJobByGroupAndName(String jobGroup, String jobName)
    {
        if (StringUtils.isEmpty(jobGroup) || StringUtils.isEmpty(jobName))
        {
            return null;
        }
        return jobMapper.selectJobByGroupAndName(jobGroup, jobName);
    }

    /**
     * 暂停任务
     * 
     * @param job 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int pauseJob(SysJob job) throws SchedulerException
    {
        Long jobId = job.getJobId();
        String jobGroup = job.getJobGroup();
        job.setStatus(ScheduleConstants.Status.PAUSE.getValue());
        int rows = jobMapper.updateJob(job);
        if (rows > 0)
        {
            scheduler.pauseJob(ScheduleUtils.getJobKey(jobId, jobGroup));
        }
        return rows;
    }

    /**
     * 恢复任务
     * 
     * @param job 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int resumeJob(SysJob job) throws SchedulerException
    {
        Long jobId = job.getJobId();
        String jobGroup = job.getJobGroup();
        job.setStatus(ScheduleConstants.Status.NORMAL.getValue());
        int rows = jobMapper.updateJob(job);
        if (rows > 0)
        {
            scheduler.resumeJob(ScheduleUtils.getJobKey(jobId, jobGroup));
        }
        return rows;
    }

    /**
     * 删除任务后，所对应的trigger也将被删除
     * 
     * @param job 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteJob(SysJob job) throws SchedulerException
    {
        Long jobId = job.getJobId();
        String jobGroup = job.getJobGroup();
        int rows = jobMapper.deleteJobById(jobId);
        if (rows > 0)
        {
            scheduler.deleteJob(ScheduleUtils.getJobKey(jobId, jobGroup));
        }
        return rows;
    }

    /**
     * 批量删除调度信息
     * 
     * @param jobIds 需要删除的任务ID
     * @return 结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteJobByIds(Long[] jobIds) throws SchedulerException
    {
        for (Long jobId : jobIds)
        {
            SysJob job = jobMapper.selectJobById(jobId);
            deleteJob(job);
        }
    }

    /**
     * 任务调度状态修改
     * 
     * @param job 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int changeStatus(SysJob job) throws SchedulerException
    {
        int rows = 0;
        String status = job.getStatus();
        if (ScheduleConstants.Status.NORMAL.getValue().equals(status))
        {
            rows = resumeJob(job);
        }
        else if (ScheduleConstants.Status.PAUSE.getValue().equals(status))
        {
            rows = pauseJob(job);
        }
        return rows;
    }

    /**
     * 立即运行任务
     * 
     * @param job 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean run(SysJob job) throws SchedulerException
    {
        boolean result = false;
        Long jobId = job.getJobId();
        String jobGroup = job.getJobGroup();
        SysJob properties = selectJobById(job.getJobId());
        // 参数
        JobDataMap dataMap = new JobDataMap();
        dataMap.put(ScheduleConstants.TASK_PROPERTIES, properties);
        JobKey jobKey = ScheduleUtils.getJobKey(jobId, jobGroup);
        if (scheduler.checkExists(jobKey))
        {
            result = true;
            scheduler.triggerJob(jobKey, dataMap);
        }
        return result;
    }

    /**
     * 新增任务
     * 
     * @param job 调度信息 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertJob(SysJob job) throws SchedulerException, TaskException
    {
        job.setStatus(ScheduleConstants.Status.PAUSE.getValue());
        int rows = jobMapper.insertJob(job);
        if (rows > 0)
        {
            ScheduleUtils.createScheduleJob(scheduler, job);
        }
        return rows;
    }

    /**
     * 更新任务的时间表达式
     * 
     * @param job 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateJob(SysJob job) throws SchedulerException, TaskException
    {
        // 任务组/状态只在没传时才回查：编辑请求一般两者都带，能省一条 SELECT
        String jobGroup = job.getJobGroup();
        if (StringUtils.isEmpty(jobGroup) || StringUtils.isEmpty(job.getStatus()))
        {
            SysJob properties = selectJobById(job.getJobId());
            if (StringUtils.isEmpty(jobGroup))
            {
                jobGroup = properties.getJobGroup();
            }
            // 库里的状态是权威值：补丁不带状态时按库值注册，否则编辑已暂停任务会被静默激活
            if (StringUtils.isEmpty(job.getStatus()))
            {
                job.setStatus(properties.getStatus());
            }
        }
        int rows = jobMapper.updateJob(job);
        if (rows > 0)
        {
            updateSchedulerJob(job, jobGroup);
        }
        return rows;
    }

    /**
     * 更新任务
     * 
     * @param job 任务对象
     * @param jobGroup 任务组名
     */
    public void updateSchedulerJob(SysJob job, String jobGroup) throws SchedulerException, TaskException
    {
        // 库里的任务组是权威值：补丁对象没带组名时用它兜底
        if (StringUtils.isNotEmpty(jobGroup) && !jobGroup.equals(job.getJobGroup()))
        {
            job.setJobGroup(jobGroup);
        }
        // createScheduleJob 内部按 replace 语义覆盖同名任务（含已存在的触发器），
        // 不再先 checkExists + deleteJob，省两次 JobStore 往返
        ScheduleUtils.createScheduleJob(scheduler, job);
    }

    /**
     * 校验cron表达式是否有效
     * 
     * @param cronExpression 表达式
     * @return 结果
     */
    @Override
    public boolean checkCronExpressionIsValid(String cronExpression)
    {
        return CronUtils.isValid(cronExpression);
    }
}
