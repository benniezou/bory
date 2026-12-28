package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.print.config.RenderProperties;
import com.bory.print.domain.Job;
import com.bory.print.mapper.JobMapper;
import com.bory.print.service.ITemplateService;

/**
 * 下载端归档读取守卫单测（BORY-12-0324）：
 * loadPdf 对库中 pdfPath 先做 normalize + storage-path 前缀 + .pdf 后缀校验；
 * 穿越/绝对路径/非 PDF 一律拒绝且不回退渲染、不外显路径；合法归档正常读取。
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class LoadPdfGuardTest
{
    private static final Long JOB_ID = 9002L;

    private static final String JOB_NO = "PJ202612200002";

    @Mock
    private JobMapper printJobMapper;

    @Mock
    private ITemplateService printTemplateService;

    @InjectMocks
    private RenderServiceImpl service;

    @TempDir
    Path storage;

    private RenderProperties properties;

    @BeforeEach
    void bindProperties() throws Exception
    {
        properties = new RenderProperties();
        properties.setStoragePath(storage.toString());
        Field field = RenderServiceImpl.class.getDeclaredField("properties");
        field.setAccessible(true);
        field.set(service, properties);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../../../../etc/passwd",
            "/proc/1/environ",
            "/tmp/" + JOB_NO + ".pdf",
            "20261220/../../../home/bory/.ssh/id_rsa.pdf",
            "20261220/" + JOB_NO + ".yml",
            "20261220/anything.pdf\u0000.yml"
    })
    void hostilePdfPathIsRejectedWithoutReadingOrRendering(String hostile) throws Exception
    {
        // 模拟 report 端已被写入脏数据后，下载端仍拒绝读取（双端防线）
        stubJob(hostile);

        ServiceException e = assertThrows(ServiceException.class, () -> service.loadPdf(JOB_ID, "tester"));
        assertTrue(!e.getMessage().contains(hostile.replace('\u0000', ' '))
                        && !e.getMessage().contains(storage.toString()),
                "异常消息不得外显路径：" + e.getMessage());
        verifyNoInteractions(printTemplateService);
    }

    @Test
    void absoluteEscapeToRealSecretIsBlocked() throws Exception
    {
        Path outside = storage.getParent().resolve("secret-archive-" + JOB_NO + ".pdf");
        Files.write(outside, "TOP-SECRET".getBytes());
        try
        {
            stubJob(outside.toString());
            ServiceException e = assertThrows(ServiceException.class, () -> service.loadPdf(JOB_ID, "tester"));
            assertTrue(!e.getMessage().contains(outside.toString())
                            && !e.getMessage().contains("TOP-SECRET"),
                    "异常消息不得外显路径或文件内容：" + e.getMessage());
            verifyNoInteractions(printTemplateService);
        }
        finally
        {
            Files.deleteIfExists(outside);
        }
    }

    @Test
    void validArchiveInsideStorageIsReadDirectly() throws Exception
    {
        Path dir = Files.createDirectories(storage.resolve("20261220"));
        Path pdf = dir.resolve(JOB_NO + ".pdf");
        byte[] bytes = "%PDF-1.4 stub".getBytes();
        Files.write(pdf, bytes);
        stubJob("20261220/" + JOB_NO + ".pdf");

        assertArrayEquals(bytes, service.loadPdf(JOB_ID, "tester"));
        verifyNoInteractions(printTemplateService);
    }

    @Test
    void ioReadFailureMessageHidesServerPath() throws Exception
    {
        Path dir = Files.createDirectories(storage.resolve("20261220"));
        Path pdf = dir.resolve(JOB_NO + ".pdf");
        Files.write(pdf, "%PDF-1.4 stub".getBytes());
        assumeTrue(pdf.toFile().setReadable(false) && !Files.isReadable(pdf),
                "root 身份下无法模拟读权限拒绝，跳过");
        try
        {
            stubJob("20261220/" + JOB_NO + ".pdf");
            ServiceException e = assertThrows(ServiceException.class, () -> service.loadPdf(JOB_ID, "tester"));
            assertTrue(!e.getMessage().contains(storage.toString())
                            && !e.getMessage().contains(JOB_NO),
                    "读取失败消息不得外显路径：" + e.getMessage());
        }
        finally
        {
            pdf.toFile().setReadable(true);
        }
    }

    @Test
    void validArchiveWithMatchingShaIsServed() throws Exception
    {
        Path dir = Files.createDirectories(storage.resolve("20261220"));
        Path pdf = dir.resolve(JOB_NO + ".pdf");
        byte[] bytes = "%PDF-1.4 stub".getBytes();
        Files.write(pdf, bytes);
        stubJob("20261220/" + JOB_NO + ".pdf", sha256Hex(bytes));

        assertArrayEquals(bytes, service.loadPdf(JOB_ID, "tester"));
        verifyNoInteractions(printTemplateService);
    }

    @Test
    void tamperedArchiveIsRejectedWithoutRendering() throws Exception
    {
        Path dir = Files.createDirectories(storage.resolve("20261220"));
        Path pdf = dir.resolve(JOB_NO + ".pdf");
        byte[] stored = "%PDF-1.4 original".getBytes();
        byte[] tampered = "%PDF-1.4 tampered".getBytes();
        Files.write(pdf, tampered);
        stubJob("20261220/" + JOB_NO + ".pdf", sha256Hex(stored));

        ServiceException e = assertThrows(ServiceException.class, () -> service.loadPdf(JOB_ID, "tester"));
        assertTrue(e.getMessage().contains("完整性校验失败"), "应为归档完整性校验错误：" + e.getMessage());
        assertTrue(!e.getMessage().contains(storage.toString()) && !e.getMessage().contains(JOB_NO),
                "校验失败消息不得外显路径：" + e.getMessage());
        verifyNoInteractions(printTemplateService);
    }

    private void stubJob(String pdfPath)
    {
        stubJob(pdfPath, null);
    }

    private void stubJob(String pdfPath, String pdfSha256)
    {
        Job job = new Job();
        job.setId(JOB_ID);
        job.setJobNo(JOB_NO);
        job.setStatus(Job.STAT_SUCCESS);
        job.setPdfPath(pdfPath);
        job.setPdfSha256(pdfSha256);
        when(printJobMapper.selectById(JOB_ID)).thenReturn(job);
    }

    private static String sha256Hex(byte[] bytes) throws Exception
    {
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte b : digest)
        {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }
}
