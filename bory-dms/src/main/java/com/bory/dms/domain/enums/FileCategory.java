package com.bory.dms.domain.enums;

/**
 * 文件分类：与 sys_file.file_category 取值一致。
 */
public enum FileCategory
{
    IMAGE,
    DOCUMENT,
    PDF,
    SPREADSHEET,
    VIDEO,
    AUDIO,
    ARCHIVE,
    OTHER;

    public static boolean isValid(String value)
    {
        if (value == null)
        {
            return false;
        }
        for (FileCategory category : values())
        {
            if (category.name().equals(value))
            {
                return true;
            }
        }
        return false;
    }
}
