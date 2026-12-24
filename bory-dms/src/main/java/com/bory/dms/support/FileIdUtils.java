package com.bory.dms.support;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 外部传入 ID 字符串的严格解析工具（Snowflake ID 以字符串传输）。
 */
public final class FileIdUtils
{
    private static final int MAX_LENGTH = 19;

    private FileIdUtils()
    {
    }

    public static Long parseLong(String raw)
    {
        if (raw == null)
        {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty() || value.length() > MAX_LENGTH)
        {
            return null;
        }
        for (int i = 0; i < value.length(); i++)
        {
            char c = value.charAt(i);
            if (c < '0' || c > '9')
            {
                return null;
            }
        }
        try
        {
            long parsed = Long.parseLong(value);
            return parsed > 0 ? parsed : null;
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /**
     * 解析并去重（保持顺序）；遇到非法值立即返回 null。
     */
    public static List<Long> parseLongList(List<String> rawList)
    {
        if (rawList == null)
        {
            return new ArrayList<>();
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (String raw : rawList)
        {
            Long id = parseLong(raw);
            if (id == null)
            {
                return null;
            }
            ids.add(id);
        }
        return new ArrayList<>(ids);
    }

    public static String trimToNull(String value)
    {
        if (value == null)
        {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String truncate(String value, int max)
    {
        if (value == null)
        {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
