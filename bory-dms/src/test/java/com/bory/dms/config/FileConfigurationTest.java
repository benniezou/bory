package com.bory.dms.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.storage.DisabledFileStorageProvider;
import com.bory.dms.storage.FileStorageProvider;
import com.bory.dms.storage.LocalFileStorageProvider;

/**
 * 文件存储类型装配契约：未实现的 MINIO/OSS 必须启动期失败，不得静默装配占位实现。
 */
class FileConfigurationTest
{
    @TempDir
    Path tempDir;

    @Test
    void localTypeCreatesProviderAtStartup()
    {
        Path root = tempDir.resolve("local-files");
        FileProperties properties = new FileProperties();
        properties.getStorage().setType("local");
        properties.getStorage().getLocal().setRootPath(root.toString());

        FileStorageProvider provider = new FileConfiguration().fileStorageProvider(properties);

        assertInstanceOf(LocalFileStorageProvider.class, provider);
        assertTrue(Files.isDirectory(root), "LOCAL 存储装配时应创建根目录");
    }

    @Test
    void minioTypeFailsFastAtStartup()
    {
        FileProperties properties = new FileProperties();
        properties.getStorage().setType("MINIO");

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new FileConfiguration().fileStorageProvider(properties));
        assertTrue(error.getMessage().contains("MINIO"), "错误信息应包含存储类型");
    }

    @Test
    void ossTypeFailsFastAtStartup()
    {
        FileProperties properties = new FileProperties();
        properties.getStorage().setType("oss");

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new FileConfiguration().fileStorageProvider(properties));
        assertTrue(error.getMessage().contains("OSS"), "错误信息应包含存储类型");
    }

    @Test
    void disabledFlagSkipsRootInitializationAndReturnsDisabledProvider()
    {
        Path root = tempDir.resolve("disabled-files");
        FileProperties properties = new FileProperties();
        properties.setEnabled(false);
        properties.getStorage().getLocal().setRootPath(root.toString());

        FileStorageProvider provider = new FileConfiguration().fileStorageProvider(properties);

        assertInstanceOf(DisabledFileStorageProvider.class, provider);
        assertFalse(Files.exists(root), "禁用态不得创建或探测存储根目录");
        FileException error = assertThrows(FileException.class, () -> provider.get("objects/demo"));
        assertEquals(FileErrorCode.FILE_DISABLED, error.getErrorCode());
    }

    @Test
    void disabledFlagIgnoresUnsupportedStorageType()
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(false);
        properties.getStorage().setType("MINIO");

        FileStorageProvider provider = new FileConfiguration().fileStorageProvider(properties);

        assertInstanceOf(DisabledFileStorageProvider.class, provider);
    }
}
