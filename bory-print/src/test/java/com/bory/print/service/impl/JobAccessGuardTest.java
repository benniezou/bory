package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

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
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.print.domain.Job;
import com.bory.print.domain.dto.ReportRequest;
import com.bory.print.mapper.JobMapper;
import com.bory.print.service.IPrinterService;
import com.bory.print.service.ITemplateService;
import com.bory.system.service.IBusinessCodeService;

/**
 * 打印任务归属收敛单测（Q112 / BORY-12-0326）：
 * <ul>
 * <li>list：非管理员强制按 printBy=本人收敛，管理员不受限；</li>
 * <li>按 id 的读取（selectAccessibleJobById）与状态变更（cancel/report/reprint）：
 * 他人任务与不存在任务同口径拒绝，不回显存在性；</li>
 * <li>jobNo：编码中心日内序号后追加 6 位随机段，防枚举且保留可检索性。</li>
 * </ul>
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class JobAccessGuardTest
{
    private static final Long SELF = 1001L;

    private static final Long OTHER = 2002L;

    private static final Long JOB_ID = 9100L;

    /** 编码中心产出的日内序号部分 */
    private static final String SEQ = "PJ202612200001";

    private static final String NOT_FOUND = "打印任务不存在或已删除";

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Job.class);
    }

    @Mock
    private JobMapper printJobMapper;

    @Mock
    private ITemplateService printTemplateService;

    @Mock
    private IPrinterService printPrinterService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private JobServiceImpl service;

    // ---------- 列表收敛 ----------

    @Test
    void listForNonAdminIsForcedToOwnPrintBy()
    {
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(SELF);
            when(printJobMapper.selectPage(any(), any())).thenReturn(new Page<>());

            // 客户端伪造他人 printBy 也不能放大可见面
            Job query = new Job();
            query.setPrintBy(OTHER);
            service.selectJobPage(new Page<>(1, 10), query);

            LambdaQueryWrapper<Job> wrapper = captureWrapper();
            String sql = wrapper.getTargetSql();
            // 强制按 print_by 收敛，且绑定当前登录用户而非客户端传入的 printBy
            assertTrue(sql.contains("print_by ="), sql);
            assertTrue(wrapper.getParamNameValuePairs().containsValue(SELF),
                    "归属条件参数必须绑定当前登录用户，而非客户端传入的 printBy");
            assertTrue(!wrapper.getParamNameValuePairs().containsValue(OTHER));
        }
    }

    @Test
    void listForAdminIsNotConverged()
    {
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(true);
            when(printJobMapper.selectPage(any(), any())).thenReturn(new Page<>());

            service.selectJobPage(new Page<>(1, 10), new Job());

            LambdaQueryWrapper<Job> wrapper = captureWrapper();
            assertTrue(!wrapper.getTargetSql().contains("print_by"), wrapper.getTargetSql());
        }
    }

    // ---------- 按 id 读取归属校验 ----------

    @Test
    void foreignJobReadIsReportedAsNotFound()
    {
        stubJob(job(OTHER, Job.STAT_SUCCESS));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(SELF);

            ServiceException e = assertThrows(ServiceException.class,
                    () -> service.selectAccessibleJobById(JOB_ID));
            assertEquals(NOT_FOUND, e.getMessage());
        }
    }

    @Test
    void ownJobReadSucceeds()
    {
        Job own = job(SELF, Job.STAT_SUCCESS);
        stubJob(own);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(SELF);

            assertEquals(own, service.selectAccessibleJobById(JOB_ID));
        }
    }

    @Test
    void adminReadsAnyJob()
    {
        stubJob(job(OTHER, Job.STAT_SUCCESS));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(true);

            assertNotNull(service.selectAccessibleJobById(JOB_ID));
        }
    }

    // ---------- 状态变更归属校验 ----------

    @Test
    void cancelForeignJobRejectedWithoutWrite()
    {
        stubJob(job(OTHER, Job.STAT_QUEUED));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(SELF);

            ServiceException e = assertThrows(ServiceException.class, () -> service.cancelJob(JOB_ID, "x"));
            assertEquals(NOT_FOUND, e.getMessage());
            verify(printJobMapper, never()).updateById(any(Job.class));
        }
    }

    @Test
    void reportForeignJobRejectedWithoutWrite()
    {
        stubJob(job(OTHER, Job.STAT_QUEUED));
        ReportRequest request = new ReportRequest();
        request.setStatus(Job.STAT_SUCCESS);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(SELF);

            ServiceException e = assertThrows(ServiceException.class, () -> service.reportResult(JOB_ID, request));
            assertEquals(NOT_FOUND, e.getMessage());
            verify(printJobMapper, never()).updateById(any(Job.class));
        }
    }

    @Test
    void reportOwnJobStillSucceeds()
    {
        stubJob(job(SELF, Job.STAT_QUEUED));
        ReportRequest request = new ReportRequest();
        request.setStatus(Job.STAT_SUCCESS);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(SELF);
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");

            service.reportResult(JOB_ID, request);
            verify(printJobMapper).updateById(any(Job.class));
        }
    }

    @Test
    void reprintForeignJobRejectedWithoutInsert()
    {
        stubJob(job(OTHER, Job.STAT_SUCCESS));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(SELF);

            ServiceException e = assertThrows(ServiceException.class, () -> service.reprint(JOB_ID));
            assertEquals(NOT_FOUND, e.getMessage());
            verify(printJobMapper, never()).insert(any(Job.class));
        }
    }

    // ---------- jobNo 不可预测段 ----------

    @Test
    void reprintJobNoCarriesUnpredictableSuffixAndKeepsPrefixQueryable()
    {
        Job origin = job(SELF, Job.STAT_SUCCESS);
        stubJob(origin);
        when(businessCodeService.generate("PRINT_JOB")).thenReturn(SEQ, SEQ);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(SELF);
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");

            service.reprint(JOB_ID);
            service.reprint(JOB_ID);

            ArgumentCaptor<Job> captor = ArgumentCaptor.forClass(Job.class);
            verify(printJobMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
            String first = captor.getAllValues().get(0).getJobNo();
            String second = captor.getAllValues().get(1).getJobNo();
            // 前缀仍为编码中心日内序号（like 检索与归档路径链路不变），尾部 6 位随机段防枚举
            assertTrue(first.startsWith(SEQ + "-"), first);
            assertTrue(first.substring(SEQ.length() + 1).matches("[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{6}"), first);
            assertNotEquals(first, second, "同日连发任务的 jobNo 必须不同（随机段生效）");
            assertEquals(SELF, captor.getAllValues().get(0).getPrintBy());
        }
    }

    // ---------- helpers ----------

    private static Job job(Long printBy, String status)
    {
        Job job = new Job();
        job.setId(JOB_ID);
        job.setJobNo("PJ202612200001-AB7K9M");
        job.setPrintBy(printBy);
        job.setStatus(status);
        return job;
    }

    private void stubJob(Job job)
    {
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<Job> captureWrapper()
    {
        ArgumentCaptor<Wrapper<Job>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(printJobMapper).selectPage(any(), captor.capture());
        return (LambdaQueryWrapper<Job>) captor.getValue();
    }

    @Test
    void paramNameMapSanity()
    {
        // 防 MyBatis-Plus 版本行为漂移：paramNameValuePairs 应承载 eq 条件值
        Job q = new Job();
        q.setStatus(Job.STAT_QUEUED);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(true);
            when(printJobMapper.selectPage(any(), any())).thenReturn(new Page<>());
            service.selectJobPage(new Page<>(1, 10), q);
            LambdaQueryWrapper<Job> wrapper = captureWrapper();
            wrapper.getTargetSql();
            Map<?, ?> params = wrapper.getParamNameValuePairs();
            assertTrue(params.containsValue(Job.STAT_QUEUED), params.toString());
        }
    }
}
