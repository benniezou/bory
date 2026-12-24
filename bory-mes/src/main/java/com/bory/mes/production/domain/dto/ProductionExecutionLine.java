package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;

/**
 * 工单执行达成率的单期行（BORY-12-0182 首批指标二）：按计划完工日归期。
 * <p>
 * 分母工单 = 未删除、非作废（CANCELLED）、非未下达（DRAFT）且 plan_qty &gt; 0 的工单；
 * 已作废 / 未下达 / 无计划量分别单列计数，绝不混入分母。
 * 数量口径达成率 = Σcompleted_qty / Σplan_qty；订单口径达成率 = 已完工 / 分母。
 * 比率分母为 0 返回 null，不谎报 0%。
 */
public class ProductionExecutionLine
{
    /** 期间标识：DAY 粒度为 yyyy-MM-dd，MONTH 粒度为 yyyy-MM */
    private String period;

    /** 达成率分母工单数（COMPLETED + PARTIAL_COMPLETED + RELEASED/IN_PROGRESS + 其他在途状态） */
    private long denominatorOrders;

    private long completedOrders;

    /** 已完工且实际完工日不晚于计划完工日 */
    private long onTimeCompletedOrders;

    /** 已完工但实际完工日晚于计划完工日 */
    private long lateCompletedOrders;

    /** 状态已完工但 actual_end_time 为空（无法证实按期，单列） */
    private long completedNoEndOrders;

    private long partialCompletedOrders;

    /** 已下达 / 生产中（在途，入分母不计达成） */
    private long inWorkOrders;

    /** 分母内出现的其他状态（防御字典外新值，不静默丢） */
    private long otherStatusOrders;

    /** 剔除：已作废 */
    private long cancelledOrders;

    /** 剔除：未下达（DRAFT） */
    private long draftOrders;

    /** 剔除：非作废非草稿但 plan_qty ≤ 0（无计划量不可考核） */
    private long zeroPlanOrders;

    /** 分母工单计划量合计 */
    private BigDecimal planQty = BigDecimal.ZERO;

    /** 分母工单完工量合计 */
    private BigDecimal completedQty = BigDecimal.ZERO;

    /** 数量达成率（0-100）；Σplan_qty = 0 时 null */
    private BigDecimal qtyAchievementRate;

    /** 订单达成率（0-100）；分母 0 时 null */
    private BigDecimal orderAchievementRate;

    public String getPeriod()
    {
        return period;
    }

    public void setPeriod(String period)
    {
        this.period = period;
    }

    public long getDenominatorOrders()
    {
        return denominatorOrders;
    }

    public void setDenominatorOrders(long denominatorOrders)
    {
        this.denominatorOrders = denominatorOrders;
    }

    public long getCompletedOrders()
    {
        return completedOrders;
    }

    public void setCompletedOrders(long completedOrders)
    {
        this.completedOrders = completedOrders;
    }

    public long getOnTimeCompletedOrders()
    {
        return onTimeCompletedOrders;
    }

    public void setOnTimeCompletedOrders(long onTimeCompletedOrders)
    {
        this.onTimeCompletedOrders = onTimeCompletedOrders;
    }

    public long getLateCompletedOrders()
    {
        return lateCompletedOrders;
    }

    public void setLateCompletedOrders(long lateCompletedOrders)
    {
        this.lateCompletedOrders = lateCompletedOrders;
    }

    public long getCompletedNoEndOrders()
    {
        return completedNoEndOrders;
    }

    public void setCompletedNoEndOrders(long completedNoEndOrders)
    {
        this.completedNoEndOrders = completedNoEndOrders;
    }

    public long getPartialCompletedOrders()
    {
        return partialCompletedOrders;
    }

    public void setPartialCompletedOrders(long partialCompletedOrders)
    {
        this.partialCompletedOrders = partialCompletedOrders;
    }

    public long getInWorkOrders()
    {
        return inWorkOrders;
    }

    public void setInWorkOrders(long inWorkOrders)
    {
        this.inWorkOrders = inWorkOrders;
    }

    public long getOtherStatusOrders()
    {
        return otherStatusOrders;
    }

    public void setOtherStatusOrders(long otherStatusOrders)
    {
        this.otherStatusOrders = otherStatusOrders;
    }

    public long getCancelledOrders()
    {
        return cancelledOrders;
    }

    public void setCancelledOrders(long cancelledOrders)
    {
        this.cancelledOrders = cancelledOrders;
    }

    public long getDraftOrders()
    {
        return draftOrders;
    }

    public void setDraftOrders(long draftOrders)
    {
        this.draftOrders = draftOrders;
    }

    public long getZeroPlanOrders()
    {
        return zeroPlanOrders;
    }

    public void setZeroPlanOrders(long zeroPlanOrders)
    {
        this.zeroPlanOrders = zeroPlanOrders;
    }

    public BigDecimal getPlanQty()
    {
        return planQty;
    }

    public void setPlanQty(BigDecimal planQty)
    {
        this.planQty = planQty;
    }

    public BigDecimal getCompletedQty()
    {
        return completedQty;
    }

    public void setCompletedQty(BigDecimal completedQty)
    {
        this.completedQty = completedQty;
    }

    public BigDecimal getQtyAchievementRate()
    {
        return qtyAchievementRate;
    }

    public void setQtyAchievementRate(BigDecimal qtyAchievementRate)
    {
        this.qtyAchievementRate = qtyAchievementRate;
    }

    public BigDecimal getOrderAchievementRate()
    {
        return orderAchievementRate;
    }

    public void setOrderAchievementRate(BigDecimal orderAchievementRate)
    {
        this.orderAchievementRate = orderAchievementRate;
    }
}
