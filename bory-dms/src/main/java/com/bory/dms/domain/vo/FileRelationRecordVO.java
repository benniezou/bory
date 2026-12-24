package com.bory.dms.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 文件绑定关系记录（管理后台/内部查询）。
 */
public class FileRelationRecordVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long relationId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileId;

    private String originalName;

    private String fileExt;

    private String contentType;

    private String fileCategory;

    private String fileStatus;

    private Long fileSize;

    private String businessType;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long businessId;

    private String attachmentType;

    private String attachmentName;

    private Integer sortOrder;

    private Boolean isPrimary;

    private String relationStatus;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private String createTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long removeBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private String removeTime;

    public Long getRelationId()
    {
        return relationId;
    }

    public void setRelationId(Long relationId)
    {
        this.relationId = relationId;
    }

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

    public Long getFileSize()
    {
        return fileSize;
    }

    public void setFileSize(Long fileSize)
    {
        this.fileSize = fileSize;
    }

    public String getBusinessType()
    {
        return businessType;
    }

    public void setBusinessType(String businessType)
    {
        this.businessType = businessType;
    }

    public Long getBusinessId()
    {
        return businessId;
    }

    public void setBusinessId(Long businessId)
    {
        this.businessId = businessId;
    }

    public String getAttachmentType()
    {
        return attachmentType;
    }

    public void setAttachmentType(String attachmentType)
    {
        this.attachmentType = attachmentType;
    }

    public String getAttachmentName()
    {
        return attachmentName;
    }

    public void setAttachmentName(String attachmentName)
    {
        this.attachmentName = attachmentName;
    }

    public Integer getSortOrder()
    {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder)
    {
        this.sortOrder = sortOrder;
    }

    public Boolean getIsPrimary()
    {
        return isPrimary;
    }

    public void setIsPrimary(Boolean isPrimary)
    {
        this.isPrimary = isPrimary;
    }

    public String getRelationStatus()
    {
        return relationStatus;
    }

    public void setRelationStatus(String relationStatus)
    {
        this.relationStatus = relationStatus;
    }

    public Long getCreateBy()
    {
        return createBy;
    }

    public void setCreateBy(Long createBy)
    {
        this.createBy = createBy;
    }

    public String getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(String createTime)
    {
        this.createTime = createTime;
    }

    public Long getRemoveBy()
    {
        return removeBy;
    }

    public void setRemoveBy(Long removeBy)
    {
        this.removeBy = removeBy;
    }

    public String getRemoveTime()
    {
        return removeTime;
    }

    public void setRemoveTime(String removeTime)
    {
        this.removeTime = removeTime;
    }
}
