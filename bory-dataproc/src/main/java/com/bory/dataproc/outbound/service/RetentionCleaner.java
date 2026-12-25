package com.bory.dataproc.outbound.service;

import java.time.Duration;
import java.util.Date;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundAttempt;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.mapper.ApiOutboundAttemptMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundOutboxMapper;
import com.bory.dataproc.outbound.mapper.ApiOutboundTaskMapper;

/**
 * 历史任务归档清理：先归档再删，分批推进。
 *
 * <p>三条硬约束：
 * <ul>
 *   <li><b>只清 SUCCESS</b>：DEAD_LETTER / FAILED_PERMANENT 是待人工处置的现场，自动删等于毁证据；</li>
 *   <li><b>cutoff 用数据库时钟</b>：应用与 DB 时区不一致（容器无 TZ 时差 8 小时）会把
 *       「刚完成 8 小时」的行当成一年前的清掉；</li>
 *   <li><b>分批 + 每批短事务</b>：一次性 DELETE 百万行会撑爆 undo 并长时间持锁，
 *       批大小与最大批数都来自 {@code bory.outbound.retention.*}。</li>
 * </ul>
 *
 * <p>归档用 {@code INSERT INTO ... SELECT} 而不是「读出来再写回去」：后者在千万级清理里
 * 会把 MEDIUMTEXT 报文整个拉进 JVM，既慢又可能 OOM。
 *
 * @author bory
 */
@Component
public class RetentionCleaner
{
    private final ApiOutboundTaskMapper taskMapper;
    private final ApiOutboundAttemptMapper attemptMapper;
    private final ApiOutboundOutboxMapper outboxMapper;
    private final OutboundProperties props;

    /** 每批归档+删除必须同一事务：归档成功而删除失败会留下双份，删除成功而归档失败会丢历史 */
    private TransactionTemplate transactionTemplate;

    private static final Logger log = LoggerFactory.getLogger(RetentionCleaner.class);

    public RetentionCleaner(ApiOutboundTaskMapper taskMapper, ApiOutboundAttemptMapper attemptMapper,
                            ApiOutboundOutboxMapper outboxMapper, OutboundProperties props)
    {
        this.taskMapper = taskMapper;
        this.attemptMapper = attemptMapper;
        this.outboxMapper = outboxMapper;
        this.props = props;
    }

    @Autowired(required = false)
    public void setTransactionManager(PlatformTransactionManager transactionManager)
    {
        this.transactionTemplate = transactionManager == null ? null : new TransactionTemplate(transactionManager);
    }

    /**
     * Quartz 入口 —— <b>必须无参</b>：{@code sys_job.invoke_target} 写
     * {@code apiOutboundDispatchTask.cleanExpiredTasks()}，带参反射调用会因找不到
     * 无参方法而直接失败，且失败只体现在任务日志里，很容易长期没人看。
     */
    public void cleanExpiredSuccessTasks()
    {
        CleanResult r = cleanNow(props.getRetention().getRetainDays());
        log.info("外呼历史清理完成：保留 {} 天，归档 {} 条，删除任务 {} 条，批数 {}",
                props.getRetention().getRetainDays(), r.archived(), r.deleted(), r.batches());
    }

    /**
     * 手工触发（运维页/测试）：清指定天数之前的 SUCCESS。
     *
     * @return 本轮统计，never null
     */
    public CleanResult cleanNow(int retainDays)
    {
        int days = Math.max(0, retainDays);
        int batch = Math.max(1, props.getRetention().getBatchSize());
        int maxBatches = Math.max(1, props.getRetention().getMaxBatches());
        Date now = taskMapper.selectDbNow();
        Date cutoff = new Date(now.getTime() - Duration.ofDays(days).toMillis());

        long archived = 0L;
        long deleted = 0L;
        int batches = 0;
        for (int i = 0; i < maxBatches; i++)
        {
            BatchResult b = cleanOneBatch(cutoff, batch);
            archived += b.archived();
            deleted += b.deleted();
            batches++;
            if (b.scanned() < batch)
            {
                break;
            }
            sleep(props.getRetention().getBatchSleepMillis());
        }
        return new CleanResult(archived, deleted, batches);
    }

    /** 单批：选行 → 归档任务与 attempt → 删子表 → 删主表，全在同一事务与同一批 task_id 集合上，不做二次扫描 */
    private BatchResult cleanOneBatch(Date cutoff, int batch)
    {
        if (transactionTemplate == null)
        {
            return doCleanOneBatch(cutoff, batch);
        }
        BatchResult result = transactionTemplate.execute(status -> doCleanOneBatch(cutoff, batch));
        return result == null ? new BatchResult(0, 0, 0) : result;
    }

    private BatchResult doCleanOneBatch(Date cutoff, int batch)
    {
        List<Long> ids = taskMapper.selectArchivableTaskIds(cutoff, batch);
        if (ids.isEmpty())
        {
            return new BatchResult(0, 0, 0);
        }
        int archived = 0;
        if (props.getRetention().isArchiveEnabled())
        {
            archived = attemptMapper.archiveTasks(ids);
            // attempt 行删除后不可恢复，必须和任务行同批同事务先归档；否则审计轨迹永久丢失
            attemptMapper.archiveAttempts(ids);
        }
        // 子表先删：它们只按 task_id 关联，主表先删就会留下删不掉也查不到的孤儿行
        attemptMapper.delete(Wrappers.<ApiOutboundAttempt>lambdaQuery().in(ApiOutboundAttempt::getTaskId, ids));
        outboxMapper.delete(Wrappers.<ApiOutboundOutbox>lambdaQuery().in(ApiOutboundOutbox::getTaskId, ids));
        int deleted = taskMapper.delete(Wrappers.<ApiOutboundTask>lambdaQuery()
                .in(ApiOutboundTask::getTaskId, ids)
                .eq(ApiOutboundTask::getStatus, "SUCCESS"));
        if (deleted != ids.size())
        {
            // 选中后状态被并发改变（或行被别的清理抢走）：整批回滚，避免 attempt/outbox 已删而任务仍在
            throw new IllegalStateException("外呼清理批次删除行数与选中不一致: selected=" + ids.size()
                    + ", deleted=" + deleted + "，回滚本批");
        }
        return new BatchResult(archived, deleted, ids.size());
    }

    /** 待清理量（走索引 COUNT，不锁行）：给巡检与容量告警用 */
    public long backlog()
    {
        Date now = taskMapper.selectDbNow();
        Date cutoff = new Date(now.getTime() - Duration.ofDays(Math.max(0, props.getRetention().getRetainDays()))
                .toMillis());
        Long n = taskMapper.selectCount(Wrappers.<ApiOutboundTask>lambdaQuery()
                .eq(ApiOutboundTask::getStatus, "SUCCESS")
                .lt(ApiOutboundTask::getGmtCreate, cutoff));
        return n == null ? 0L : n;
    }

    private static void sleep(long ms)
    {
        if (ms <= 0L)
        {
            return;
        }
        try
        {
            Thread.sleep(ms);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
    }

    /** 一轮清理的汇总 */
    public record CleanResult(long archived, long deleted, int batches)
    {
    }

    private record BatchResult(long archived, long deleted, int scanned)
    {
    }
}
