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
 * 统一文件业务类型配置 sys_file_business_type。
 */
@TableName("sys_file_business_type")
public class SysFileBusinessType implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String businessType;

    private String businessName;

    private String moduleCode;

    private String status;

    private Integer maxFileCount;

    private Long maxFileSize;

    private String allowFileCategory;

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

    public String getAllowFileCategory()
    {
        return allowFileCategory;
    }

    public void setAllowFileCategory(String allowFileCategory)
    {
        this.allowFileCategory = allowFileCategory;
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
