package com.bory.dms.domain.vo;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 分片上传会话状态。
 */
public class ChunkSessionVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sessionId;

    private String originalName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long directoryId;

    private Long totalSize;

    private String fileHash;

    private Long chunkSize;

    private Integer totalChunks;

    private Integer uploadedChunks;

    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expireTime;

    public Long getSessionId()
    {
        return sessionId;
    }

    public void setSessionId(Long sessionId)
    {
        this.sessionId = sessionId;
    }

    public String getOriginalName()
    {
        return originalName;
    }

    public void setOriginalName(String originalName)
    {
        this.originalName = originalName;
    }

    public Long getDirectoryId()
    {
        return directoryId;
    }

    public void setDirectoryId(Long directoryId)
    {
        this.directoryId = directoryId;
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

    public Integer getTotalChunks()
    {
        return totalChunks;
    }

    public void setTotalChunks(Integer totalChunks)
    {
        this.totalChunks = totalChunks;
    }

    public Integer getUploadedChunks()
    {
        return uploadedChunks;
    }

    public void setUploadedChunks(Integer uploadedChunks)
    {
        this.uploadedChunks = uploadedChunks;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Date getExpireTime()
    {
        return expireTime;
    }

    public void setExpireTime(Date expireTime)
    {
        this.expireTime = expireTime;
    }
}
