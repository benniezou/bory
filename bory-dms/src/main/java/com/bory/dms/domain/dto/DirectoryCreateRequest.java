package com.bory.dms.domain.dto;

/**
 * 新增文件目录请求。
 */
public class DirectoryCreateRequest
{
    private Long parentId;

    private String directoryName;

    private String directoryType;

    private Integer sortOrder;

    private String remark;

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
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

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
