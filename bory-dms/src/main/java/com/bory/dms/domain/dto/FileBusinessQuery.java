package com.bory.dms.domain.dto;

/**
 * 查询业务附件参数。
 */
public class FileBusinessQuery
{
    private String businessType;

    private String businessId;

    private String attachmentType;

    private Boolean includePreview;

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

    public Boolean getIncludePreview()
    {
        return includePreview;
    }

    public void setIncludePreview(Boolean includePreview)
    {
        this.includePreview = includePreview;
    }
}
