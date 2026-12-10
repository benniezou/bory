package com.bory.pmc.domain.vo;

import java.math.BigDecimal;

import com.bory.pmc.domain.PmcMpsPlan;

/**
 * PMC 主生产计划列表/详情 VO：计划主档 + 行表聚合回填
 * <p>
 * 聚合字段（行数、期间数、毛/供应/净/计划量合计）由 {@code PmcMpsLineMapper.selectPlanStats}
 * 一次 group by 得出后按计划ID回填，不在循环里逐计划查行表。
 * 继承 PmcMpsPlan 而不是复制字段：计划主档的列口径（含状态字典值、审核人/审核时间）
 * 只有一处定义，页面加列不必同步改 VO；主键 Long 的 ToStringSerializer 也在实体上已声明。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcMpsPlanVO extends PmcMpsPlan
{
    private static final long serialVersionUID = 1L;

    /** MPS 明细行数（0 表示尚未运算） */
    private Integer lineCount;

    /** 已生成行覆盖的期间数（distinct period_start） */
    private Integer periodCount;

    /** 毛需求合计 */
    private BigDecimal grossDemandQtyTotal;

    /** 可用供应合计（运算时点快照） */
    private BigDecimal supplyQtyTotal;

    /** 净需求合计（列表默认排序依据） */
    private BigDecimal netQtyTotal;

    /** 计划生产量合计（计划员调整后的口径，排程消费的就是这个量） */
    private BigDecimal planQtyTotal;

    public Integer getLineCount() { return lineCount; }
    public void setLineCount(Integer lineCount) { this.lineCount = lineCount; }

    public Integer getPeriodCount() { return periodCount; }
    public void setPeriodCount(Integer periodCount) { this.periodCount = periodCount; }

    public BigDecimal getGrossDemandQtyTotal() { return grossDemandQtyTotal; }
    public void setGrossDemandQtyTotal(BigDecimal grossDemandQtyTotal) { this.grossDemandQtyTotal = grossDemandQtyTotal; }

    public BigDecimal getSupplyQtyTotal() { return supplyQtyTotal; }
    public void setSupplyQtyTotal(BigDecimal supplyQtyTotal) { this.supplyQtyTotal = supplyQtyTotal; }

    public BigDecimal getNetQtyTotal() { return netQtyTotal; }
    public void setNetQtyTotal(BigDecimal netQtyTotal) { this.netQtyTotal = netQtyTotal; }

    public BigDecimal getPlanQtyTotal() { return planQtyTotal; }
    public void setPlanQtyTotal(BigDecimal planQtyTotal) { this.planQtyTotal = planQtyTotal; }
}
