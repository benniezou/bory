package com.bory.dms.domain.entity;

import java.io.Serializable;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 统一文件上传会话 sys_file_upload_session（分片上传/断点续传）。
 */
@TableName("sys_file_upload_session")
public class SysFileUploadSession implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long directoryId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long uploadUserId;

    private String originalName;

    private Long totalSize;

    private String fileHash;

    private Long chunkSize;

    private Integer totalChunks;

    private Integer uploadedChunks;

    private String storageTempKey;

    private String sessionStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expireTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public Long getDirectoryId()
    {
        return directoryId;
    }

    public void setDirectoryId(Long directoryId)
    {
        this.directoryId = directoryId;
    }

    public Long getUploadUserId()
    {
        return uploadUserId;
    }

    public void setUploadUserId(Long uploadUserId)
    {
        this.uploadUserId = uploadUserId;
    }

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

    public String getStorageTempKey()
    {
        return storageTempKey;
    }

    public void setStorageTempKey(String storageTempKey)
    {
        this.storageTempKey = storageTempKey;
    }

    public String getSessionStatus()
    {
        return sessionStatus;
    }

    public void setSessionStatus(String sessionStatus)
    {
        this.sessionStatus = sessionStatus;
    }

    public Date getExpireTime()
    {
        return expireTime;
    }

    public void setExpireTime(Date expireTime)
    {
        this.expireTime = expireTime;
    }

    public Date getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(Date createTime)
    {
        this.createTime = createTime;
    }

    public Date getUpdateTime()
    {
        return updateTime;
    }

    public void setUpdateTime(Date updateTime)
    {
        this.updateTime = updateTime;
    }
}
