package com.bory.dms.domain.dto;

import java.util.List;

/**
 * 批量查询文件信息请求。
 */
public class FileInfoBatchRequest
{
    private List<String> fileIds;

    public List<String> getFileIds()
    {
        return fileIds;
    }

    public void setFileIds(List<String> fileIds)
    {
        this.fileIds = fileIds;
    }
}
