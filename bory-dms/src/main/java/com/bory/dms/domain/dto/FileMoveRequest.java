package com.bory.dms.domain.dto;

/**
 * 移动文件到指定目录请求。
 */
public class FileMoveRequest
{
    private Long directoryId;

    public Long getDirectoryId()
    {
        return directoryId;
    }

    public void setDirectoryId(Long directoryId)
    {
        this.directoryId = directoryId;
    }
}
