package com.bory.dms.storage;

import com.bory.dms.config.FileProperties;

/**
 * DMS 文件存储运行期就绪判定：禁用态返回 DISABLED，启用态动态探活，异常归一为 DOWN。
 */
public class FileStorageHealthChecker
{
    public enum Status
    {
        UP,
        DOWN,
        DISABLED
    }

    private final FileProperties properties;

    private final FileStorageProvider storageProvider;

    public FileStorageHealthChecker(FileProperties properties, FileStorageProvider storageProvider)
    {
        this.properties = properties;
        this.storageProvider = storageProvider;
    }

    public Status check()
    {
        if (!properties.isEnabled())
        {
            return Status.DISABLED;
        }
        try
        {
            return storageProvider.isReady() ? Status.UP : Status.DOWN;
        }
        catch (RuntimeException e)
        {
            return Status.DOWN;
        }
    }
}
