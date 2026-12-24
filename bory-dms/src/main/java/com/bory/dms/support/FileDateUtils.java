package com.bory.dms.support;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 时间格式化工具。
 */
public final class FileDateUtils
{
    private FileDateUtils()
    {
    }

    public static String format(Date date)
    {
        if (date == null)
        {
            return null;
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date);
    }

    public static Date plusHours(Date base, int hours)
    {
        return new Date(base.getTime() + hours * 3600_000L);
    }

    public static Date plusDays(Date base, int days)
    {
        return new Date(base.getTime() + days * 86400_000L);
    }

    /**
     * 解析 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss；解析失败返回 null。
     */
    public static Date parse(String text)
    {
        if (text == null || text.isBlank())
        {
            return null;
        }
        String value = text.trim();
        String pattern = value.length() <= 10 ? "yyyy-MM-dd" : "yyyy-MM-dd HH:mm:ss";
        try
        {
            SimpleDateFormat format = new SimpleDateFormat(pattern);
            format.setLenient(false);
            return format.parse(value);
        }
        catch (Exception e)
        {
            return null;
        }
    }
}
