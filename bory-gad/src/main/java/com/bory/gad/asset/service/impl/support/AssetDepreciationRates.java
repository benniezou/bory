package com.bory.gad.asset.service.impl.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 折旧率换算工具
 * <p>
 * 三个口径同时在用，容易混：
 * 预计净残值率 residual_rate —— 百分数形式（5% 存 5.0000）；
 * 年折旧率 annual_depreciation_rate —— 小数形式（9.5% 存 0.095）；
 * 使用年限 useful_life_months —— 月。
 * 年折旧率 = (1 - 残值率/100) / (月数/12)，直线法、无减值。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public final class AssetDepreciationRates
{
    /** 年折旧率保留小数位，与国标导入列一致 */
    private static final int RATE_SCALE = 8;

    private AssetDepreciationRates()
    {
    }

    /**
     * 按直线法计算年折旧率
     *
     * @param residualRatePercent 预计净残值率，百分数形式（5 表示 5%）
     * @param usefulLifeMonths    预计使用年限（月）
     * @return 年折旧率小数形式；任一参数缺失或年限非正时返回 null
     */
    public static BigDecimal annualRate(BigDecimal residualRatePercent, Integer usefulLifeMonths)
    {
        if (residualRatePercent == null || usefulLifeMonths == null || usefulLifeMonths <= 0)
        {
            return null;
        }
        BigDecimal netRate = BigDecimal.ONE.subtract(
                residualRatePercent.divide(BigDecimal.valueOf(100), RATE_SCALE, RoundingMode.HALF_UP));
        BigDecimal years = BigDecimal.valueOf(usefulLifeMonths)
                .divide(BigDecimal.valueOf(12), RATE_SCALE, RoundingMode.HALF_UP);
        if (years.compareTo(BigDecimal.ZERO) == 0)
        {
            return null;
        }
        return netRate.divide(years, RATE_SCALE, RoundingMode.HALF_UP);
    }
}
