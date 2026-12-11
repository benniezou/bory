package com.bory.fms.domain.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.bory.fms.domain.FmGlBalance;

/**
 * 试算平衡表：科目余额视图 + 六列合计 + 平衡判定。
 * <p>
 * 期初/本期/期末三组借贷合计各自相等即 balanced=true；余额行按币种过滤后
 * 只会在同一计量口径内求和，外币原币行的原币金额不参与本位币异币种混算。
 */
public class TrialBalanceReport
{
    private Long periodId;

    private String periodName;

    private String currencyCode;

    private List<FmGlBalance> rows = new ArrayList<>();

    private BigDecimal totalOpeningDebit = BigDecimal.ZERO;

    private BigDecimal totalOpeningCredit = BigDecimal.ZERO;

    private BigDecimal totalPeriodDebit = BigDecimal.ZERO;

    private BigDecimal totalPeriodCredit = BigDecimal.ZERO;

    private BigDecimal totalEndingDebit = BigDecimal.ZERO;

    private BigDecimal totalEndingCredit = BigDecimal.ZERO;

    private boolean balanced;

    public Long getPeriodId()
    {
        return periodId;
    }

    public void setPeriodId(Long periodId)
    {
        this.periodId = periodId;
    }

    public String getPeriodName()
    {
        return periodName;
    }

    public void setPeriodName(String periodName)
    {
        this.periodName = periodName;
    }

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public List<FmGlBalance> getRows()
    {
        return rows;
    }

    public void setRows(List<FmGlBalance> rows)
    {
        this.rows = rows;
    }

    public BigDecimal getTotalOpeningDebit()
    {
        return totalOpeningDebit;
    }

    public void setTotalOpeningDebit(BigDecimal totalOpeningDebit)
    {
        this.totalOpeningDebit = totalOpeningDebit;
    }

    public BigDecimal getTotalOpeningCredit()
    {
        return totalOpeningCredit;
    }

    public void setTotalOpeningCredit(BigDecimal totalOpeningCredit)
    {
        this.totalOpeningCredit = totalOpeningCredit;
    }

    public BigDecimal getTotalPeriodDebit()
    {
        return totalPeriodDebit;
    }

    public void setTotalPeriodDebit(BigDecimal totalPeriodDebit)
    {
        this.totalPeriodDebit = totalPeriodDebit;
    }

    public BigDecimal getTotalPeriodCredit()
    {
        return totalPeriodCredit;
    }

    public void setTotalPeriodCredit(BigDecimal totalPeriodCredit)
    {
        this.totalPeriodCredit = totalPeriodCredit;
    }

    public BigDecimal getTotalEndingDebit()
    {
        return totalEndingDebit;
    }

    public void setTotalEndingDebit(BigDecimal totalEndingDebit)
    {
        this.totalEndingDebit = totalEndingDebit;
    }

    public BigDecimal getTotalEndingCredit()
    {
        return totalEndingCredit;
    }

    public void setTotalEndingCredit(BigDecimal totalEndingCredit)
    {
        this.totalEndingCredit = totalEndingCredit;
    }

    public boolean isBalanced()
    {
        return balanced;
    }

    public void setBalanced(boolean balanced)
    {
        this.balanced = balanced;
    }
}
