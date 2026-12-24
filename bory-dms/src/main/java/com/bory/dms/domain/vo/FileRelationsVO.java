package com.bory.dms.domain.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 业务附件列表结果。
 */
public class FileRelationsVO
{
    private String businessType;

    private String businessId;

    private List<FileAttachmentVO> attachments = new ArrayList<>();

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

    public List<FileAttachmentVO> getAttachments()
    {
        return attachments;
    }

    public void setAttachments(List<FileAttachmentVO> attachments)
    {
        this.attachments = attachments;
    }
}
