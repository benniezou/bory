package com.bory.fms.support;

import java.time.LocalDate;
import com.bory.fms.domain.FmGlPeriod;

public final class FmsPeriodUtils
{
    private FmsPeriodUtils()
    {
    }

    public static String label(FmGlPeriod period)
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
