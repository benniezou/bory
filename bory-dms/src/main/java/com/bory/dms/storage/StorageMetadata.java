package com.bory.dms.storage;

/**
 * 存储对象元数据。
 */
public class StorageMetadata
{
    private final String storageKey;

    private final boolean exists;

    private final long size;

    private final long lastModified;

    public StorageMetadata(String storageKey, boolean exists, long size, long lastModified)
    {
        this.storageKey = storageKey;
        this.exists = exists;
        this.size = size;
        this.lastModified = lastModified;
    }

    public String getStorageKey()
    {
        return storageKey;
    }

    public boolean isExists()
    {
        return exists;
    }

    public long getSize()
    {
        return size;
    }

    public long getLastModified()
    {
        return lastModified;
    }
}
