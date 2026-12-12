package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.print.config.PrintProperties;
import com.bory.print.domain.PrintJob;
import com.bory.print.mapper.PrintJobMapper;
import com.bory.print.service.IPrintPrinterService;
import com.bory.print.service.IPrintTemplateService;
import com.bory.system.service.IBusinessCodeService;

/**
 * SENT 悬挂态回收单测（Q113 / BORY-12-0327）：
 * <ul>
 * <li>claim：0→1 的 CAS 必须写入 claimed_at（回收判定基准）；</li>
 * <li>reclaim：超时 SENT 未达上限退回 QUEUED 并计 retry_count，达上限置 FAILED；
 * CAS 抢输（迟到回报/并发实例）时静默跳过，不抛错不覆盖；</li>
 * <li>requeue：仅已发送可重派、他人任务按「不存在」口径拒绝、非 SENT 状态不落写；</li>
 * <li>cancel：取消面扩到 SENT，且以观测状态做 CAS，不覆盖并发回报。</li>
 * </ul>
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class PrintJobReclaimTest
{
    private static final Long SELF = 1001L;

    private static final Long OTHER = 2002L;

    private static final Long JOB_ID = 9300L;

    private static final String AGENT = "agent-A";

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PrintJob.class);
    }

    @Mock
    private PrintJobMapper printJobMapper;

    @Mock
    private IPrintTemplateService printTemplateService;

    @Mock
    private IPrintPrinterService printPrinterService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @Mock
    private PrintProperties printProperties;

    @InjectMocks
    private PrintJobServiceImpl service;

    // ---------- claim 写入 claimed_at ----------

    @Test
    void claimCasWritesClaimedAt()
    {
        stubJob(sentFreePrinter());
        when(printJobMapper.update(isNull(), any())).thenReturn(1);

        service.claimJob(JOB_ID, AGENT);

        LambdaUpdateWrapper<PrintJob> wrapper = captureUpdateWrapper();
        assertTrue(wrapper.getSqlSet().contains("claimed_at"), wrapper.getSqlSet());
        // eq 守卫仍是「仅待打印可认领」
        assertTrue(wrapper.getTargetSql().contains("status ="), wrapper.getTargetSql());
        assertTrue(wrapper.getParamNameValuePairs().containsValue(PrintJob.STAT_QUEUED),
                wrapper.getParamNameValuePairs().toString());
        assertTrue(wrapper.getParamNameValuePairs().values().stream().anyMatch(v -> v instanceof Date),
                "claimed_at 必须随认领写入时间戳");
    }

    // ---------- reclaim 超时回收 ----------

    @Test
    void reclaimStaleSentBackToQueuedWithinRetryLimit()
    {
        Date stale = hoursAgo(1);
        PrintJob hung = sentJob(stale, 1);
        when(printProperties.getSentTimeoutMinutes()).thenReturn(10);
        when(printProperties.getClaimMaxRetry()).thenReturn(3);
        when(printJobMapper.selectList(any())).thenReturn(List.of(hung));
        when(printJobMapper.update(isNull(), any())).thenReturn(1);

        int processed = service.reclaimTimeoutSentJobs();

        assertEquals(1, processed);
        LambdaUpdateWrapper<PrintJob> wrapper = captureUpdateWrapper();
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("status ="), sql);
        assertTrue(sql.contains("claimed_at ="), "CAS 必须锁定 claimed_at，防与迟到回报互踩: " + sql);
        // 退回待打印、清代理、claimed_at 置回 null、重试计数 +1（2/3 未达上限）
        assertTrue(wrapper.getParamNameValuePairs().containsValue(PrintJob.STAT_QUEUED),
                wrapper.getParamNameValuePairs().toString());
        assertTrue(wrapper.getParamNameValuePairs().containsValue(2),
                "retry_count 应递增到 2，实得 " + wrapper.getParamNameValuePairs());
        assertTrue(wrapper.getParamNameValuePairs().containsValue(stale),
                "eq 守卫应绑定观测到的 claimed_at");
    }

    @Test
    void reclaimMarksFailedWhenRetryLimitReached()
    {
        PrintJob exhausted = sentJob(hoursAgo(2), 3);
        when(printProperties.getSentTimeoutMinutes()).thenReturn(10);
        when(printProperties.getClaimMaxRetry()).thenReturn(3);
        when(printJobMapper.selectList(any())).thenReturn(List.of(exhausted));
        when(printJobMapper.update(isNull(), any())).thenReturn(1);

        int processed = service.reclaimTimeoutSentJobs();

        assertEquals(1, processed);
        LambdaUpdateWrapper<PrintJob> wrapper = captureUpdateWrapper();
        assertTrue(wrapper.getParamNameValuePairs().containsValue(PrintJob.STAT_FAILED),
                "达重试上限应置失败留痕: " + wrapper.getParamNameValuePairs());
        assertTrue(!wrapper.getParamNameValuePairs().containsValue(PrintJob.STAT_QUEUED));
    }

    @Test
    void reclaimSkipsWhenCasLostToLateReport()
    {
        // 迟到回报抢先更新 ⇒ CAS 抢输 ⇒ 本轮计 0、不抛错（多实例并发扫描幂等）
        when(printProperties.getSentTimeoutMinutes()).thenReturn(10);
        when(printProperties.getClaimMaxRetry()).thenReturn(3);
        when(printJobMapper.selectList(any())).thenReturn(List.of(sentJob(hoursAgo(1), 0)));
        when(printJobMapper.update(isNull(), any())).thenReturn(0);

        assertEquals(0, service.reclaimTimeoutSentJobs());
    }

    // ---------- requeue 手动重派 ----------

    @Test
    void requeueOwnSentJobSucceedsAndClearsAgent()
    {
        stubJob(sentJob(hoursAgo(1), 0));
        when(printJobMapper.update(isNull(), any())).thenReturn(1);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mockSelf(mocked);

            assertEquals(1, service.requeueJob(JOB_ID, "代理掉线改派"));
        }
        LambdaUpdateWrapper<PrintJob> wrapper = captureUpdateWrapper();
        assertTrue(wrapper.getSqlSet().contains("agent_code"), wrapper.getSqlSet());
        assertTrue(wrapper.getSqlSet().contains("claimed_at"), wrapper.getSqlSet());
        assertTrue(wrapper.getParamNameValuePairs().containsValue(PrintJob.STAT_QUEUED),
                wrapper.getParamNameValuePairs().toString());
        assertTrue(wrapper.getTargetSql().contains("status ="),
                "eq 守卫必须锁定已发送状态: " + wrapper.getTargetSql());
    }

    @Test
    void requeueForeignJobRejectedWithoutWrite()
    {
        PrintJob foreign = sentJob(hoursAgo(1), 0);
        foreign.setPrintBy(OTHER);
        stubJob(foreign);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mockSelfReadonly(mocked);

            ServiceException e = assertThrows(ServiceException.class, () -> service.requeueJob(JOB_ID, null));
            assertEquals("打印任务不存在或已删除", e.getMessage());
            verify(printJobMapper, never()).update(any(), any());
        }
    }

    @Test
    void requeueNonSentJobRejected()
    {
        stubJob(jobOf(PrintJob.STAT_QUEUED, null, null));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mockSelfReadonly(mocked);

            ServiceException e = assertThrows(ServiceException.class, () -> service.requeueJob(JOB_ID, null));
            assertEquals("仅已发送任务可重派", e.getMessage());
            verify(printJobMapper, never()).update(any(), any());
        }
    }

    // ---------- cancel 取消面扩到 SENT ----------

    @Test
    void cancelSentJobAllowedWithCasGuard()
    {
        stubJob(sentJob(hoursAgo(1), 0));
        when(printJobMapper.update(isNull(), any())).thenReturn(1);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mockSelf(mocked);

            assertEquals(1, service.cancelJob(JOB_ID, "悬挂人工取消"));
        }
        LambdaUpdateWrapper<PrintJob> wrapper = captureUpdateWrapper();
        assertTrue(wrapper.getParamNameValuePairs().containsValue(PrintJob.STAT_CANCELLED),
                wrapper.getParamNameValuePairs().toString());
        assertTrue(wrapper.getTargetSql().contains("status ="),
                "eq 守卫按观测状态锁定，不覆盖并发回报: " + wrapper.getTargetSql());
        verify(printJobMapper, never()).updateById(any(PrintJob.class));
    }

    @Test
    void cancelFinishedJobRejected()
    {
        stubJob(jobOf(PrintJob.STAT_SUCCESS, null, null));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mockSelfReadonly(mocked);

            ServiceException e = assertThrows(ServiceException.class, () -> service.cancelJob(JOB_ID, null));
            assertEquals("仅待打印/已发送任务可取消", e.getMessage());
            verify(printJobMapper, never()).update(any(), any());
        }
    }

    @Test
    void cancelLostRaceReportsStateChanged()
    {
        stubJob(jobOf(PrintJob.STAT_QUEUED, null, null));
        when(printJobMapper.update(isNull(), any())).thenReturn(0);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mockSelf(mocked);

            ServiceException e = assertThrows(ServiceException.class, () -> service.cancelJob(JOB_ID, null));
            assertTrue(e.getMessage().contains("状态已变更"), e.getMessage());
        }
    }

    // ---------- helpers ----------

    private static PrintJob sentFreePrinter()
    {
        PrintJob job = jobOf(PrintJob.STAT_QUEUED, null, null);
        job.setPrinterCode(null);
        return job;
    }

    private static PrintJob sentJob(Date claimedAt, Integer retryCount)
    {
        PrintJob job = jobOf(PrintJob.STAT_SENT, claimedAt, retryCount);
        job.setAgentCode(AGENT);
        return job;
    }

    private static PrintJob jobOf(String status, Date claimedAt, Integer retryCount)
    {
        PrintJob job = new PrintJob();
        job.setId(JOB_ID);
        job.setJobNo("PJ202612200001-AB7K9M");
        job.setPrintBy(SELF);
        job.setStatus(status);
        job.setClaimedAt(claimedAt);
        job.setRetryCount(retryCount);
        return job;
    }

    private static Date hoursAgo(long hours)
    {
        return new Date(System.currentTimeMillis() - hours * 3600_000L);
    }

    private void stubJob(PrintJob job)
    {
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);
    }

    private static void mockSelf(MockedStatic<SecurityUtils> mocked)
    {
        mocked.when(SecurityUtils::isAdmin).thenReturn(false);
        mocked.when(SecurityUtils::getUserId).thenReturn(SELF);
        mocked.when(SecurityUtils::getUsername).thenReturn("tester");
    }

    /** 拒绝路径在读取 getUsername 前抛出：只 stub 归属校验用到的两项，避免严格桩报未用桩 */
    private static void mockSelfReadonly(MockedStatic<SecurityUtils> mocked)
    {
        mocked.when(SecurityUtils::isAdmin).thenReturn(false);
        mocked.when(SecurityUtils::getUserId).thenReturn(SELF);
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<PrintJob> captureUpdateWrapper()
    {
        ArgumentCaptor<Wrapper<PrintJob>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(printJobMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<PrintJob>) captor.getValue();
    }
}
