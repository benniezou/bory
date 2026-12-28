package com.bory.dms.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.bory.dms.config.FileProperties;

/**
 * 文件存储就绪判定契约：启用态动态探测可写性，禁用态返回 DISABLED 且不触碰底层存储，异常归一为 DOWN。
 */
class FileStorageHealthCheckerTest
{
    @TempDir
    Path tempDir;

    @Test
    void returnsUpForWritableEnabledLocalStorage()
    {
        Path root = tempDir.resolve("ready-files");
        FileProperties properties = new FileProperties();
        properties.setEnabled(true);
        properties.getStorage().getLocal().setRootPath(root.toString());
        FileStorageHealthChecker checker = new FileStorageHealthChecker(properties,
                new LocalFileStorageProvider(root.toString()));

        assertEquals(FileStorageHealthChecker.Status.UP, checker.check());
    }

    @Test
    void returnsDownWhenEnabledStorageRootDisappears() throws IOException
    {
        Path root = tempDir.resolve("vanished-files");
        FileProperties properties = new FileProperties();
        properties.setEnabled(true);
        LocalFileStorageProvider provider = new LocalFileStorageProvider(root.toString());
        Files.delete(root);
        FileStorageHealthChecker checker = new FileStorageHealthChecker(properties, provider);

        assertEquals(FileStorageHealthChecker.Status.DOWN, checker.check());
    }

    @Test
    void returnsDisabledWithoutTouchingProviderWhenFileModuleDisabled()
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(false);
        FileStorageProvider provider = mock(FileStorageProvider.class);
        FileStorageHealthChecker checker = new FileStorageHealthChecker(properties, provider);

        assertEquals(FileStorageHealthChecker.Status.DISABLED, checker.check());
        verifyNoInteractions(provider);
    }

    @Test
    void returnsDownWhenEnabledStorageUsesMinioStubProvider()
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(true);
        FileStorageHealthChecker checker = new FileStorageHealthChecker(properties,
                new MinioFileStorageProvider());

        assertEquals(FileStorageHealthChecker.Status.DOWN, checker.check());
    }

    @Test
    void returnsDownWhenEnabledStorageUsesOssStubProvider()
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(true);
        FileStorageHealthChecker checker = new FileStorageHealthChecker(properties,
                new OssFileStorageProvider());

        assertEquals(FileStorageHealthChecker.Status.DOWN, checker.check());
    }

    @Test
    void returnsDownWhenProviderProbeThrows()
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(true);
        FileStorageProvider provider = mock(FileStorageProvider.class);
        when(provider.isReady()).thenThrow(new RuntimeException("root=/secret/path denied"));
        FileStorageHealthChecker checker = new FileStorageHealthChecker(properties, provider);

        assertEquals(FileStorageHealthChecker.Status.DOWN, checker.check());
    }
}
