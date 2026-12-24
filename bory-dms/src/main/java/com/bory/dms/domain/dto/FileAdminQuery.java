package com.bory.dms.domain.dto;

/**
 * 管理后台文件查询参数。
 */
public class FileAdminQuery
{
    private String originalName;

    private String fileCategory;

    private String fileStatus;

    private String uploadUserId;

    private String businessType;

    private String beginTime;

    private String endTime;

    /** 列表范围：ALL / ABNORMAL / ORPHAN / TEMPORARY / QUARANTINED / DELETING */
    private String scope;

    /** 所属目录ID */
    private String directoryId;

    /** 是否包含子目录（仅指定目录ID时生效） */
    private Boolean includeSubdirectories;

    public String getOriginalName()
    {
        return originalName;
    }

    public void setOriginalName(String originalName)
    {
        this.originalName = originalName;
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

    public String getUploadUserId()
    {
        return uploadUserId;
    }

    public void setUploadUserId(String uploadUserId)
    {
        this.uploadUserId = uploadUserId;
    }

    public String getBusinessType()
    {
        return businessType;
    }

    public void setBusinessType(String businessType)
    {
        this.businessType = businessType;
    }

    public String getBeginTime()
    {
        return beginTime;
    }

    public void setBeginTime(String beginTime)
    {
        this.beginTime = beginTime;
    }

    public String getEndTime()
    {
        return endTime;
    }

    public void setEndTime(String endTime)
    {
        this.endTime = endTime;
    }

    public String getScope()
    {
        return scope;
    }

    public void setScope(String scope)
    {
        this.scope = scope;
    }

    public String getDirectoryId()
    {
        return directoryId;
    }

    public void setDirectoryId(String directoryId)
    {
        this.directoryId = directoryId;
    }

    public Boolean getIncludeSubdirectories()
    {
        return includeSubdirectories;
    }

    public void setIncludeSubdirectories(Boolean includeSubdirectories)
    {
        this.includeSubdirectories = includeSubdirectories;
    }
}
