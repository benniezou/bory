package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.print.config.RenderProperties;
import com.bory.print.domain.Job;
import com.bory.print.domain.Template;
import com.bory.print.mapper.JobMapper;
import com.bory.print.service.IPrinterService;
import com.bory.print.service.ITemplateService;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * P4-054 / D-054：业务打印与 PDF 下载必须校验来源单据查询权限。
 */
class JobServiceImplSourcePermissionTest
{
    private static final String PURCHASE_ORDER = "PURCHASE_ORDER";

    private static final String PURCHASE_QUERY = "purchase:order:query";

    private JobServiceImpl service;

    private JobMapper printJobMapper;

    private ITemplateService printTemplateService;

    private IBusinessCodeService businessCodeService;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new JobServiceImpl();
        printJobMapper = mock(JobMapper.class);
        printTemplateService = mock(ITemplateService.class);
        businessCodeService = mock(IBusinessCodeService.class);
        inject("printJobMapper", printJobMapper);
        inject("printTemplateService", printTemplateService);
        inject("printPrinterService", mock(IPrinterService.class));
        inject("businessCodeService", businessCodeService);
        RenderProperties properties = new RenderProperties();
        inject("printProperties", properties);
        when(businessCodeService.generate("PRINT_JOB")).thenReturn("PJ001");
        when(printJobMapper.insert(any(Job.class))).thenReturn(1);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = JobServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private void approvedTemplate()
    {
        Template template = new Template();
        template.setId(1L);
        template.setTemplateCode("PO_TPL");
        template.setVersion(1);
        template.setStat(Template.STAT_APPROVED);
        template.setBizType(PURCHASE_ORDER);
        when(printTemplateService.selectTemplateById(1L)).thenReturn(template);
    }

    private Job purchaseJob()
    {
        Job job = new Job();
        job.setTemplateId(1L);
        job.setBizType(PURCHASE_ORDER);
        job.setBizId(88L);
        return job;
    }

    @Test
    void createJobRejectsWithoutSourceDocumentQueryPermission()
    {
        approvedTemplate();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(5L);
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            mocked.when(() -> SecurityUtils.hasPermi(PURCHASE_QUERY)).thenReturn(false);

            ServiceException e = assertThrows(ServiceException.class, () -> service.createJob(purchaseJob()));

            assertEquals(403, e.getCode());
            verify(printJobMapper, never()).insert(any(Job.class));
        }
    }

    @Test
    void createJobAllowsWithSourceDocumentQueryPermission()
    {
        approvedTemplate();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(5L);
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            mocked.when(() -> SecurityUtils.hasPermi(PURCHASE_QUERY)).thenReturn(true);

            Job created = service.createJob(purchaseJob());

            assertEquals(true, created.getJobNo().startsWith("PJ001-"));
            verify(printJobMapper).insert(any(Job.class));
        }
    }

    @Test
    void createJobSkipsCheckForUnmappedBizType()
    {
        Template template = new Template();
        template.setId(1L);
        template.setTemplateCode("ADHOC");
        template.setVersion(1);
        template.setStat(Template.STAT_APPROVED);
        template.setBizType("ADHOC");
        when(printTemplateService.selectTemplateById(1L)).thenReturn(template);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(5L);
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");

            Job job = purchaseJob();
            job.setBizType("ADHOC");
            service.createJob(job);

            verify(printJobMapper).insert(any(Job.class));
        }
    }

    @Test
    void adminBypassesSourceDocumentCheck()
    {
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(true);

            service.requireSourceDocumentPermission(purchaseJob());

            verify(printJobMapper, never()).selectById(anyLong());
        }
    }

    @Test
    void requireSourceDocumentPermissionRejectsWithoutPermission()
    {
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(() -> SecurityUtils.hasPermi(PURCHASE_QUERY)).thenReturn(false);

            ServiceException e = assertThrows(ServiceException.class,
                    () -> service.requireSourceDocumentPermission(purchaseJob()));

            assertEquals(403, e.getCode());
        }
    }

    @Test
    void requireSourceDocumentPermissionAllowsUnmappedOrEmptyBizType()
    {
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            Job job = purchaseJob();
            job.setBizType(null);
            service.requireSourceDocumentPermission(job);
            job.setBizType("LABEL");
            service.requireSourceDocumentPermission(job);
        }
    }

    @Test
    void reprintAlsoRequiresSourceDocumentPermission()
    {
        Job origin = purchaseJob();
        origin.setId(9L);
        origin.setPrintBy(5L);
        origin.setStatus(Job.STAT_SUCCESS);
        when(printJobMapper.selectById(9L)).thenReturn(origin);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::isAdmin).thenReturn(false);
            mocked.when(SecurityUtils::getUserId).thenReturn(5L);
            mocked.when(() -> SecurityUtils.hasPermi(PURCHASE_QUERY)).thenReturn(false);

            ServiceException e = assertThrows(ServiceException.class, () -> service.reprint(9L));

            assertEquals(403, e.getCode());
            verify(printJobMapper, never()).insert(any(Job.class));
        }
    }
}
