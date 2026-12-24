package com.bory.fms.support;

import java.time.LocalDate;
import com.bory.fms.gl.domain.GlPeriod;

public final class PeriodUtils
{
    private PeriodUtils()
    {
    }

    public static String label(GlPeriod period)
    {
        return period.getFiscalYear() + "-" + String.format("%02d", period.getPeriodNo());
    }

    public static LocalDate monthEnd(int year, int month)
    {
        LocalDate first = LocalDate.of(year, month, 1);
        return first.withDayOfMonth(first.lengthOfMonth());
    }

    public static String currencyLabel(String currencyCode)
    {
        return currencyCode == null || currencyCode.isEmpty() ? "CNY" : currencyCode;
    }
}
