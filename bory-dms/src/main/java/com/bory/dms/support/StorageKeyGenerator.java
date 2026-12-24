package com.bory.dms.support;

import java.util.UUID;

/**
 * 物理存储 Key 生成器：仅由服务端生成，格式为 companyId + 哈希分层目录 + 随机对象标识，不包含原始文件名。
 */
public final class StorageKeyGenerator
{
    private StorageKeyGenerator()
    {
    }

    public static String objectKey(Long companyId, String fileHash)
    {
        String hash = fileHash == null || fileHash.length() < 4 ? "0000" : fileHash;
        String random = UUID.randomUUID().toString().replace("-", "");
        return "objects/" + companyId + "/" + hash.substring(0, 2) + "/" + hash.substring(2, 4) + "/" + random;
    }

    public static String tempKey(String prefix)
    {
        String random = UUID.randomUUID().toString().replace("-", "");
        String safePrefix = prefix == null || prefix.isBlank() ? "misc" : prefix.replaceAll("[^a-zA-Z0-9_-]", "");
        return "temp/" + safePrefix + "/" + random;
    }

    public static String chunkPrefix(Long sessionId)
    {
        return "temp/chunks/" + sessionId;
    }

    public static String chunkKey(String chunkPrefix, int chunkIndex)
    {
        return chunkPrefix + "/" + chunkIndex + ".part";
    }

    public static String previewKey(Long fileId, String extension)
    {
        String random = UUID.randomUUID().toString().replace("-", "");
        String ext = extension == null || extension.isBlank() ? "bin" : extension.toLowerCase().replaceAll("[^a-z0-9]", "");
        return "preview/" + fileId + "/" + random + "." + ext;
    }
}
