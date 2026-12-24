package com.bory.dms.domain.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量上传结果：每个文件独立成功或失败。
 */
public class FileBatchUploadResult
{
    private List<FileUploadResult> successList = new ArrayList<>();

    private List<FileBatchUploadFailure> failureList = new ArrayList<>();

    public List<FileUploadResult> getSuccessList()
    {
        return successList;
    }

    public void setSuccessList(List<FileUploadResult> successList)
    {
        this.successList = successList;
    }

    public List<FileBatchUploadFailure> getFailureList()
    {
        return failureList;
    }

    public void setFailureList(List<FileBatchUploadFailure> failureList)
    {
        this.failureList = failureList;
    }
}
