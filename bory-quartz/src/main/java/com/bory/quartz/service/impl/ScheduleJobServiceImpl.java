package com.bory.quartz.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.bory.common.constant.ScheduleConstants;
import com.bory.common.exception.ServiceException;
import com.bory.common.exception.job.TaskException;
import com.bory.common.utils.StringUtils;
import com.bory.quartz.domain.ScheduleJob;
import com.bory.quartz.mapper.ScheduleJobMapper;
import com.bory.quartz.service.IScheduleJobService;
import com.bory.quartz.util.CronUtils;
import com.bory.quartz.util.ScheduleUtils;

/**
 * 定时任务调度信息 服务层
 * 
 * @author bory
 */
@Service
public class ScheduleJobServiceImpl extends ServiceImpl<ScheduleJobMapper, ScheduleJob> implements IScheduleJobService
{
    private static final Logger log = LoggerFactory.getLogger(ScheduleJobServiceImpl.class);

    @Autowired
    private Scheduler scheduler;

    @Autowired
    private ScheduleJobMapper jobMapper;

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
        List<ScheduleJob> jobList = jobMapper.selectJobAll();
        int failed = 0;
        int paused = 0;
        for (ScheduleJob job : jobList)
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
    public List<ScheduleJob> selectJobList(ScheduleJob job)
    {
        return jobMapper.selectJobList(job);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     */
    @Override
    public IPage<ScheduleJob> selectJobPage(IPage<ScheduleJob> page, ScheduleJob job)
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
    public ScheduleJob selectJobById(Long jobId)
    {
        return jobMapper.selectJobById(jobId);
    }

    /**
     * 按组名+任务名精确查询：数据调度每次保存都要核对一次，
     * 用 selectJobList 的 like 查询再内存过滤会多扫同组全部任务。
     */
    @Override
    public ScheduleJob selectJobByGroupAndName(String jobGroup, String jobName)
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
    public int pauseJob(ScheduleJob job) throws SchedulerException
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
    public int resumeJob(ScheduleJob job) throws SchedulerException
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
     * <p>BORY-12-0343：调度器摘除推迟到事务提交成功之后。此前"先删 DB 再删调度器"且异常即回滚，
     * 会出现库里行还在、调度器条目已没了的分裂；回滚场景调度器必须保持原样。
     * 无活动事务同步（监听器直调等非代理路径）时按原语义立即执行。</p>
     *
     * @param job 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteJob(ScheduleJob job) throws SchedulerException
    {
        if (job == null || job.getJobId() == null)
        {
            // 空对象是调用方/批量入口该拦的脏输入，这里兜底为空操作，不 NPE 也不误清调度器
            log.warn("deleteJob 入参为空或缺少任务ID，已忽略：job={}", job);
            return 0;
        }
        Long jobId = job.getJobId();
        String jobGroup = job.getJobGroup();
        int rows = jobMapper.deleteJobById(jobId);
        if (rows > 0)
        {
            final JobKey jobKey = ScheduleUtils.getJobKey(jobId, jobGroup);
            deferSchedulerAction(() -> scheduler.deleteJob(jobKey));
        }
        return rows;
    }

    /**
     * 批量删除调度信息
     *
     * <p>BORY-12-0343：先整批校验（null ID、库中不存在的 ID）再执行。任一 ID 非法即抛
     * {@link ServiceException} 整批拒绝——此前循环里对不存在的 ID 直接 deleteJob(null) 抛 NPE，
     * 事务回滚恢复了已删的库行，但调度器条目已被摘除，库与调度器分裂。</p>
     *
     * @param jobIds 需要删除的任务ID
     * @return 结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteJobByIds(Long[] jobIds) throws SchedulerException
    {
        if (jobIds == null || jobIds.length == 0)
        {
            return;
        }
        List<ScheduleJob> jobs = new ArrayList<>(jobIds.length);
        List<Long> invalid = new ArrayList<>();
        for (Long jobId : jobIds)
        {
            ScheduleJob job = jobId == null ? null : jobMapper.selectJobById(jobId);
            if (job == null)
            {
                invalid.add(jobId);
            }
            else
            {
                jobs.add(job);
            }
        }
        if (!invalid.isEmpty())
        {
            throw new ServiceException("定时任务不存在，已取消本次删除，jobId="
                    + invalid.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        for (ScheduleJob job : jobs)
        {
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
    public int changeStatus(ScheduleJob job) throws SchedulerException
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
    public boolean run(ScheduleJob job) throws SchedulerException
    {
        boolean result = false;
        Long jobId = job.getJobId();
        String jobGroup = job.getJobGroup();
        ScheduleJob properties = selectJobById(job.getJobId());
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
    public int insertJob(ScheduleJob job) throws SchedulerException, TaskException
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
     * <p>BORY-12-0344（取修复方向①：允许改组、以库中旧键为准摘除）：调度器键由
     * (TASK_CLASS_NAME+jobId, jobGroup) 决定，改 jobGroup 等于换键，createScheduleJob 的
     * replace 只覆盖新键、旧组名下的 JobDetail/Trigger 会残留成双份调度。因此必须回查库里的
     * 旧组名（此前的"补丁带了组名/状态就跳过 SELECT"优化拿不到旧键，予以取消），新键注册仍在
     * 事务内（失败回滚、调度器不受影响），旧键摘除推迟到提交成功后。</p>
     *
     * @param job 调度信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateJob(ScheduleJob job) throws SchedulerException, TaskException
    {
        Long jobId = job.getJobId();
        ScheduleJob properties = jobId == null ? null : selectJobById(jobId);
        if (properties == null)
        {
            throw new ServiceException("定时任务不存在或已过期，jobId=" + jobId);
        }
        String oldGroup = properties.getJobGroup();
        // 组名只在没传时回退库值：传了就按入参改组（调度器侧由 updateSchedulerJob 换键）
        if (StringUtils.isEmpty(job.getJobGroup()))
        {
            job.setJobGroup(oldGroup);
        }
        // 库里的状态是权威值：补丁不带状态时按库值注册，否则编辑已暂停任务会被静默激活
        if (StringUtils.isEmpty(job.getStatus()))
        {
            job.setStatus(properties.getStatus());
        }
        int rows = jobMapper.updateJob(job);
        if (rows > 0)
        {
            updateSchedulerJob(job, oldGroup);
        }
        return rows;
    }

    /**
     * 更新调度器：新键按 createScheduleJob 的 replace 语义注册；
     * 组名变化时旧键（{@code oldGroup} 组下同一 jobId）在事务提交成功后摘除，
     * 注册失败回滚则旧调度原样保留，不会出现"库里没改、调度器先丢任务"。
     *
     * @param job 任务对象（jobGroup 已是本次生效的新组名）
     * @param oldGroup 库里变更前的任务组名
     */
    public void updateSchedulerJob(ScheduleJob job, String oldGroup) throws SchedulerException, TaskException
    {
        // createScheduleJob 内部按 replace 语义覆盖同名任务（含已存在的触发器），
        // 不再先 checkExists + deleteJob，省两次 JobStore 往返
        ScheduleUtils.createScheduleJob(scheduler, job);
        String newGroup = job.getJobGroup();
        if (StringUtils.isNotEmpty(oldGroup) && !oldGroup.equals(newGroup))
        {
            final JobKey staleKey = ScheduleUtils.getJobKey(job.getJobId(), oldGroup);
            deferSchedulerAction(() -> scheduler.deleteJob(staleKey));
        }
    }

    /**
     * 调度器动作与事务对齐：事务同步活跃（@Transactional 代理路径）时注册 afterCommit 延迟执行，
     * 回滚则完全不碰调度器；无活动同步时按原语义立即执行。延迟路径里调度器异常只记日志——
     * 此刻库已提交，再向调用方抛错只会误导"整单失败"，残留条目由启动 init 的全量重建兜底。
     */
    private void deferSchedulerAction(SchedulerAction action) throws SchedulerException
    {
        if (!TransactionSynchronizationManager.isSynchronizationActive())
        {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization()
        {
            @Override
            public void afterCommit()
            {
                try
                {
                    action.run();
                }
                catch (Exception e)
                {
                    log.error("事务提交后同步 Quartz 调度器失败，待任务重启加载时自愈", e);
                }
            }
        });
    }

    /** 会抛 SchedulerException 的调度器动作 */
    @FunctionalInterface
    private interface SchedulerAction
    {
        void run() throws SchedulerException;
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
