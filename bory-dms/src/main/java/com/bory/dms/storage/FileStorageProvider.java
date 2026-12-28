package com.bory.dms.storage;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * 统一存储抽象：LOCAL / MINIO / OSS 实现同一接口，业务代码不感知物理存储位置。
 */
public interface FileStorageProvider
{
    StorageResult put(InputStream inputStream, String storageKey, long fileSize, String contentType);

    InputStream get(String storageKey);

    void delete(String storageKey);

    boolean exists(String storageKey);

    StorageMetadata getMetadata(String storageKey);

    /**
     * 本地存储可直接定位物理文件（用于 Range 流式输出与分片合并）；非本地实现返回 null。
     */
    default Path locate(String storageKey)
    {
        return null;
    }

    default void move(String sourceKey, String targetKey)
    {
        throw new UnsupportedOperationException("move not supported");
    }

    /**
     * 运行期存储可用性探测；默认 fail-closed，未覆写的实现一律视为不可用，
     * 具体实现须按真实可写性覆写。
     */
    default boolean isReady()
    {
        return false;
    }
}
