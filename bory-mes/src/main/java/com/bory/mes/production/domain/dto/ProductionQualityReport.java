package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 生产质量统计报表头（完工合格率 / 报废率，BORY-12-0182 首批指标一）。
 * <p>
 * 空档期间保留零值行；比率分母（合格+报废）为 0 的期间返回 null 而非 0。
 */
public class ProductionQualityReport
{
    private LocalDate beginDate;

    private LocalDate endDate;

    /** DAY / MONTH */
    private String granularity;

    /** 车间过滤条件（site.id），null 表示全部车间 */
    private Long workshopSiteId;

    private List<ProductionQualityLine> rows = new ArrayList<>();

    /** 车间维度行：全窗口按工单车间聚合，车间未维护的报工单列为一行（不静默归入他处） */
    private List<ProductionQualityLine> workshopRows = new ArrayList<>();

    private long totalReportRows;

    private BigDecimal totalQualifiedQty = BigDecimal.ZERO;

    private BigDecimal totalScrapQty = BigDecimal.ZERO;

    private BigDecimal totalWorkHours = BigDecimal.ZERO;

    /** 整体合格率；全窗口合格+报废为 0 时 null */
    private BigDecimal overallQualifiedRate;

    /** 整体报废率；同上 */
    private BigDecimal overallScrapRate;

    /** 全窗口完成数与报工合格数不一致的工单数（0082 差异合计） */
    private long totalCompletedDiffOrders;

    /** 差异工单中既无窗口内报工又无窗口内实际完工时间、无法归期的数量（单列不丢弃） */
    private long unattributedDiffOrders;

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

    public Long getWorkshopSiteId()
    {
        return workshopSiteId;
    }

    public void setWorkshopSiteId(Long workshopSiteId)
    {
        this.workshopSiteId = workshopSiteId;
    }

    public List<ProductionQualityLine> getRows()
    {
        return rows;
    }

    public void setRows(List<ProductionQualityLine> rows)
    {
        this.rows = rows;
    }

    public List<ProductionQualityLine> getWorkshopRows()
    {
        return workshopRows;
    }

    public void setWorkshopRows(List<ProductionQualityLine> workshopRows)
    {
        this.workshopRows = workshopRows;
    }

    public long getTotalReportRows()
    {
        return totalReportRows;
    }

    public void setTotalReportRows(long totalReportRows)
    {
        this.totalReportRows = totalReportRows;
    }

    public BigDecimal getTotalQualifiedQty()
    {
        return totalQualifiedQty;
    }

    public void setTotalQualifiedQty(BigDecimal totalQualifiedQty)
    {
        this.totalQualifiedQty = totalQualifiedQty;
    }

    public BigDecimal getTotalScrapQty()
    {
        return totalScrapQty;
    }

    public void setTotalScrapQty(BigDecimal totalScrapQty)
    {
        this.totalScrapQty = totalScrapQty;
    }

    public BigDecimal getTotalWorkHours()
    {
        return totalWorkHours;
    }

    public void setTotalWorkHours(BigDecimal totalWorkHours)
    {
        this.totalWorkHours = totalWorkHours;
    }

    public BigDecimal getOverallQualifiedRate()
    {
        return overallQualifiedRate;
    }

    public void setOverallQualifiedRate(BigDecimal overallQualifiedRate)
    {
        this.overallQualifiedRate = overallQualifiedRate;
    }

    public BigDecimal getOverallScrapRate()
    {
        return overallScrapRate;
    }

    public void setOverallScrapRate(BigDecimal overallScrapRate)
    {
        this.overallScrapRate = overallScrapRate;
    }

    public long getTotalCompletedDiffOrders()
    {
        return totalCompletedDiffOrders;
    }

    public void setTotalCompletedDiffOrders(long totalCompletedDiffOrders)
    {
        this.totalCompletedDiffOrders = totalCompletedDiffOrders;
    }

    public long getUnattributedDiffOrders()
    {
        return unattributedDiffOrders;
    }

    public void setUnattributedDiffOrders(long unattributedDiffOrders)
    {
        this.unattributedDiffOrders = unattributedDiffOrders;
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
