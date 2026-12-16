package com.bory.fms.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import com.bory.fms.constant.FinanceConstants;

public final class AmountUtils
{
    private AmountUtils()
    {
    }

    public static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    public static BigDecimal scale(BigDecimal value)
    {
        return nvl(value).setScale(FinanceConstants.AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    public static boolean isZero(BigDecimal value)
    {
        return nvl(value).compareTo(BigDecimal.ZERO) == 0;
    }

    public static boolean isPositive(BigDecimal value)
    {
        return nvl(value).compareTo(BigDecimal.ZERO) > 0;
    }

    public static boolean isNegative(BigDecimal value)
    {
        return nvl(value).compareTo(BigDecimal.ZERO) < 0;
    }

    public static boolean equals(BigDecimal left, BigDecimal right)
    {
        return scale(left).compareTo(scale(right)) == 0;
    }

    public static BigDecimal localAmount(BigDecimal original, BigDecimal exchangeRate)
    {
        return scale(scale(original).multiply(nvl(exchangeRate)));
    }

    public static BigDecimal add(BigDecimal left, BigDecimal right)
    {
        return scale(nvl(left).add(nvl(right)));
    }

    public static BigDecimal subtract(BigDecimal left, BigDecimal right)
    {
        return scale(nvl(left).subtract(nvl(right)));
    }

    /** 按借贷净额拆分期末借方/贷方（净值法，同一科目只保留一个方向余额） */
    public static BigDecimal signedNet(BigDecimal debit, BigDecimal credit)
    {
        return scale(nvl(debit).subtract(nvl(credit)));
    }
}
