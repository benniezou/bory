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
import com.bory.print.domain.PrintJob;
import com.bory.print.domain.dto.PrintReportRequest;
import com.bory.print.mapper.PrintJobMapper;
import com.bory.print.service.IPrintPrinterService;
import com.bory.print.service.IPrintTemplateService;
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
class PrintJobReportGuardTest
{
    private static final Long JOB_ID = 9001L;

    private static final String JOB_NO = "PJ202612200001";

    private static final String ARCHIVED = "20261220/" + JOB_NO + ".pdf";

    @Mock
    private PrintJobMapper printJobMapper;

    @Mock
    private IPrintTemplateService printTemplateService;

    @Mock
    private IPrintPrinterService printPrinterService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private PrintJobServiceImpl service;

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
        PrintJob job = queuedJob();
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.reportResult(JOB_ID, request(hostile), "tester"));
        assertTrue(!e.getMessage().contains(hostile.replace('\u0000', ' ')),
                "异常消息不得回显上报路径：" + e.getMessage());
        verify(printJobMapper, org.mockito.Mockito.never()).updateById(any(PrintJob.class));
        assertEquals(null, job.getPdfPath());
    }

    @Test
    void acceptsServerArchiveRelative()
    {
        PrintJob job = queuedJob();
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);

        service.reportResult(JOB_ID, request(ARCHIVED), "tester");

        ArgumentCaptor<PrintJob> captor = ArgumentCaptor.forClass(PrintJob.class);
        verify(printJobMapper).updateById(captor.capture());
        assertEquals(ARCHIVED, captor.getValue().getPdfPath());
        assertEquals(PrintJob.STAT_SUCCESS, captor.getValue().getStatus());
    }

    @Test
    void blankPdfPathKeepsArchivedValue()
    {
        PrintJob job = queuedJob();
        job.setPdfPath("20261201/" + JOB_NO + ".pdf");
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);

        service.reportResult(JOB_ID, request(null), "tester");

        ArgumentCaptor<PrintJob> captor = ArgumentCaptor.forClass(PrintJob.class);
        verify(printJobMapper).updateById(captor.capture());
        assertEquals("20261201/" + JOB_NO + ".pdf", captor.getValue().getPdfPath());
    }

    private static PrintJob queuedJob()
    {
        PrintJob job = new PrintJob();
        job.setId(JOB_ID);
        job.setJobNo(JOB_NO);
        job.setStatus(PrintJob.STAT_QUEUED);
        return job;
    }

    private static PrintReportRequest request(String pdfPath)
    {
        PrintReportRequest request = new PrintReportRequest();
        request.setStatus(PrintJob.STAT_SUCCESS);
        request.setPdfPath(pdfPath);
        return request;
    }
}
