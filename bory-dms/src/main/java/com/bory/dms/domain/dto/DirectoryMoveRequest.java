package com.bory.dms.domain.dto;

/**
 * 移动文件目录请求。
 */
public class DirectoryMoveRequest
{
    private Long parentId;

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }
}
