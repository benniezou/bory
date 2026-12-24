package com.bory.purchase.domain.dto;

import java.math.BigDecimal;

/**
 * 交付及时率单期行：按要求交期归期的订单行分桶计数与及时率。
 * <p>
 * dueLines = onTimeLines + lateLines + partialOpenLines + overdueNoneLines；
 * notDueLines（未到期未收完）与 closedLines（已关闭）、unknownDoneLines
 * （完成但无可关联收货日）不计入分母，单列保证口径可解释。
 */
public class PurchaseDeliveryOnTimeLine
{
    /** 期间标识：DAY 粒度为 yyyy-MM-dd，MONTH 粒度为 yyyy-MM */
    private String period;

    private long dueLines;

    private long onTimeLines;

    private long lateLines;

    private long partialOpenLines;

    private long overdueNoneLines;

    private long unknownDoneLines;

    private long notDueLines;

    private long closedLines;

    /** 及时率（0-100 百分数，2 位小数），分母为 0 时为 null */
    private BigDecimal onTimeRate;

    public String getPeriod()
    {
        return period;
    }

    public void setPeriod(String period)
    {
        this.period = period;
    }

    public long getDueLines()
    {
        return dueLines;
    }

    public void setDueLines(long dueLines)
    {
        this.dueLines = dueLines;
    }

    public long getOnTimeLines()
    {
        return onTimeLines;
    }

    public void setOnTimeLines(long onTimeLines)
    {
        this.onTimeLines = onTimeLines;
    }

    public long getLateLines()
    {
        return lateLines;
    }

    public void setLateLines(long lateLines)
    {
        this.lateLines = lateLines;
    }

    public long getPartialOpenLines()
    {
        return partialOpenLines;
    }

    public void setPartialOpenLines(long partialOpenLines)
    {
        this.partialOpenLines = partialOpenLines;
    }

    public long getOverdueNoneLines()
    {
        return overdueNoneLines;
    }

    public void setOverdueNoneLines(long overdueNoneLines)
    {
        this.overdueNoneLines = overdueNoneLines;
    }

    public long getUnknownDoneLines()
    {
        return unknownDoneLines;
    }

    public void setUnknownDoneLines(long unknownDoneLines)
    {
        this.unknownDoneLines = unknownDoneLines;
    }

    public long getNotDueLines()
    {
        return notDueLines;
    }

    public void setNotDueLines(long notDueLines)
    {
        this.notDueLines = notDueLines;
    }

    public long getClosedLines()
    {
        return closedLines;
    }

    public void setClosedLines(long closedLines)
    {
        this.closedLines = closedLines;
    }

    public BigDecimal getOnTimeRate()
    {
        return onTimeRate;
    }

    public void setOnTimeRate(BigDecimal onTimeRate)
    {
        this.onTimeRate = onTimeRate;
    }
}
