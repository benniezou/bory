package com.bory.dms.domain.dto;

import java.util.List;

/**
 * 文件绑定命令（绑定与批量绑定共用；一次仅绑定一个业务类型、一个业务 ID、一个附件用途）。
 */
public class FileBindCommand
{
    private List<String> fileIds;

    private String businessType;

    private String businessId;

    private String attachmentType;

    private String attachmentName;

    private Integer sortOrder;

    private Boolean isPrimary;

    public List<String> getFileIds()
    {
        return fileIds;
    }

    public void setFileIds(List<String> fileIds)
    {
        this.fileIds = fileIds;
    }

    public String getBusinessType()
    {
        return businessType;
    }

    public void setBusinessType(String businessType)
    {
        this.businessType = businessType;
    }

    public String getBusinessId()
    {
        return businessId;
    }

    public void setBusinessId(String businessId)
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
}
