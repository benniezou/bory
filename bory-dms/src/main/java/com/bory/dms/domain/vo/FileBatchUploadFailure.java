package com.bory.dms.domain.vo;

/**
 * 批量上传失败条目。
 */
public class FileBatchUploadFailure
{
    private String originalName;

    private String errorCode;

    private String errorMessage;

    public FileBatchUploadFailure()
    {
    }

    public FileBatchUploadFailure(String originalName, String errorCode, String errorMessage)
    {
        this.originalName = originalName;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    public String getOriginalName()
    {
        return originalName;
    }

    public void setOriginalName(String originalName)
    {
        this.originalName = originalName;
    }

    public String getErrorCode()
    {
        return errorCode;
    }

    public void setErrorCode(String errorCode)
    {
        this.errorCode = errorCode;
    }

    public String getErrorMessage()
    {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage)
    {
        this.errorMessage = errorMessage;
    }
}
