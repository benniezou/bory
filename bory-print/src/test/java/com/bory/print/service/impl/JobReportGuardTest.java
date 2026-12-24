package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.print.domain.Job;
import com.bory.print.domain.dto.ReportRequest;
import com.bory.print.mapper.JobMapper;
import com.bory.print.service.IPrinterService;
import com.bory.print.service.ITemplateService;
import com.bory.system.service.IBusinessCodeService;

/**
 * 结果上报 pdfPath 入库守卫单测（BORY-12-0324）：
 * reportResult 只接受服务端归档生成的 {@code yyyyMMdd/<任务号>.pdf}；
 * 穿越、绝对路径、非 .pdf、指向他任务归档一律拒绝且不落库、不外显路径原文；
 * 空值不覆盖既有归档（保留代理下载环节回填的口径）。
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class JobReportGuardTest
{
    private static final Long JOB_ID = 9001L;

    private static final String JOB_NO = "PJ202612200001";

    private static final String ARCHIVED = "20261220/" + JOB_NO + ".pdf";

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

    @ParameterizedTest
    @ValueSource(strings = {
            "../../../../etc/passwd",
            "/proc/1/environ",
            "/tmp/" + JOB_NO + ".pdf",
            "20261220/../../../home/bory/.ssh/id_rsa.pdf",
            "20261220/" + JOB_NO + ".txt",
            "20261220/" + JOB_NO + ".pdf\u0000.png",
            "20261220/OTHERJOB.pdf",
            "application.yml"
    })
    void rejectsHostilePdfPathWithoutPersisting(String hostile)
    {
        Job job = queuedJob();
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.reportResult(JOB_ID, request(hostile), "tester"));
        assertTrue(!e.getMessage().contains(hostile.replace('\u0000', ' ')),
                "异常消息不得回显上报路径：" + e.getMessage());
        verify(printJobMapper, org.mockito.Mockito.never()).updateById(any(Job.class));
        assertEquals(null, job.getPdfPath());
    }

    @Test
    void acceptsServerArchiveRelative()
    {
        Job job = queuedJob();
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);

        service.reportResult(JOB_ID, request(ARCHIVED), "tester");

        ArgumentCaptor<Job> captor = ArgumentCaptor.forClass(Job.class);
        verify(printJobMapper).updateById(captor.capture());
        assertEquals(ARCHIVED, captor.getValue().getPdfPath());
        assertEquals(Job.STAT_SUCCESS, captor.getValue().getStatus());
    }

    @Test
    void blankPdfPathKeepsArchivedValue()
    {
        Job job = queuedJob();
        job.setPdfPath("20261201/" + JOB_NO + ".pdf");
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);

        service.reportResult(JOB_ID, request(null), "tester");

        ArgumentCaptor<Job> captor = ArgumentCaptor.forClass(Job.class);
        verify(printJobMapper).updateById(captor.capture());
        assertEquals("20261201/" + JOB_NO + ".pdf", captor.getValue().getPdfPath());
    }

    private static Job queuedJob()
    {
        Job job = new Job();
        job.setId(JOB_ID);
        job.setJobNo(JOB_NO);
        job.setStatus(Job.STAT_QUEUED);
        return job;
    }

    private static ReportRequest request(String pdfPath)
    {
        ReportRequest request = new ReportRequest();
        request.setStatus(Job.STAT_SUCCESS);
        request.setPdfPath(pdfPath);
        return request;
    }
}
