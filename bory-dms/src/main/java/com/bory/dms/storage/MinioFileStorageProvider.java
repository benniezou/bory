package com.bory.dms.storage;

import java.io.InputStream;
import java.nio.file.Path;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;

/**
 * MinIO 存储预留实现（第一期仅本地存储启用；切换存储类型时实现对象上传/下载/删除）。
 */
public class MinioFileStorageProvider implements FileStorageProvider
{
    public static final String STORAGE_TYPE = "MINIO";

    @Override
    public StorageResult put(InputStream inputStream, String storageKey, long fileSize, String contentType)
    {
        throw notEnabled();
    }

    @Override
    public InputStream get(String storageKey)
    {
        throw notEnabled();
    }

    @Override
    public void delete(String storageKey)
    {
        throw notEnabled();
    }

    @Override
    public boolean exists(String storageKey)
    {
        throw notEnabled();
    }

    @Override
    public StorageMetadata getMetadata(String storageKey)
    {
        throw notEnabled();
    }

    @Override
    public Path locate(String storageKey)
    {
        return null;
    }

    private static FileException notEnabled()
    {
        return new FileException(FileErrorCode.STORAGE_ERROR, "MINIO 存储尚未启用");
    }
}
