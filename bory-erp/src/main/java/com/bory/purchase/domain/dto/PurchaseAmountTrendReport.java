package com.bory.purchase.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 采购金额趋势报表（BORY-12-0149 首批指标之一，只读聚合，不建快照表）。
 * <p>
 * 口径：下单金额取已生效采购订单（purchase_order.audit_status='2'、del_flag='0'）
 * 的价税合计，按 order_date 归期；收货金额取已入库收货单
 * （purchase_receipt.receipt_status='2'、del_flag='0'）的本币价税合计
 * total_amount，按 receipt_date 归期。total_amount 为 NULL 的单据不计入合计，
 * 但单列 missingAmountRows 行数（NULL 汇率同理 missingRateRows），不静默按 0 谎报。
 * 金额为本币（CNY）口径，2 位小数。
 */
public class PurchaseAmountTrendReport
{
    private LocalDate beginDate;

    private LocalDate endDate;

    /** 聚合粒度：DAY / MONTH */
    private String granularity;

    private List<PurchaseAmountTrendLine> rows = new ArrayList<>();

    private BigDecimal totalOrderAmount = BigDecimal.ZERO;

    private BigDecimal totalReceiptAmount = BigDecimal.ZERO;

    /** 窗口内金额列为 NULL 的生效订单数 */
    private long orderMissingAmountRows;

    /** 窗口内 total_amount 为 NULL 的已入库收货单数 */
    private long receiptMissingAmountRows;

    /** 窗口内 exchange_rate 为 NULL 的已入库收货单数（BORY-12-0147 修复前存量） */
    private long receiptMissingRateRows;

    private String note;

    public LocalDate getBeginDate()
    {
        return beginDate;
    }

    public void setBeginDate(LocalDate beginDate)
    {
        this.beginDate = beginDate;
    }

    public LocalDate getEndDate()
    {
        return endDate;
    }

    public void setEndDate(LocalDate endDate)
    {
        this.endDate = endDate;
    }

    public String getGranularity()
    {
        return granularity;
    }

    public void setGranularity(String granularity)
    {
        this.granularity = granularity;
    }

    public List<PurchaseAmountTrendLine> getRows()
    {
        return rows;
    }

    public void setRows(List<PurchaseAmountTrendLine> rows)
    {
        this.rows = rows;
    }

    public BigDecimal getTotalOrderAmount()
    {
        return totalOrderAmount;
    }

    public void setTotalOrderAmount(BigDecimal totalOrderAmount)
    {
        this.totalOrderAmount = totalOrderAmount;
    }

    public BigDecimal getTotalReceiptAmount()
    {
        return totalReceiptAmount;
    }

    public void setTotalReceiptAmount(BigDecimal totalReceiptAmount)
    {
        this.totalReceiptAmount = totalReceiptAmount;
    }

    public long getOrderMissingAmountRows()
    {
        return orderMissingAmountRows;
    }

    public void setOrderMissingAmountRows(long orderMissingAmountRows)
    {
        this.orderMissingAmountRows = orderMissingAmountRows;
    }

    public long getReceiptMissingAmountRows()
    {
        return receiptMissingAmountRows;
    }

    public void setReceiptMissingAmountRows(long receiptMissingAmountRows)
    {
        this.receiptMissingAmountRows = receiptMissingAmountRows;
    }

    public long getReceiptMissingRateRows()
    {
        return receiptMissingRateRows;
    }

    public void setReceiptMissingRateRows(long receiptMissingRateRows)
    {
        this.receiptMissingRateRows = receiptMissingRateRows;
    }

    public String getNote()
    {
        return note;
    }

    public void setNote(String note)
    {
        this.note = note;
    }
}
