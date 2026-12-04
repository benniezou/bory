package com.bory.asset.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.bory.asset.domain.AssetInfo;
import com.bory.asset.service.impl.support.AssetDepreciationCalculator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AssetDepreciationCalculatorTest
{
    private static final LocalDate PERIOD_END = LocalDate.of(2026, 11, 30);

    @Test
    @DisplayName("月折旧 =（原值 - 净残值）/ 寿命，保留两位 HALF_UP")
    void monthlyRoundedHalfUp()
    {
        AssetInfo asset = asset("100000.00", "5000.00", 60);
        assertEquals(new BigDecimal("1583.33"), AssetDepreciationCalculator.monthlyAmount(asset));
    }

    @Test
    @DisplayName("第三位小数为 5 时进位（HALF_UP，非截断）")
    void monthlyRoundsAtHalfBoundary()
    {
        // 可提额 1001.00，1001.00 / 8 = 125.125：HALF_UP 得 125.13，截断得 125.12
        AssetInfo asset = asset("1251.25", "250.25", 8);
        assertEquals(new BigDecimal("125.13"), AssetDepreciationCalculator.monthlyAmount(asset));
    }

    @Test
    @DisplayName("本月额封顶剩余可提额，净值不低于净残值")
    void cappedByRemaining()
    {
        AssetInfo asset = asset("100000.00", "5000.00", 60);
        asset.setAccumulatedDepreciation(new BigDecimal("94000.00"));
        assertEquals(new BigDecimal("1000.00"), AssetDepreciationCalculator.monthlyAmount(asset));
    }

    @Test
    @DisplayName("已提足返回 null（跳过）")
    void fullyDepreciatedSkipped()
    {
        AssetInfo asset = asset("100000.00", "5000.00", 60);
        asset.setAccumulatedDepreciation(new BigDecimal("95000.00"));
        assertNull(AssetDepreciationCalculator.monthlyAmount(asset));
    }

    @Test
    @DisplayName("月额舍入后为 0 时跳过（原值≈净残值）")
    void zeroMonthlySkipped()
    {
        // 可提额 0.10，0.10 / 60 = 0.0017，保留两位后为 0.00
        AssetInfo asset = asset("100.00", "99.90", 60);
        assertNull(AssetDepreciationCalculator.monthlyAmount(asset));
    }

    @Test
    @DisplayName("非直线法/已报废/启用日期晚于期末/寿命为 0 均不合格")
    void eligibleFilters()
    {
        AssetInfo normal = asset("100000.00", "5000.00", 60);
        assertTrue(AssetDepreciationCalculator.eligible(normal, PERIOD_END));

        AssetInfo scrapped = asset("100000.00", "5000.00", 60);
        scrapped.setAssetStatus("SCRAPPED");
        assertFalse(AssetDepreciationCalculator.eligible(scrapped, PERIOD_END));

        AssetInfo none = asset("100000.00", "5000.00", 60);
        none.setDepreciationMethod("NONE");
        assertFalse(AssetDepreciationCalculator.eligible(none, PERIOD_END));

        AssetInfo future = asset("100000.00", "5000.00", 60);
        future.setEnableDate(LocalDate.of(2027, 1, 1));
        assertFalse(AssetDepreciationCalculator.eligible(future, PERIOD_END));

        AssetInfo zeroLife = asset("100000.00", "5000.00", 0);
        assertFalse(AssetDepreciationCalculator.eligible(zeroLife, PERIOD_END));
    }

    @Test
    @DisplayName("入参缺失防御与「无可提额」过滤")
    void nullSafetyAndNoRemaining()
    {
        assertNull(AssetDepreciationCalculator.monthlyAmount(null));

        AssetInfo missingValue = asset("100000.00", "5000.00", 60);
        missingValue.setResidualValue(null);
        assertNull(AssetDepreciationCalculator.monthlyAmount(missingValue));

        // 已提足：monthlyAmount 为 null，eligible 也必须判为不合格
        AssetInfo full = asset("100000.00", "5000.00", 60);
        full.setAccumulatedDepreciation(new BigDecimal("95000.00"));
        assertFalse(AssetDepreciationCalculator.eligible(full, PERIOD_END));
    }

    private static AssetInfo asset(String original, String residual, int months)
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(1L);
        asset.setCompanyId(1L);
        asset.setAssetCode("AST-20261204-0001");
        asset.setAssetName("CNC 加工中心");
        asset.setAssetStatus("IN_USE");
        asset.setDepreciationMethod("STRAIGHT_LINE");
        asset.setOriginalValue(new BigDecimal(original));
        asset.setResidualValue(new BigDecimal(residual));
        asset.setAccumulatedDepreciation(BigDecimal.ZERO);
        asset.setUsefulLifeMonths(months);
        asset.setEnableDate(LocalDate.of(2026, 1, 1));
        return asset;
    }
}
