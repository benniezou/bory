package com.bory.dms.storage;

/**
 * 存储写入结果。
 */
public class StorageResult
{
    private final String storageType;

    private final String storageKey;

    private final long fileSize;

    public StorageResult(String storageType, String storageKey, long fileSize)
    {
        this.storageType = storageType;
        this.storageKey = storageKey;
        this.fileSize = fileSize;
    }

    public String getStorageType()
    {
        return storageType;
    }

    public String getStorageKey()
    {
        return storageKey;
    }

    public long getFileSize()
    {
        return fileSize;
    }
}
