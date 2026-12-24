package com.bory.dms.exception;

/**
 * 统一文件管理错误码（FILE_001 ~ FILE_029）。
 */
public enum FileErrorCode
{
    FILE_NOT_FOUND("FILE_001", 404, "文件不存在"),
    UPLOAD_FAILED("FILE_002", 500, "文件上传失败"),
    FILE_TYPE_NOT_ALLOWED("FILE_003", 400, "文件类型不允许"),
    FILE_SIZE_EXCEEDED("FILE_004", 400, "文件大小超限"),
    FILE_STATUS_NOT_ALLOWED("FILE_005", 409, "文件状态不允许操作"),
    FILE_EXPIRED("FILE_006", 400, "文件已过期"),
    BIND_FAILED("FILE_007", 400, "文件绑定失败"),
    UNBIND_FAILED("FILE_008", 400, "文件解绑失败"),
    BUSINESS_NOT_FOUND("FILE_009", 404, "业务记录不存在"),
    BUSINESS_TYPE_NOT_SUPPORTED("FILE_010", 400, "业务类型未注册"),
    ATTACHMENT_TYPE_NOT_SUPPORTED("FILE_011", 400, "附件用途未注册"),
    ACCESS_DENIED("FILE_012", 403, "文件无访问权限"),
    STORAGE_OBJECT_NOT_FOUND("FILE_013", 404, "文件物理对象不存在"),
    SECURITY_CHECK_FAILED("FILE_014", 403, "文件安全检测未通过"),
    DUPLICATE_BIND("FILE_015", 409, "文件重复绑定"),
    ATTACHMENT_LIMIT_EXCEEDED("FILE_016", 400, "附件数量超限"),
    STORAGE_ERROR("FILE_017", 500, "存储服务异常"),
    FILE_DELETING("FILE_018", 409, "文件正在删除"),
    UPLOAD_SESSION_EXPIRED("FILE_019", 400, "上传会话已过期"),
    FILE_VALIDATION_FAILED("FILE_020", 400, "文件校验失败"),
    DIRECTORY_NOT_FOUND("FILE_021", 404, "文件目录不存在"),
    DIRECTORY_NAME_DUPLICATE("FILE_022", 409, "同级目录名称已存在"),
    DIRECTORY_DISABLED("FILE_023", 409, "文件目录已禁用，禁止上传文件"),
    DIRECTORY_NOT_EMPTY("FILE_024", 409, "目录非空，不允许删除"),
    DIRECTORY_PROTECTED("FILE_025", 403, "系统目录受保护，不允许该操作"),
    DIRECTORY_MOVE_INVALID("FILE_026", 400, "目录移动目标不合法"),
    DIRECTORY_DEPTH_EXCEEDED("FILE_027", 400, "目录层级超过限制"),
    DIRECTORY_TYPE_NOT_ALLOWED("FILE_028", 403, "无权操作该类型目录"),
    FILE_DISABLED("FILE_029", 503, "统一文件管理已禁用");

    private final String code;

    private final int httpStatus;

    private final String defaultMessage;

    FileErrorCode(String code, int httpStatus, String defaultMessage)
    {
        this.code = code;
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public String getCode()
    {
        return code;
    }

    public int getHttpStatus()
    {
        return httpStatus;
    }

    public String getDefaultMessage()
    {
        return defaultMessage;
    }
}
