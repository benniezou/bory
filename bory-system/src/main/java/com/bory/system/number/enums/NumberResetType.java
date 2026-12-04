package com.bory.system.number.enums;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 流水号重置周期
 * <p>
 * 周期键只由重置周期推导（与日期片段格式无关），保证「按月重置」永远锁同一行流水。
 *
 * @author bory
 */
public enum NumberResetType
{
    /** 永不重置 */
    NEVER("ALL", null),
    /** 每日重置 */
    DAILY("yyyyMMdd", "yyyyMMdd"),
    /** 每月重置 */
    MONTHLY("yyyyMM", "yyyyMM"),
    /** 每年重置 */
    YEARLY("yyyy", "yyyy");

    private final String periodPattern;

    private final String datePattern;

    NumberResetType(String periodPattern, String datePattern)
    {
        this.periodPattern = periodPattern;
        this.datePattern = datePattern;
    }

    /** 周期键格式；NEVER 返回 ALL */
    public String getPeriodPattern()
    {
        return periodPattern;
    }

    /** 日期片段至少要覆盖到的粒度格式（防跨周期重号），NEVER 不约束 */
    public String getDatePattern()
    {
        return datePattern;
    }

    public String periodKey(LocalDate businessDate)
    {
        if (this == NEVER)
        {
            return "ALL";
        }
        return businessDate.format(DateTimeFormatter.ofPattern(periodPattern));
    }

    public static NumberResetType fromCode(String code)
    {
        if (code == null || code.trim().isEmpty())
        {
            return MONTHLY;
        }
        try
        {
            return NumberResetType.valueOf(code.trim().toUpperCase());
        }
        catch (IllegalArgumentException e)
        {
            return null;
        }
    }
}
