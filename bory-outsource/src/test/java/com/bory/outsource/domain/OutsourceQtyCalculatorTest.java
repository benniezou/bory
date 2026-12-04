package com.bory.outsource.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.support.OutsourceQtyCalculator;
import com.bory.outsource.domain.vo.OutsourceQtySplit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 委外质检数量派生单测：有效入库 / 冻结 / 判废三分解与守恒校验。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceQtyCalculatorTest
{
    private static BigDecimal d(String v) { return new BigDecimal(v); }

    @Test
    @DisplayName("全合格：有效入库=报检量，冻结与判废为0")
    void allPass()
    {
        OutsourceQtySplit split = OutsourceQtyCalculator.split(d("100"), d("100"), d("0"), null);
        assertEquals(0, split.getEffectiveStockQty().compareTo(d("100")));
        assertEquals(0, split.getHoldQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, split.getScrapQty().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("让步接收：不良量进入有效入库，冻结为0")
    void concession()
    {
        OutsourceQtySplit split = OutsourceQtyCalculator.split(d("100"), d("80"), d("20"), "CONCESSION");
        assertEquals(0, split.getEffectiveStockQty().compareTo(d("100")));
        assertEquals(0, split.getHoldQty().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("判废：不良量进入报废，有效入库只含合格量")
    void scrap()
    {
        OutsourceQtySplit split = OutsourceQtyCalculator.split(d("100"), d("80"), d("20"), "SCRAP");
        assertEquals(0, split.getEffectiveStockQty().compareTo(d("80")));
        assertEquals(0, split.getScrapQty().compareTo(d("20")));
        assertEquals(0, split.getHoldQty().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("返修：不良量冻结，等待返修后重新收货")
    void rework()
    {
        OutsourceQtySplit split = OutsourceQtyCalculator.split(d("100"), d("80"), d("20"), "REWORK");
        assertEquals(0, split.getEffectiveStockQty().compareTo(d("80")));
        assertEquals(0, split.getHoldQty().compareTo(d("20")));
    }

    @Test
    @DisplayName("数量不守恒、判废但无不良、非法处置方式、负数量、不良无处置都拒绝")
    void invalidCombinations()
    {
        assertThrows(ServiceException.class, () -> OutsourceQtyCalculator.split(d("100"), d("80"), d("10"), null));
        assertThrows(ServiceException.class, () -> OutsourceQtyCalculator.split(d("100"), d("100"), d("0"), "SCRAP"));
        assertThrows(ServiceException.class, () -> OutsourceQtyCalculator.split(d("100"), d("80"), d("20"), "CONCESSION_SCRAP"));
        // 报检=0 时出口守恒恒成立，唯一失败原因只能是 qualified<0
        assertThrows(ServiceException.class,
                () -> OutsourceQtyCalculator.split(BigDecimal.ZERO, d("-10"), d("10"), "SCRAP"));
        assertThrows(ServiceException.class, () -> OutsourceQtyCalculator.split(d("100"), d("80"), d("20"), null));
    }
}
