package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.print.config.RenderProperties;
import com.bory.print.domain.Job;
import com.bory.print.domain.Template;
import com.bory.print.mapper.JobMapper;
import com.bory.print.service.ITemplateService;

/**
 * 渲染治理单测：模板版本快照校验、历史归档不可变与完整性校验、打印日期固定为任务创建日。
 */
@ExtendWith(MockitoExtension.class)
class RenderArchiveGovernanceTest
{
    private static final Long JOB_ID = 9101L;

    private static final Long TEMPLATE_ID = 9201L;

    private static final String JOB_NO = "PJ202612200101";

    @Mock
    private JobMapper printJobMapper;

    @Mock
    private ITemplateService printTemplateService;

    @InjectMocks
    private RenderServiceImpl service;

    @TempDir
    Path storage;

    @BeforeEach
    void bindProperties() throws Exception
    {
        RenderProperties properties = new RenderProperties();
        properties.setStoragePath(storage.toString());
        Field field = RenderServiceImpl.class.getDeclaredField("properties");
        field.setAccessible(true);
        field.set(service, properties);
    }

    @Test
    void templateVersionMismatchIsRejectedBeforeRendering()
    {
        Job job = job();
        job.setTemplateVersion(2);
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);
        Template current = template(3);
        when(printTemplateService.selectTemplateById(TEMPLATE_ID)).thenReturn(current);

        ServiceException e = assertThrows(ServiceException.class, () -> service.renderJob(JOB_ID, "tester"));
        assertTrue(e.getMessage().contains("模板快照不一致"), "应拒绝版本不一致的模板：" + e.getMessage());
        verify(printJobMapper, never()).updateById(any(Job.class));
    }

    @Test
    void templateCodeMismatchIsRejectedBeforeRendering()
    {
        Job job = job();
        job.setTemplateCode("OTHER_TEMPLATE");
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);
        Template current = template(2);
        when(printTemplateService.selectTemplateById(TEMPLATE_ID)).thenReturn(current);

        ServiceException e = assertThrows(ServiceException.class, () -> service.renderJob(JOB_ID, "tester"));
        assertTrue(e.getMessage().contains("模板快照不一致"), "应拒绝编码不一致的模板：" + e.getMessage());
        verify(printJobMapper, never()).updateById(any(Job.class));
    }

    @Test
    void docxTemplateIsRejectedUntilEngineIntegrated()
    {
        Job job = job();
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);
        Template current = template(2);
        current.setTemplateType(Template.TYPE_DOCX);
        when(printTemplateService.selectTemplateById(TEMPLATE_ID)).thenReturn(current);

        ServiceException e = assertThrows(ServiceException.class, () -> service.renderJob(JOB_ID, "tester"));
        assertTrue(e.getMessage().contains("DOCX"), "应明确拒绝未接入的 DOCX 模板：" + e.getMessage());
        verify(printJobMapper, never()).updateById(any(Job.class));
    }

    @Test
    void renderJobKeepsExistingValidArchiveUntouched() throws Exception
    {
        byte[] archived = "%PDF-1.4 archived".getBytes();
        Path file = writeArchive(archived);
        Job job = job();
        job.setPdfPath("20261220/" + JOB_NO + ".pdf");
        job.setPdfSha256(sha256Hex(archived));
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);

        service.renderJob(JOB_ID, "tester");

        assertArrayEquals(archived, Files.readAllBytes(file));
        verifyNoInteractions(printTemplateService);
        verify(printJobMapper, never()).updateById(any(Job.class));
    }

    @Test
    void renderJobRejectsTamperedExistingArchiveWithoutOverwrite() throws Exception
    {
        byte[] archived = "%PDF-1.4 original".getBytes();
        byte[] tampered = "%PDF-1.4 tampered".getBytes();
        Path file = writeArchive(tampered);
        Job job = job();
        job.setPdfPath("20261220/" + JOB_NO + ".pdf");
        job.setPdfSha256(sha256Hex(archived));
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);

        ServiceException e = assertThrows(ServiceException.class, () -> service.renderJob(JOB_ID, "tester"));
        assertTrue(e.getMessage().contains("完整性校验失败"), "应拒绝被篡改的历史归档：" + e.getMessage());
        assertArrayEquals(tampered, Files.readAllBytes(file));
        verifyNoInteractions(printTemplateService);
        verify(printJobMapper, never()).updateById(any(Job.class));
    }

    @Test
    void printDateUsesJobCreationDate() throws Exception
    {
        Job job = job();
        Calendar calendar = Calendar.getInstance();
        calendar.set(2024, Calendar.MARCH, 5, 23, 30, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        job.setGmtCreate(calendar.getTime());
        job.setCreateBy("alice");

        java.lang.reflect.Method method = RenderServiceImpl.class.getDeclaredMethod("paramValues", Job.class, Map.class);
        method.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, String> values = (Map<String, String>) method.invoke(service, job, Collections.emptyMap());

        assertEquals("2024-03-05", values.get("printDate"));
        assertEquals("alice", values.get("printUser"));
    }

    private Path writeArchive(byte[] bytes) throws Exception
    {
        Path dir = Files.createDirectories(storage.resolve("20261220"));
        Path file = dir.resolve(JOB_NO + ".pdf");
        Files.write(file, bytes);
        return file;
    }

    private Job job()
    {
        Job job = new Job();
        job.setId(JOB_ID);
        job.setJobNo(JOB_NO);
        job.setTemplateId(TEMPLATE_ID);
        job.setTemplateCode("T1");
        job.setTemplateVersion(2);
        job.setStatus(Job.STAT_QUEUED);
        job.setGmtCreate(new Date());
        return job;
    }

    private Template template(int version)
    {
        Template template = new Template();
        template.setId(TEMPLATE_ID);
        template.setTemplateCode("T1");
        template.setTemplateType(Template.TYPE_HTML);
        template.setVersion(version);
        template.setStat(Template.STAT_APPROVED);
        template.setHtmlContent("<div>{{printDate}}</div>");
        return template;
    }

    private static String sha256Hex(byte[] bytes) throws Exception
    {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte b : digest)
        {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }
}
