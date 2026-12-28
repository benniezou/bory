package com.bory.dms.domain.vo;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 管理后台文件列表条目。
 */
public class FileAdminVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileId;

    private String originalName;

    private String fileExt;

    private String contentType;

    private Long fileSize;

    private String fileCategory;

    private String fileStatus;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long uploadUserId;

    private String uploadUserName;

    private String uploadUserJobCode;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date uploadTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date tempExpireTime;

    private String storageType;

    private String blobStatus;

    private Integer referenceCount;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long directoryId;

    private String directoryName;

    public Long getFileId()
    {
        return fileId;
    }

    public void setFileId(Long fileId)
    {
        this.fileId = fileId;
    }

    public String getOriginalName()
    {
        return originalName;
    }

    public void setOriginalName(String originalName)
    {
        this.originalName = originalName;
    }

    public String getFileExt()
    {
        return fileExt;
    }

    public void setFileExt(String fileExt)
    {
        this.fileExt = fileExt;
    }

    public String getContentType()
    {
        return contentType;
    }

    public void setContentType(String contentType)
    {
        this.contentType = contentType;
    }

    public Long getFileSize()
    {
        return fileSize;
    }

    public void setFileSize(Long fileSize)
    {
        this.fileSize = fileSize;
    }

    public String getFileCategory()
    {
        return fileCategory;
    }

    public void setFileCategory(String fileCategory)
    {
        this.fileCategory = fileCategory;
    }

    public String getFileStatus()
    {
        return fileStatus;
    }

    public void setFileStatus(String fileStatus)
    {
        this.fileStatus = fileStatus;
    }

    public Long getUploadUserId()
    {
        return uploadUserId;
    }

    public void setUploadUserId(Long uploadUserId)
    {
        this.uploadUserId = uploadUserId;
    }

    public String getUploadUserName()
    {
        return uploadUserName;
    }

    public void setUploadUserName(String uploadUserName)
    {
        this.uploadUserName = uploadUserName;
    }

    public String getUploadUserJobCode()
    {
        return uploadUserJobCode;
    }

    public void setUploadUserJobCode(String uploadUserJobCode)
    {
        this.uploadUserJobCode = uploadUserJobCode;
    }

    public Date getUploadTime()
    {
        return uploadTime;
    }

    public void setUploadTime(Date uploadTime)
    {
        this.uploadTime = uploadTime;
    }

    public Date getTempExpireTime()
    {
        return tempExpireTime;
    }

    public void setTempExpireTime(Date tempExpireTime)
    {
        this.tempExpireTime = tempExpireTime;
    }

    public String getStorageType()
    {
        return storageType;
    }

    public void setStorageType(String storageType)
    {
        this.storageType = storageType;
    }

    public String getBlobStatus()
    {
        return blobStatus;
    }

    public void setBlobStatus(String blobStatus)
    {
        this.blobStatus = blobStatus;
    }

    public Integer getReferenceCount()
    {
        return referenceCount;
    }

    public void setReferenceCount(Integer referenceCount)
    {
        this.referenceCount = referenceCount;
    }

    public Long getDirectoryId()
    {
        return directoryId;
    }

    public void setDirectoryId(Long directoryId)
    {
        this.directoryId = directoryId;
    }

    public String getDirectoryName()
    {
        return directoryName;
    }

    public void setDirectoryName(String directoryName)
    {
        this.directoryName = directoryName;
    }
}
