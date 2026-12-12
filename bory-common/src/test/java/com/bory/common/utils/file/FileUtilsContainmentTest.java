package com.bory.common.utils.file;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;

/**
 * BORY-12-0066：FileUtils.isPathWithinDirectory 规范化包含校验。
 * 覆盖兄弟目录前缀混淆（/data vs /data-backup）、符号链接逃逸与正常子路径。
 */
class FileUtilsContainmentTest
{
    private Path root;

    @BeforeEach
    void setUp() throws Exception
    {
        root = Files.createTempDirectory("bory-containment");
    }

    @AfterEach
    void tearDown() throws Exception
    {
        try (var walk = Files.walk(root))
        {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    @Test
    void childPathInsideBaseAllowed() throws Exception
    {
        Path base = Files.createDirectory(root.resolve("upload"));
        Path file = Files.createFile(base.resolve("a.png"));
        assertTrue(FileUtils.isPathWithinDirectory(base.toString(), file.toString()));
    }

    @Test
    void pathOutsideBaseRejected() throws Exception
    {
        Path base = Files.createDirectory(root.resolve("upload"));
        Path outside = Files.createFile(root.resolve("secret.png"));
        assertFalse(FileUtils.isPathWithinDirectory(base.toString(), outside.toString()));
    }

    @Test
    void siblingDirectoryWithSamePrefixRejected() throws Exception
    {
        Path base = Files.createDirectory(root.resolve("data"));
        Path sibling = Files.createFile(Files.createDirectory(root.resolve("data-backup")).resolve("x.png"));
        assertFalse(FileUtils.isPathWithinDirectory(base.toString(), sibling.toString()));
    }

    @Test
    void traversalResolvedByCanonicalization() throws Exception
    {
        Path base = Files.createDirectory(root.resolve("upload"));
        Files.createFile(root.resolve("escape.txt"));
        String traversal = base.resolve("..").resolve("escape.txt").toString();
        assertFalse(FileUtils.isPathWithinDirectory(base.toString(), traversal));
    }

    @Test
    void symlinkEscapeRejected() throws Exception
    {
        Path base = Files.createDirectory(root.resolve("upload"));
        Path outside = Files.createFile(root.resolve("passwd.copy.txt"));
        Path link = base.resolve("link.txt");
        try
        {
            Files.createSymbolicLink(link, outside);
        }
        catch (Exception e)
        {
            Assumptions.assumeTrue(false, "文件系统不支持符号链接: " + e.getMessage());
        }
        assertFalse(FileUtils.isPathWithinDirectory(base.toString(), link.toString()),
                "符号链接解析后越出基目录必须拒绝");
    }

    @Test
    void emptyArgsRejected()
    {
        assertFalse(FileUtils.isPathWithinDirectory(null, "/tmp/a"));
        assertFalse(FileUtils.isPathWithinDirectory("/tmp", ""));
    }
}
