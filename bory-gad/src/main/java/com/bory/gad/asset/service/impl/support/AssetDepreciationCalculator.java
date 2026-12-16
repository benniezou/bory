package com.bory.gad.asset.service.impl.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import com.bory.gad.asset.domain.AssetInfo;

/**
 * 折旧计算纯函数：试算与正式计提共用同一套口径，避免两条路径算出不同金额。
 * <p>口径：直线法月折旧 =（原值 - 净残值）/ 寿命月数，保留两位 HALF_UP；
 * 封顶剩余可提额，净值不低于净残值；当月启用不按天折算。
 * 入参金额列均为 decimal(18,2)，封顶分支返回的 scale 继承 remaining（同为 2 位）。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
public final class AssetDepreciationCalculator
{
    public static final String METHOD_STRAIGHT_LINE = "STRAIGHT_LINE";

    private static final String STATUS_SCRAPPED = "SCRAPPED";

    private AssetDepreciationCalculator()
    {
    }

    /**
     * 本期是否应计提：已报废、非直线法、寿命非正、启用日期晚于期末、无可提额一律跳过。
     * periodEnd 传 null 表示不做启用日期过滤（当前调用方均由 periodMonth 派生，实际不会传 null）。
     */
    public static boolean eligible(AssetInfo asset, LocalDate periodEnd)
    {
        if (asset == null || asset.getOriginalValue() == null || asset.getResidualValue() == null)
        {
            return false;
        }
        if (STATUS_SCRAPPED.equals(asset.getAssetStatus())
                || !METHOD_STRAIGHT_LINE.equals(asset.getDepreciationMethod())
                || asset.getUsefulLifeMonths() == null || asset.getUsefulLifeMonths() <= 0)
        {
            return false;
        }
        if (asset.getEnableDate() != null && periodEnd != null && asset.getEnableDate().isAfter(periodEnd))
        {
            return false;
        }
        return monthlyAmount(asset) != null;
    }

    /**
     * 本月折旧额；返回 null 表示本期不该计提（已提足或舍入后为 0）。
     */
    public static BigDecimal monthlyAmount(AssetInfo asset)
    {
        if (asset == null || asset.getOriginalValue() == null || asset.getResidualValue() == null
                || asset.getUsefulLifeMonths() == null || asset.getUsefulLifeMonths() <= 0)
        {
            return null;
        }
        BigDecimal maxDepreciable = asset.getOriginalValue().subtract(asset.getResidualValue());
        BigDecimal accumulated = asset.getAccumulatedDepreciation() == null
                ? BigDecimal.ZERO : asset.getAccumulatedDepreciation();
        BigDecimal remaining = maxDepreciable.subtract(accumulated);
        if (remaining.signum() <= 0)
        {
            return null;
        }
        BigDecimal monthly = maxDepreciable.divide(
                BigDecimal.valueOf(asset.getUsefulLifeMonths()), 2, RoundingMode.HALF_UP);
        if (monthly.signum() <= 0)
        {
            return null;
        }
        return monthly.min(remaining);
    }
}
