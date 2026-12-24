package com.bory.dms.domain.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 业务类型配置。
 */
public class FileBusinessTypeVO
{
    private String businessType;

    private String businessName;

    private String moduleCode;

    private String status;

    private Integer maxFileCount;

    private Long maxFileSize;

    private List<String> allowFileCategories = new ArrayList<>();

    public String getBusinessType()
    {
        return businessType;
    }

    public void setBusinessType(String businessType)
    {
        this.businessType = businessType;
    }

    public String getBusinessName()
    {
        return businessName;
    }

    public void setBusinessName(String businessName)
    {
        this.businessName = businessName;
    }

    public String getModuleCode()
    {
        return moduleCode;
    }

    public void setModuleCode(String moduleCode)
    {
        this.moduleCode = moduleCode;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Integer getMaxFileCount()
    {
        return maxFileCount;
    }

    public void setMaxFileCount(Integer maxFileCount)
    {
        this.maxFileCount = maxFileCount;
    }

    public Long getMaxFileSize()
    {
        return maxFileSize;
    }

    public void setMaxFileSize(Long maxFileSize)
    {
        this.maxFileSize = maxFileSize;
    }

    public List<String> getAllowFileCategories()
    {
        return allowFileCategories;
    }

    public void setAllowFileCategories(List<String> allowFileCategories)
    {
        this.allowFileCategories = allowFileCategories;
    }
}
