package com.bory.dms.domain.dto;

/**
 * 分片上传会话初始化请求。
 */
public class ChunkInitRequest
{
    private String originalName;

    private Long totalSize;

    private String fileHash;

    private Long chunkSize;

    private Long directoryId;

    public String getOriginalName()
    {
        return originalName;
    }

    public void setOriginalName(String originalName)
    {
        this.originalName = originalName;
    }

    public Long getTotalSize()
    {
        return totalSize;
    }

    public void setTotalSize(Long totalSize)
    {
        this.totalSize = totalSize;
    }

    public String getFileHash()
    {
        return fileHash;
    }

    public void setFileHash(String fileHash)
    {
        this.fileHash = fileHash;
    }

    public Long getChunkSize()
    {
        return chunkSize;
    }

    public void setChunkSize(Long chunkSize)
    {
        this.chunkSize = chunkSize;
    }

    public Long getDirectoryId()
    {
        return directoryId;
    }

    public void setDirectoryId(Long directoryId)
    {
        this.directoryId = directoryId;
    }
}
