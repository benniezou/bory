package com.bory.print.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.bory.common.exception.ServiceException;

/**
 * 归档路径守卫单测（BORY-12-0324）：
 * <ul>
 * <li>requireArchiveRelative：只放行服务端归档布局 {@code yyyyMMdd/<jobNo>.pdf}，
 * {@code ../} 逃逸、绝对路径、非 .pdf 后缀、指向他任务归档一律拒绝；</li>
 * <li>resolveWithin：normalize 后强制前缀在 storage-path 内，越界与绝对路径拒绝；</li>
 * <li>两侧异常消息均不回显路径原文。</li>
 * </ul>
 *
 * @author bory
 */
class PrintArchivePathsTest
{
    private static final String JOB_NO = "PJ202612200001";

    @TempDir
    Path storage;

    @Test
    void acceptsServerArchiveRelative()
    {
        assertEquals("20261220/" + JOB_NO + ".pdf",
                PrintArchivePaths.requireArchiveRelative("20261220/" + JOB_NO + ".pdf", JOB_NO));
    }

    @Test
    void rejectsTraversalAbsoluteAndForeignSuffix()
    {
        assertRejected("../../etc/passwd");
        assertRejected("/proc/1/environ");
        assertRejected("/tmp/" + JOB_NO + ".pdf");
        assertRejected("20261220/../../etc/" + JOB_NO + ".pdf");
        assertRejected("20261220/" + JOB_NO + ".txt");
        assertRejected("20261220/" + JOB_NO + ".pdf\u0000.yml");
        assertRejected("..");
        assertRejected("20261220\\..\\..\\application.yml");
    }

    @Test
    void rejectsForeignJobNoAndMalformedLayout()
    {
        // 指向他任务归档（越权读别人的 PDF）与多层/缺层目录均拒绝
        assertRejected("20261220/PJ202699999999.pdf");
        assertRejected("20261220/sub/" + JOB_NO + ".pdf");
        assertRejected(JOB_NO + ".pdf");
        assertRejected("2026/12/20/" + JOB_NO + ".pdf");
        assertRejected(JOB_NO + ".pdf/");
    }

    @Test
    void requireMessageDoesNotEchoInput()
    {
        String secret = "20261220/../../home/bory/.ssh/id_rsa.pdf";
        ServiceException e = assertThrows(ServiceException.class,
                () -> PrintArchivePaths.requireArchiveRelative(secret, JOB_NO));
        assertTrue(!e.getMessage().contains("../") && !e.getMessage().contains("id_rsa"),
                "异常消息不得回显路径原文：" + e.getMessage());
    }

    @Test
    void resolveWithinAcceptsInsidePath()
    {
        Path resolved = PrintArchivePaths.resolveWithin(storage.toString(), "20261220/" + JOB_NO + ".pdf");
        assertTrue(resolved.startsWith(storage.toAbsolutePath().normalize()));
        assertTrue(resolved.toString().endsWith(JOB_NO + ".pdf"));
        // normalize 后仍在根内的中段 .. 属于合法别名，放行
        Path aliased = PrintArchivePaths.resolveWithin(storage.toString(),
                "20261220/tmp/../" + JOB_NO + ".pdf");
        assertEquals(resolved, aliased);
    }

    @Test
    void resolveWithinRejectsEscapeAbsoluteAndNonPdf()
    {
        assertResolveRejected("../../../etc/passwd.pdf");
        assertResolveRejected("/tmp/x.pdf");
        assertResolveRejected("/proc/1/environ");
        assertResolveRejected("20261220/config.yml");
        assertResolveRejected("20261220/x.pdf\u0000y");
        // 空串/目录自身解析后无 .pdf 文件名尾缀，拒绝
        assertResolveRejected(".");
    }

    @Test
    void resolveWithinMessageDoesNotEchoInput()
    {
        String secret = "/proc/1/environ";
        ServiceException e = assertThrows(ServiceException.class,
                () -> PrintArchivePaths.resolveWithin(storage.toString(), secret));
        assertTrue(!e.getMessage().contains(secret) && !e.getMessage().contains(storage.toString()),
                "异常消息不得回显路径原文：" + e.getMessage());
    }

    @Test
    void resolveWithinHandlesRelativeStoragePathWithoutThrowingNullish()
    {
        // storage-path 配成相对路径也照常守卫（以 JVM cwd 为根）
        Path resolved = PrintArchivePaths.resolveWithin(
                Paths.get("target/print-guard").toString(), "20261220/" + JOB_NO + ".pdf");
        assertTrue(resolved.isAbsolute());
        assertThrows(ServiceException.class,
                () -> PrintArchivePaths.resolveWithin("", "20261220/" + JOB_NO + ".pdf"));
    }

    private void assertRejected(String pdfPath)
    {
        assertThrows(ServiceException.class,
                () -> PrintArchivePaths.requireArchiveRelative(pdfPath, JOB_NO),
                "应拒绝上报路径: " + pdfPath);
    }

    private void assertResolveRejected(String pdfPath)
    {
        assertThrows(ServiceException.class,
                () -> PrintArchivePaths.resolveWithin(storage.toString(), pdfPath),
                "应拒绝读取路径: " + pdfPath);
    }
}
