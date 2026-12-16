package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;

/**
 * 生产质量统计的单期行（BORY-12-0182 首批指标一）：该期间报工合格/报废聚合。
 * <p>
 * 合格数量、报废数量按报工记录 report_time 归期；报工侧无合格+报废发生的期间
 * 合格率为 null（分母 0 不谎报 0%）。工单完成数与报工合格数不一致的
 * 差异工单按「该工单最后一次报工时间（无报工取实际完工时间）」归入本期单列展示，
 * 正是台账 0082 要求暴露而非掩盖的 P1 口径。
 */
public class ProductionQualityLine
{
    /** 期间标识：DAY 粒度为 yyyy-MM-dd，MONTH 粒度为 yyyy-MM；车间维度行为 null */
    private String period;

    /** 车间ID（site.id）；车间维度行中 null 表示工单车间未维护（不可归属桶） */
    private Long workshopSiteId;

    private String workshopSiteCode;

    private String workshopSiteName;

    /** 报工记录条数（del_flag=0） */
    private long reportRows;

    private BigDecimal qualifiedQty = BigDecimal.ZERO;

    private BigDecimal scrapQty = BigDecimal.ZERO;

    private BigDecimal workHours = BigDecimal.ZERO;

    /** 报工总量 = 合格 + 报废（合格率/报废率分母） */
    private BigDecimal reportedTotalQty = BigDecimal.ZERO;

    /** 合格率（0-100 百分数）；分母 0 为 null */
    private BigDecimal qualifiedRate;

    /** 报废率（0-100 百分数）；分母 0 为 null */
    private BigDecimal scrapRate;

    /** qualified_qty 为 NULL 的报工行数（列虽 NOT NULL，仍防御性单列） */
    private long nullQualifiedRows;

    /** scrap_qty 为 NULL 的报工行数 */
    private long nullScrapRows;

    /** 无法关联未删除工单的报工行数（孤儿报工，单列不静默丢） */
    private long orphanReportRows;

    /** 关联工单存在但车间为 NULL 的报工行数（车间不可归属） */
    private long unknownWorkshopRows;

    /** 本期完成数 ≠ 报工合格数的工单数（台账 0082 差异暴露） */
    private long completedDiffOrders;

    /** 差异工单 |completed_qty − Σqualified_qty| 合计 */
    private BigDecimal completedDiffQty = BigDecimal.ZERO;

    /** 差异工单号（逗号拼接，最多 20 个，超出以…截断） */
    private String completedDiffMoNos;

    /** 车间维度行专用：属于差异工单的报工行数 */
    private long diffReportRows;

    public long getDiffReportRows()
    {
        return diffReportRows;
    }

    public void setDiffReportRows(long diffReportRows)
    {
        this.diffReportRows = diffReportRows;
    }

    public String getPeriod()
    {
        return period;
    }

    public void setPeriod(String period)
    {
        this.period = period;
    }

    public Long getWorkshopSiteId()
    {
        return workshopSiteId;
    }

    public void setWorkshopSiteId(Long workshopSiteId)
    {
        this.workshopSiteId = workshopSiteId;
    }

    public String getWorkshopSiteCode()
    {
        return workshopSiteCode;
    }

    public void setWorkshopSiteCode(String workshopSiteCode)
    {
        this.workshopSiteCode = workshopSiteCode;
    }

    public String getWorkshopSiteName()
    {
        return workshopSiteName;
    }

    public void setWorkshopSiteName(String workshopSiteName)
    {
        this.workshopSiteName = workshopSiteName;
    }

    public long getReportRows()
    {
        return reportRows;
    }

    public void setReportRows(long reportRows)
    {
        this.reportRows = reportRows;
    }

    public BigDecimal getQualifiedQty()
    {
        return qualifiedQty;
    }

    public void setQualifiedQty(BigDecimal qualifiedQty)
    {
        this.qualifiedQty = qualifiedQty;
    }

    public BigDecimal getScrapQty()
    {
        return scrapQty;
    }

    public void setScrapQty(BigDecimal scrapQty)
    {
        this.scrapQty = scrapQty;
    }

    public BigDecimal getWorkHours()
    {
        return workHours;
    }

    public void setWorkHours(BigDecimal workHours)
    {
        this.workHours = workHours;
    }

    public BigDecimal getReportedTotalQty()
    {
        return reportedTotalQty;
    }

    public void setReportedTotalQty(BigDecimal reportedTotalQty)
    {
        this.reportedTotalQty = reportedTotalQty;
    }

    public BigDecimal getQualifiedRate()
    {
        return qualifiedRate;
    }

    public void setQualifiedRate(BigDecimal qualifiedRate)
    {
        this.qualifiedRate = qualifiedRate;
    }

    public BigDecimal getScrapRate()
    {
        return scrapRate;
    }

    public void setScrapRate(BigDecimal scrapRate)
    {
        this.scrapRate = scrapRate;
    }

    public long getNullQualifiedRows()
    {
        return nullQualifiedRows;
    }

    public void setNullQualifiedRows(long nullQualifiedRows)
    {
        this.nullQualifiedRows = nullQualifiedRows;
    }

    public long getNullScrapRows()
    {
        return nullScrapRows;
    }

    public void setNullScrapRows(long nullScrapRows)
    {
        this.nullScrapRows = nullScrapRows;
    }

    public long getOrphanReportRows()
    {
        return orphanReportRows;
    }

    public void setOrphanReportRows(long orphanReportRows)
    {
        this.orphanReportRows = orphanReportRows;
    }

    public long getUnknownWorkshopRows()
    {
        return unknownWorkshopRows;
    }

    public void setUnknownWorkshopRows(long unknownWorkshopRows)
    {
        this.unknownWorkshopRows = unknownWorkshopRows;
    }

    public long getCompletedDiffOrders()
    {
        return completedDiffOrders;
    }

    public void setCompletedDiffOrders(long completedDiffOrders)
    {
        this.completedDiffOrders = completedDiffOrders;
    }

    public BigDecimal getCompletedDiffQty()
    {
        return completedDiffQty;
    }

    public void setCompletedDiffQty(BigDecimal completedDiffQty)
    {
        this.completedDiffQty = completedDiffQty;
    }

    public String getCompletedDiffMoNos()
    {
        return completedDiffMoNos;
    }

    public void setCompletedDiffMoNos(String completedDiffMoNos)
    {
        this.completedDiffMoNos = completedDiffMoNos;
    }
}
