package com.bory.outsource.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import com.bory.outsource.domain.support.OutsideCostCalculator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 外协成本单测：移动平均、应耗量、模次增量。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsideCostCalculatorTest
{
    private static BigDecimal d(String v) { return new BigDecimal(v); }

    @Test
    @DisplayName("移动平均：加权后保留6位")
    void movingAverageWeighted()
    {
        assertEquals(0, OutsideCostCalculator.movingAverage(d("100"), d("10"), d("100"), d("20")).compareTo(d("15")));
    }

    @Test
    @DisplayName("空库存入库：单位成本直接取入库成本")
    void movingAverageFromEmpty()
    {
        assertEquals(0, OutsideCostCalculator.movingAverage(BigDecimal.ZERO, BigDecimal.ZERO, d("50"), d("8.5"))
                .compareTo(d("8.5")));
    }

    @Test
    @DisplayName("总数量为0：移动平均返回0，不抛除零")
    void movingAverageZeroTotal()
    {
        assertEquals(0, OutsideCostCalculator.movingAverage(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                d("9")).signum());
    }

    @Test
    @DisplayName("应耗量：(有效入库+报废)×单耗×(1+损耗率)，6位")
    void needConsume()
    {
        assertEquals(0, OutsideCostCalculator.needConsume(d("80"), d("20"), d("2"), d("0.05"))
                .compareTo(d("210.000000")));
    }

    @Test
    @DisplayName("模次增量：按穴数向上取整，零数量或零穴数为0")
    void shotsDelta()
    {
        assertEquals(3, OutsideCostCalculator.shotsDelta(d("95"), 32));
        assertEquals(0, OutsideCostCalculator.shotsDelta(BigDecimal.ZERO, 32));
        assertEquals(0, OutsideCostCalculator.shotsDelta(d("95"), 0));
    }

    @Test
    @DisplayName("模次增量重载：有效入库+报废合并后取整，报废量不漏计")
    void shotsDeltaWithScrap()
    {
        assertEquals(3, OutsideCostCalculator.shotsDelta(d("50"), d("30"), 32));
        assertEquals(0, OutsideCostCalculator.shotsDelta(BigDecimal.ZERO, BigDecimal.ZERO, 32));
        assertEquals(2, OutsideCostCalculator.shotsDelta(d("33"), d("0"), 32));
    }
}
