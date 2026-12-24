package com.bory.dms.storage;

import java.io.InputStream;
import java.nio.file.Path;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;

/**
 * 禁用态存储占位：bory.file.enabled=false 时替代真实存储，不触碰磁盘且统一拒绝物理操作。
 */
public class DisabledFileStorageProvider implements FileStorageProvider
{
    private static FileException disabled()
    {
        return new FileException(FileErrorCode.FILE_DISABLED);
    }

    @Override
    public StorageResult put(InputStream inputStream, String storageKey, long fileSize, String contentType)
    {
        throw disabled();
    }

    @Override
    public InputStream get(String storageKey)
    {
        throw disabled();
    }

    @Override
    public void delete(String storageKey)
    {
        throw disabled();
    }

    @Override
    public boolean exists(String storageKey)
    {
        throw disabled();
    }

    @Override
    public StorageMetadata getMetadata(String storageKey)
    {
        throw disabled();
    }

    @Override
    public Path locate(String storageKey)
    {
        throw disabled();
    }

    @Override
    public void move(String sourceKey, String targetKey)
    {
        throw disabled();
    }

    @Override
    public boolean isReady()
    {
        return false;
    }
}
