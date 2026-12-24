package com.bory.dms.domain.dto;

/**
 * 文件目录启用/禁用请求。
 */
public class DirectoryStatusRequest
{
    private String status;

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }
}
