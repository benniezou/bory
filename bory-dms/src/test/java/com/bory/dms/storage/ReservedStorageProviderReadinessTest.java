package com.bory.dms.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dms.config.FileProperties;

/**
 * R7-3：MINIO/OSS 预留存储桩尚未启用，必须 fail-closed 上报不可用，健康检查不得误报 UP。
 */
class ReservedStorageProviderReadinessTest
{
    @Test
    @DisplayName("MINIO 预留实现 isReady 返回 false 且健康检查为 DOWN")
    void minioReservedProviderReportsNotReady()
    {
        FileStorageProvider provider = new MinioFileStorageProvider();

        assertFalse(provider.isReady(), "MINIO 预留实现未启用，isReady 必须返回 false");
        assertEquals(FileStorageHealthChecker.Status.DOWN, checkerFor(provider).check(),
                "MINIO 预留实现启用态健康检查不得误报 UP");
    }

    @Test
    @DisplayName("OSS 预留实现 isReady 返回 false 且健康检查为 DOWN")
    void ossReservedProviderReportsNotReady()
    {
        FileStorageProvider provider = new OssFileStorageProvider();

        assertFalse(provider.isReady(), "OSS 预留实现未启用，isReady 必须返回 false");
        assertEquals(FileStorageHealthChecker.Status.DOWN, checkerFor(provider).check(),
                "OSS 预留实现启用态健康检查不得误报 UP");
    }

    private static FileStorageHealthChecker checkerFor(FileStorageProvider provider)
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(true);
        return new FileStorageHealthChecker(properties, provider);
    }
}
