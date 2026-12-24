package com.bory.dms.storage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 本地存储装配契约：根目录必须在启动期创建并验证可写，不可用即 fail-fast。
 */
class LocalFileStorageProviderStartupTest
{
    @TempDir
    Path tempDir;

    @Test
    void createsMissingRootDirectoryOnStartup() throws IOException
    {
        Path root = tempDir.resolve("nested").resolve("files");

        LocalFileStorageProvider provider = new LocalFileStorageProvider(root.toString());

        assertTrue(Files.isDirectory(root), "启动时应自动创建存储根目录");
        assertTrue(Files.isWritable(root), "存储根目录应可写");
        assertTrue(provider.getRoot().equals(root.toAbsolutePath().normalize()));
    }

    @Test
    void rejectsRootPathThatIsExistingFile() throws IOException
    {
        Path file = tempDir.resolve("not-a-directory");
        Files.writeString(file, "x");

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new LocalFileStorageProvider(file.toString()));
        assertTrue(error.getMessage().contains("root-path"), "错误信息应指出配置项");
    }

    @Test
    void rejectsUnwritableRootDirectory() throws IOException
    {
        Path root = tempDir.resolve("readonly");
        Files.createDirectories(root);
        Files.setPosixFilePermissions(root, PosixFilePermissions.fromString("r-xr-xr-x"));
        try
        {
            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> new LocalFileStorageProvider(root.toString()));
            assertTrue(error.getMessage().contains("root-path"), "错误信息应指出配置项");
        }
        finally
        {
            Files.setPosixFilePermissions(root, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
    }

    @Test
    void reportsReadyAtStartupAndNotReadyAfterRootRemoved() throws IOException
    {
        Path root = tempDir.resolve("ready-root");
        LocalFileStorageProvider provider = new LocalFileStorageProvider(root.toString());

        assertTrue(provider.isReady(), "启动完成时存储应可写");
        Files.delete(root);
        assertFalse(provider.isReady(), "运行期根目录丢失后应报告不可用");
    }
}
