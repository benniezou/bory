package com.bory.dms.domain.vo;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 文件目录树节点。
 */
public class FileDirectoryVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    private String ancestors;

    private String directoryCode;

    private String directoryName;

    private String directoryType;

    private Integer sortOrder;

    private String status;

    private String remark;

    private Boolean uploadable;

    private Boolean defaultDirectory;

    private Boolean protectedDirectory;

    private Long fileCount;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    private List<FileDirectoryVO> children = new ArrayList<>();

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }

    public String getAncestors()
    {
        return ancestors;
    }

    public void setAncestors(String ancestors)
    {
        this.ancestors = ancestors;
    }

    public String getDirectoryCode()
    {
        return directoryCode;
    }

    public void setDirectoryCode(String directoryCode)
    {
        this.directoryCode = directoryCode;
    }

    public String getDirectoryName()
    {
        return directoryName;
    }

    public void setDirectoryName(String directoryName)
    {
        this.directoryName = directoryName;
    }

    public String getDirectoryType()
    {
        return directoryType;
    }

    public void setDirectoryType(String directoryType)
    {
        this.directoryType = directoryType;
    }

    public Integer getSortOrder()
    {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder)
    {
        this.sortOrder = sortOrder;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public Boolean getUploadable()
    {
        return uploadable;
    }

    public void setUploadable(Boolean uploadable)
    {
        this.uploadable = uploadable;
    }

    public Boolean getDefaultDirectory()
    {
        return defaultDirectory;
    }

    public void setDefaultDirectory(Boolean defaultDirectory)
    {
        this.defaultDirectory = defaultDirectory;
    }

    public Boolean getProtectedDirectory()
    {
        return protectedDirectory;
    }

    public void setProtectedDirectory(Boolean protectedDirectory)
    {
        this.protectedDirectory = protectedDirectory;
    }

    public Long getFileCount()
    {
        return fileCount;
    }

    public void setFileCount(Long fileCount)
    {
        this.fileCount = fileCount;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public String getCreateBy()
    {
        return createBy;
    }

    public void setCreateBy(String createBy)
    {
        this.createBy = createBy;
    }

    public Date getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(Date createTime)
    {
        this.createTime = createTime;
    }

    public String getUpdateBy()
    {
        return updateBy;
    }

    public void setUpdateBy(String updateBy)
    {
        this.updateBy = updateBy;
    }

    public Date getUpdateTime()
    {
        return updateTime;
    }

    public void setUpdateTime(Date updateTime)
    {
        this.updateTime = updateTime;
    }

    public List<FileDirectoryVO> getChildren()
    {
        return children;
    }

    public void setChildren(List<FileDirectoryVO> children)
    {
        this.children = children;
    }
}
