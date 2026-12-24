package com.bory.dms.exception;

/**
 * 统一文件管理业务异常。消息对外只包含错误码与业务说明，不包含磁盘路径或堆栈信息。
 */
public class FileException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    private final FileErrorCode errorCode;

    public FileException(FileErrorCode errorCode)
    {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
    }

    public FileException(FileErrorCode errorCode, String detail)
    {
        super(detail == null || detail.isBlank() ? errorCode.getDefaultMessage() : detail);
        this.errorCode = errorCode;
    }

    public FileException(FileErrorCode errorCode, String detail, Throwable cause)
    {
        super(detail == null || detail.isBlank() ? errorCode.getDefaultMessage() : detail, cause);
        this.errorCode = errorCode;
    }

    public FileErrorCode getErrorCode()
    {
        return errorCode;
    }
}
