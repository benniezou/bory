package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 工单执行达成率报表头（BORY-12-0182 首批指标二，只读聚合，不建快照表）。
 */
public class ProductionExecutionReport
{
    private LocalDate beginDate;

    private LocalDate endDate;

    /** DAY / MONTH */
    private String granularity;

    /** 车间过滤条件（site.id），null 表示全部车间 */
    private Long workshopSiteId;

    private List<ProductionExecutionLine> rows = new ArrayList<>();

    private long totalDenominatorOrders;

    private long totalCompletedOrders;

    /** 全窗口计划完工日为 NULL、无法归期且本应入分母的可考核工单数（单列） */
    private long unattributedOrders;

    /** 全窗口计划完工日为 NULL 的已作废工单数（仅展示，不参与考核） */
    private long unattributedCancelledOrders;

    private BigDecimal totalPlanQty = BigDecimal.ZERO;

    private BigDecimal totalCompletedQty = BigDecimal.ZERO;

    /** 整体数量达成率；Σplan_qty = 0 时 null */
    private BigDecimal overallQtyAchievementRate;

    /** 整体订单达成率；分母 0 时 null */
    private BigDecimal overallOrderAchievementRate;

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

    public List<ProductionExecutionLine> getRows()
    {
        return rows;
    }

    public void setRows(List<ProductionExecutionLine> rows)
    {
        this.rows = rows;
    }

    public long getTotalDenominatorOrders()
    {
        return totalDenominatorOrders;
    }

    public void setTotalDenominatorOrders(long totalDenominatorOrders)
    {
        this.totalDenominatorOrders = totalDenominatorOrders;
    }

    public long getTotalCompletedOrders()
    {
        return totalCompletedOrders;
    }

    public void setTotalCompletedOrders(long totalCompletedOrders)
    {
        this.totalCompletedOrders = totalCompletedOrders;
    }

    public long getUnattributedOrders()
    {
        return unattributedOrders;
    }

    public void setUnattributedOrders(long unattributedOrders)
    {
        this.unattributedOrders = unattributedOrders;
    }

    public long getUnattributedCancelledOrders()
    {
        return unattributedCancelledOrders;
    }

    public void setUnattributedCancelledOrders(long unattributedCancelledOrders)
    {
        this.unattributedCancelledOrders = unattributedCancelledOrders;
    }

    public BigDecimal getTotalPlanQty()
    {
        return totalPlanQty;
    }

    public void setTotalPlanQty(BigDecimal totalPlanQty)
    {
        this.totalPlanQty = totalPlanQty;
    }

    public BigDecimal getTotalCompletedQty()
    {
        return totalCompletedQty;
    }

    public void setTotalCompletedQty(BigDecimal totalCompletedQty)
    {
        this.totalCompletedQty = totalCompletedQty;
    }

    public BigDecimal getOverallQtyAchievementRate()
    {
        return overallQtyAchievementRate;
    }

    public void setOverallQtyAchievementRate(BigDecimal overallQtyAchievementRate)
    {
        this.overallQtyAchievementRate = overallQtyAchievementRate;
    }

    public BigDecimal getOverallOrderAchievementRate()
    {
        return overallOrderAchievementRate;
    }

    public void setOverallOrderAchievementRate(BigDecimal overallOrderAchievementRate)
    {
        this.overallOrderAchievementRate = overallOrderAchievementRate;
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
