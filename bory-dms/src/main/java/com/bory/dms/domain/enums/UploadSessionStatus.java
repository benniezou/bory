package com.bory.dms.domain.enums;

/**
 * 分片上传会话状态：INITIALIZED / UPLOADING / COMPLETING / COMPLETED / FAILED / EXPIRED。
 */
public enum UploadSessionStatus
{
    INITIALIZED,
    UPLOADING,
    COMPLETING,
    COMPLETED,
    FAILED,
    EXPIRED
}
