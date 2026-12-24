package com.bory.outsource.domain.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 外协成本纯计算：移动平均单位成本、应耗量、模具模次增量。
 * <p>所有方法对 null 入参按 0 处理，不抛异常；调用方负责业务前置校验。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public final class OutsideCostCalculator
{
    private OutsideCostCalculator() { }

    /**
     * 移动平均成本：加权平均后保留 6 位；总数量为 0 时返回 0。
     */
    public static BigDecimal movingAverage(BigDecimal beforeQty, BigDecimal beforeCost,
            BigDecimal inQty, BigDecimal inCost)
    {
        BigDecimal total = nz(beforeQty).add(nz(inQty));
        if (total.signum() == 0)
        {
            return BigDecimal.ZERO;
        }
        return nz(beforeQty).multiply(nz(beforeCost)).add(nz(inQty).multiply(nz(inCost)))
                .divide(total, 6, RoundingMode.HALF_UP);
    }

    /**
     * 应耗量：(有效入库 + 报废) × 单耗 × (1 + 损耗率)，保留 6 位。
     */
    public static BigDecimal needConsume(BigDecimal effectiveQty, BigDecimal scrapQty,
            BigDecimal perQty, BigDecimal lossRate)
    {
        return nz(effectiveQty).add(nz(scrapQty)).multiply(nz(perQty))
                .multiply(BigDecimal.ONE.add(nz(lossRate))).setScale(6, RoundingMode.HALF_UP);
    }

    /**
     * 模次增量：按穴数向上取整；数量或穴数非正时返回 0。
     * <p>单参口径要求调用方传入 (有效入库 + 报废) 的总量（spec 5.5 步 6）；
     * 若手头是两个量，直接用三参重载避免漏算报废。</p>
     */
    public static int shotsDelta(BigDecimal effectiveQty, int cavityCount)
    {
        if (cavityCount <= 0 || nz(effectiveQty).signum() <= 0)
        {
            return 0;
        }
        return nz(effectiveQty).divide(BigDecimal.valueOf(cavityCount), 0, RoundingMode.CEILING).intValue();
    }

    /**
     * 模次增量重载：(有效入库 + 报废) 一次传入，与 spec 5.5 步 6 口径一致。
     */
    public static int shotsDelta(BigDecimal effectiveQty, BigDecimal scrapQty, int cavityCount)
    {
        return shotsDelta(nz(effectiveQty).add(nz(scrapQty)), cavityCount);
    }

    private static BigDecimal nz(BigDecimal v)
    {
        return v == null ? BigDecimal.ZERO : v;
    }
}
