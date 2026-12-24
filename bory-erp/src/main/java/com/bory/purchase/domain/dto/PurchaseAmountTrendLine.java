package com.bory.purchase.domain.dto;

import java.math.BigDecimal;

/**
 * 采购金额趋势的单期行：该期内已生效订单下单金额与已入库收货金额。
 * <p>
 * 缺金额/缺汇率的单据不计入金额合计，单列计数供前端标注数据质量。
 */
public class PurchaseAmountTrendLine
{
    /** 期间标识：DAY 粒度为 yyyy-MM-dd，MONTH 粒度为 yyyy-MM */
    private String period;

    private BigDecimal orderAmount = BigDecimal.ZERO;

    private long orderCount;

    private long orderMissingAmountCount;

    private BigDecimal receiptAmount = BigDecimal.ZERO;

    private long receiptCount;

    private long receiptMissingAmountCount;

    private long receiptMissingRateCount;

    public String getPeriod()
    {
        return period;
    }

    public void setPeriod(String period)
    {
        this.period = period;
    }

    public BigDecimal getOrderAmount()
    {
        return orderAmount;
    }

    public void setOrderAmount(BigDecimal orderAmount)
    {
        this.orderAmount = orderAmount;
    }

    public long getOrderCount()
    {
        return orderCount;
    }

    public void setOrderCount(long orderCount)
    {
        this.orderCount = orderCount;
    }

    public long getOrderMissingAmountCount()
    {
        return orderMissingAmountCount;
    }

    public void setOrderMissingAmountCount(long orderMissingAmountCount)
    {
        this.orderMissingAmountCount = orderMissingAmountCount;
    }

    public BigDecimal getReceiptAmount()
    {
        return receiptAmount;
    }

    public void setReceiptAmount(BigDecimal receiptAmount)
    {
        this.receiptAmount = receiptAmount;
    }

    public long getReceiptCount()
    {
        return receiptCount;
    }

    public void setReceiptCount(long receiptCount)
    {
        this.receiptCount = receiptCount;
    }

    public long getReceiptMissingAmountCount()
    {
        return receiptMissingAmountCount;
    }

    public void setReceiptMissingAmountCount(long receiptMissingAmountCount)
    {
        this.receiptMissingAmountCount = receiptMissingAmountCount;
    }

    public long getReceiptMissingRateCount()
    {
        return receiptMissingRateCount;
    }

    public void setReceiptMissingRateCount(long receiptMissingRateCount)
    {
        this.receiptMissingRateCount = receiptMissingRateCount;
    }
}
