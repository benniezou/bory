package com.bory.outsource.domain.vo;

import java.math.BigDecimal;

/**
 * 委外质检数量三分解结果：有效入库 / 冻结 / 判废。
 * <p>有效入库 + 冻结 + 判废 = 报检量，由 {@code OutsourceQtyCalculator.split} 保证守恒。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OutsourceQtySplit
{
    /** 有效入库数量（合格量 + 让步接收的不良量） */
    private final BigDecimal effectiveStockQty;

    /** 冻结数量（返修等待重收） */
    private final BigDecimal holdQty;

    /** 判废数量 */
    private final BigDecimal scrapQty;

    public OutsourceQtySplit(BigDecimal effectiveStockQty, BigDecimal holdQty, BigDecimal scrapQty)
    {
        this.effectiveStockQty = effectiveStockQty;
        this.holdQty = holdQty;
        this.scrapQty = scrapQty;
    }

    public BigDecimal getEffectiveStockQty()
    {
        return effectiveStockQty;
    }

    public BigDecimal getHoldQty()
    {
        return holdQty;
    }

    public BigDecimal getScrapQty()
    {
        return scrapQty;
    }
}
