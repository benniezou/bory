package com.bory.purchase.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 采购交付及时率报表（BORY-12-0149 首批指标之二，只读聚合）。
 * <p>
 * 口径：以已生效采购订单（purchase_order.audit_status='2'、del_flag='0'）的
 * 订单行要求交期（purchase_order_item.delivery_date）落在统计窗口、行数量 &gt; 0
 * 的行为基数；行状态为已关闭（line_status='3'）的单列，不进入分母。
 * 完成判定用行累计收货量 received_qty 与 order_qty 比较；实际到货日取该行
 * 已入库收货单（purchase_receipt.receipt_status='2'）经 po_item_id 关联的最大收货日。
 * 及时 = 已完成且最后收货日 &le; 要求交期；分母 = 及时 + 迟交 + 超期部分到货 +
 * 超期未到货；比率 0-100 百分数（2 位小数），分母为 0 的期比率返回 null。
 */
public class PurchaseDeliveryOnTimeReport
{
    private LocalDate beginDate;

    private LocalDate endDate;

    /** 聚合粒度：DAY / MONTH */
    private String granularity;

    /** 到期判定基准日：min(endDate, 当日)，晚于基准日未到货的行视为未到期 */
    private LocalDate asOfDate;

    private List<PurchaseDeliveryOnTimeLine> rows = new ArrayList<>();

    private long totalDueLines;

    private long totalOnTimeLines;

    private long totalLateLines;

    private long totalPartialOpenLines;

    private long totalOverdueNoneLines;

    /** 已完成但无可关联收货日期的行数（历史导入单，不入分母，单列可解释） */
    private long totalUnknownDoneLines;

    private long totalNotDueLines;

    private long totalClosedLines;

    /** 整期及时率（0-100，2 位小数），分母为 0 时为 null */
    private BigDecimal overallOnTimeRate;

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

    public LocalDate getAsOfDate()
    {
        return asOfDate;
    }

    public void setAsOfDate(LocalDate asOfDate)
    {
        this.asOfDate = asOfDate;
    }

    public List<PurchaseDeliveryOnTimeLine> getRows()
    {
        return rows;
    }

    public void setRows(List<PurchaseDeliveryOnTimeLine> rows)
    {
        this.rows = rows;
    }

    public long getTotalDueLines()
    {
        return totalDueLines;
    }

    public void setTotalDueLines(long totalDueLines)
    {
        this.totalDueLines = totalDueLines;
    }

    public long getTotalOnTimeLines()
    {
        return totalOnTimeLines;
    }

    public void setTotalOnTimeLines(long totalOnTimeLines)
    {
        this.totalOnTimeLines = totalOnTimeLines;
    }

    public long getTotalLateLines()
    {
        return totalLateLines;
    }

    public void setTotalLateLines(long totalLateLines)
    {
        this.totalLateLines = totalLateLines;
    }

    public long getTotalPartialOpenLines()
    {
        return totalPartialOpenLines;
    }

    public void setTotalPartialOpenLines(long totalPartialOpenLines)
    {
        this.totalPartialOpenLines = totalPartialOpenLines;
    }

    public long getTotalOverdueNoneLines()
    {
        return totalOverdueNoneLines;
    }

    public void setTotalOverdueNoneLines(long totalOverdueNoneLines)
    {
        this.totalOverdueNoneLines = totalOverdueNoneLines;
    }

    public long getTotalUnknownDoneLines()
    {
        return totalUnknownDoneLines;
    }

    public void setTotalUnknownDoneLines(long totalUnknownDoneLines)
    {
        this.totalUnknownDoneLines = totalUnknownDoneLines;
    }

    public long getTotalNotDueLines()
    {
        return totalNotDueLines;
    }

    public void setTotalNotDueLines(long totalNotDueLines)
    {
        this.totalNotDueLines = totalNotDueLines;
    }

    public long getTotalClosedLines()
    {
        return totalClosedLines;
    }

    public void setTotalClosedLines(long totalClosedLines)
    {
        this.totalClosedLines = totalClosedLines;
    }

    public BigDecimal getOverallOnTimeRate()
    {
        return overallOnTimeRate;
    }

    public void setOverallOnTimeRate(BigDecimal overallOnTimeRate)
    {
        this.overallOnTimeRate = overallOnTimeRate;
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
