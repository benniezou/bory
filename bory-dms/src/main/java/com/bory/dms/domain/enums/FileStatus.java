package com.bory.dms.domain.enums;

/**
 * 文件状态：TEMPORARY 临时上传 / ACTIVE 正常 / QUARANTINED 隔离 / DELETING 删除中 / DELETED 已删除。
 */
public enum FileStatus
{
    TEMPORARY,
    ACTIVE,
    QUARANTINED,
    DELETING,
    DELETED;

    public static boolean isValid(String value)
    {
        if (value == null)
        {
            return false;
        }
        for (FileStatus status : values())
        {
            if (status.name().equals(value))
            {
                return true;
            }
        }
        return false;
    }
}
