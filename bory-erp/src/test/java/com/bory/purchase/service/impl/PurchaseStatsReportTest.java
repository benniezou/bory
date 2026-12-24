package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.dto.PurchaseAmountTrendLine;
import com.bory.purchase.domain.dto.PurchaseAmountTrendReport;
import com.bory.purchase.domain.dto.PurchaseDeliveryOnTimeLine;
import com.bory.purchase.domain.dto.PurchaseDeliveryOnTimeReport;
import com.bory.purchase.domain.dto.PurchasePriceChangeLine;
import com.bory.purchase.domain.dto.PurchasePriceChangeReport;
import com.bory.purchase.mapper.PurchaseStatsMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * BORY-12-0149 采购统计首批三指标的聚合口径单测（mock Mapper，不连库）：
 * 金额趋势的空档补零/NULL 金额缺行单列、粒度白名单化传参、日期校验；
 * 交付及时率的分母构成（含超期部分到货/超期未到货）、分母为 0 返回 null、
 * 跨月归期、基准日裁剪；价格变化的窗口前基线、环比涨跌、无基线降级、
 * 等价调价不出行、跨币别不互比。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseStatsReportTest
{
    @Mock
    private PurchaseStatsMapper statsMapper;

    private PurchaseStatsReportServiceImpl newService()
    {
        return new PurchaseStatsReportServiceImpl(statsMapper);
    }

    private static Map<String, Object> row(Object... kv)
    {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2)
        {
            row.put((String) kv[i], kv[i + 1]);
        }
        return row;
    }

    // ---------- 金额趋势 ----------

    @Test
    void amountTrendFillsGapsAndSurfacesMissingAmountRows()
    {
        when(statsMapper.selectOrderAmountByPeriod(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), "%Y-%m", null))
                .thenReturn(List.of(
                        row("period", "2026-01", "orderAmount", new BigDecimal("1234.567"),
                                "orderCount", 10L, "missingAmountRows", new BigDecimal("2")),
                        // 窗口外脏行必须被忽略
                        row("period", "2026-05", "orderAmount", new BigDecimal("999"),
                                "orderCount", 1L, "missingAmountRows", 0)));
        when(statsMapper.selectReceiptAmountByPeriod(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), "%Y-%m", null))
                .thenReturn(List.of(
                        row("period", "2026-01", "receiptAmount", new BigDecimal("500.5"),
                                "receiptCount", 7L, "missingAmountRows", new BigDecimal("1"),
                                "missingRateRows", new BigDecimal("3"))));

        PurchaseAmountTrendReport report = newService()
                .amountTrend(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), null, null);

        assertEquals("MONTH", report.getGranularity());
        assertEquals(3, report.getRows().size());
        PurchaseAmountTrendLine jan = report.getRows().get(0);
        assertEquals("2026-01", jan.getPeriod());
        assertEquals(new BigDecimal("1234.57"), jan.getOrderAmount());
        assertEquals(new BigDecimal("500.50"), jan.getReceiptAmount());
        assertEquals(2L, jan.getOrderMissingAmountCount());
        assertEquals(1L, jan.getReceiptMissingAmountCount());
        assertEquals(3L, jan.getReceiptMissingRateCount());
        PurchaseAmountTrendLine feb = report.getRows().get(1);
        assertEquals(0, new BigDecimal("0.00").compareTo(feb.getOrderAmount()));
        assertEquals(0, new BigDecimal("0.00").compareTo(feb.getReceiptAmount()));
        assertEquals(new BigDecimal("1234.57"), report.getTotalOrderAmount());
        assertEquals(new BigDecimal("500.50"), report.getTotalReceiptAmount());
        assertEquals(2L, report.getOrderMissingAmountRows());
        assertEquals(1L, report.getReceiptMissingAmountRows());
        assertEquals(3L, report.getReceiptMissingRateRows());
        // 空数据也要有可读说明，且不得把缺金额谎报为真实趋势
        assertTrue(report.getNote().contains("不计入合计"));
    }

    @Test
    void amountTrendDayGranularityUsesDayFormat()
    {
        LocalDate begin = LocalDate.of(2026, 3, 1);
        LocalDate end = LocalDate.of(2026, 3, 3);
        when(statsMapper.selectOrderAmountByPeriod(begin, end, "%Y-%m-%d", 8L))
                .thenReturn(List.of(row("period", "2026-03-02", "orderAmount",
                        new BigDecimal("10.00"), "orderCount", 1L, "missingAmountRows", 0)));
        when(statsMapper.selectReceiptAmountByPeriod(begin, end, "%Y-%m-%d", 8L))
                .thenReturn(List.of());

        PurchaseAmountTrendReport report = newService().amountTrend(begin, end, "day", 8L);

        assertEquals(3, report.getRows().size());
        assertEquals("2026-03-01", report.getRows().get(0).getPeriod());
        assertEquals(new BigDecimal("10.00"), report.getRows().get(1).getOrderAmount());
        verify(statsMapper).selectOrderAmountByPeriod(eq(begin), eq(end), eq("%Y-%m-%d"), eq(8L));
    }

    @Test
    void amountTrendRejectsBadParams()
    {
        PurchaseStatsReportServiceImpl service = newService();
        assertThrows(ServiceException.class,
                () -> service.amountTrend(null, LocalDate.of(2026, 1, 31), "MONTH", null));
        assertThrows(ServiceException.class, () -> service.amountTrend(
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 1, 31), "MONTH", null));
        assertThrows(ServiceException.class, () -> service.amountTrend(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "WEEK", null));
        // DAY 粒度窗口上限
        assertThrows(ServiceException.class, () -> service.amountTrend(
                LocalDate.of(2025, 1, 1), LocalDate.of(2026, 3, 31), "DAY", null));
    }

    // ---------- 交付及时率 ----------

    @Test
    void deliveryOnTimeCountsPartialAndOverdueInDenominatorAndZeroDenominatorIsNull()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 3, 31);
        LocalDate asOf = end; // 窗口未涉及未来，基准日 = endDate
        when(statsMapper.selectDeliveryOnTimeByPeriod(begin, end, "%Y-%m", asOf, null))
                .thenReturn(List.of(
                        row("period", "2026-01",
                                "onTimeLines", new BigDecimal("3"),
                                "lateLines", new BigDecimal("1"),
                                "partialOpenLines", new BigDecimal("0"),
                                "overdueNoneLines", new BigDecimal("1"),
                                "unknownDoneLines", new BigDecimal("2"),
                                "notDueLines", new BigDecimal("0"),
                                "closedLines", new BigDecimal("1")),
                        // 跨月：3 月全部未到期 → 分母 0，比率必须为 null 而非 0%
                        row("period", "2026-03",
                                "onTimeLines", 0L,
                                "notDueLines", 4L)));

        PurchaseDeliveryOnTimeReport report = newService().deliveryOnTime(begin, end, "MONTH", null);

        assertEquals(asOf, report.getAsOfDate());
        assertEquals(3, report.getRows().size());
        PurchaseDeliveryOnTimeLine jan = report.getRows().get(0);
        assertEquals(5L, jan.getDueLines()); // 3 及时 + 1 迟交 + 0 部分 + 1 超期未收
        assertEquals(new BigDecimal("60.00"), jan.getOnTimeRate());
        assertEquals(2L, jan.getUnknownDoneLines());
        assertEquals(1L, jan.getClosedLines());
        PurchaseDeliveryOnTimeLine feb = report.getRows().get(1);
        assertEquals(0L, feb.getDueLines());
        assertNull(feb.getOnTimeRate());
        PurchaseDeliveryOnTimeLine mar = report.getRows().get(2);
        assertEquals(0L, mar.getDueLines());
        assertNull(mar.getOnTimeRate());
        assertEquals(4L, mar.getNotDueLines());
        assertEquals(5L, report.getTotalDueLines());
        assertEquals(3L, report.getTotalOnTimeLines());
        assertEquals(new BigDecimal("60.00"), report.getOverallOnTimeRate());
    }

    @Test
    void deliveryOnTimeClampsAsOfDateToTodayForFutureWindow()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.now().plusMonths(2);
        when(statsMapper.selectDeliveryOnTimeByPeriod(eq(begin), eq(end), eq("%Y-%m"),
                eq(LocalDate.now()), isNull())).thenReturn(List.of());

        PurchaseDeliveryOnTimeReport report = newService().deliveryOnTime(begin, end, null, null);

        assertEquals(LocalDate.now(), report.getAsOfDate());
        assertNull(report.getOverallOnTimeRate()); // 空数据分母为 0
        for (PurchaseDeliveryOnTimeLine line : report.getRows())
        {
            assertNull(line.getOnTimeRate());
        }
    }

    @Test
    void deliveryOnTimePartialOpenFlaggedLateNotUnknown()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        when(statsMapper.selectDeliveryOnTimeByPeriod(begin, end, "%Y-%m", end, null))
                .thenReturn(List.of(row("period", "2026-01",
                        "partialOpenLines", new BigDecimal("2"),
                        "overdueNoneLines", new BigDecimal("2"))));

        PurchaseDeliveryOnTimeReport report = newService().deliveryOnTime(begin, end, null, null);

        // 部分到货与超期未到货都计入分母、计为不及时 → 0%
        assertEquals(4L, report.getRows().get(0).getDueLines());
        assertEquals(new BigDecimal("0.00"), report.getRows().get(0).getOnTimeRate());
        assertEquals(new BigDecimal("0.00"), report.getOverallOnTimeRate());
    }

    // ---------- 价格变化 ----------

    private static Map<String, Object> priceEvent(long materialId, String currency, long supplierId,
            LocalDate effective, String price)
    {
        return row("materialId", materialId, "materialCode", "M" + materialId,
                "materialName", "物料" + materialId, "supplierId", supplierId,
                "supplierName", "供应商" + supplierId, "currency", currency,
                "priceType", "AGREEMENT", "effectiveDate",
                java.sql.Date.valueOf(effective), "price", new BigDecimal(price),
                "priceUnitQty", BigDecimal.ONE, "taxIncluded", 1);
    }

    @Test
    void priceChangeUsesBaselineBeforeWindowAndEmitsOnlyChangedMonths()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 3, 31);
        List<Map<String, Object>> events = new ArrayList<>();
        events.add(priceEvent(1L, "CNY", 9L, LocalDate.of(2025, 12, 10), "100"));
        events.add(priceEvent(1L, "CNY", 9L, LocalDate.of(2026, 2, 5), "110"));

        when(statsMapper.selectPriceEvents(end, null, null)).thenReturn(events);
        PurchasePriceChangeReport report = newService().priceChange(begin, end, null, null);

        // 1 月无调价不出行；2 月环比 +10.00%；3 月持平不出行
        assertEquals(1, report.getRows().size());
        PurchasePriceChangeLine line = report.getRows().get(0);
        assertEquals("2026-02", line.getPeriod());
        assertEquals(0, new BigDecimal("100.000000").compareTo(line.getPreviousPrice()));
        assertEquals(0, new BigDecimal("110.000000").compareTo(line.getCurrentPrice()));
        assertEquals(0, new BigDecimal("10.000000").compareTo(line.getChangeAmount()));
        assertEquals(new BigDecimal("10.00"), line.getChangeRate());
    }

    @Test
    void priceChangeWithoutBaselineDowngradesRateAndSkipsEqualRepublish()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 2, 28);
        List<Map<String, Object>> events = new ArrayList<>();
        // 1 月基线 50，同月两次等价再发布：月末时点价未变，视为未调价，不出行
        events.add(priceEvent(2L, "CNY", 9L, LocalDate.of(2025, 12, 15), "50"));
        events.add(priceEvent(2L, "CNY", 9L, LocalDate.of(2026, 1, 5), "50"));
        events.add(priceEvent(2L, "CNY", 9L, LocalDate.of(2026, 1, 20), "50"));
        // 新序列首次出现在窗口内（2 月）：previous 与比率降级为 null
        events.add(priceEvent(3L, "USD", 9L, LocalDate.of(2026, 2, 1), "20"));

        when(statsMapper.selectPriceEvents(end, null, null)).thenReturn(events);
        PurchasePriceChangeReport report = newService().priceChange(begin, end, null, null);

        assertEquals(1, report.getRows().size());
        PurchasePriceChangeLine line = report.getRows().get(0);
        assertEquals("2026-02", line.getPeriod());
        assertEquals("USD", line.getCurrency());
        assertNull(line.getPreviousPrice());
        assertNull(line.getChangeRate());
        assertNull(line.getChangeAmount());
        assertEquals(0, new BigDecimal("20.000000").compareTo(line.getCurrentPrice()));
    }

    @Test
    void priceChangeSeriesNeverCrossComparesCurrencies()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        List<Map<String, Object>> events = new ArrayList<>();
        events.add(priceEvent(4L, "CNY", 9L, LocalDate.of(2026, 1, 10), "100"));
        events.add(priceEvent(4L, "USD", 9L, LocalDate.of(2026, 1, 12), "15"));

        when(statsMapper.selectPriceEvents(end, null, null)).thenReturn(events);
        PurchasePriceChangeReport report = newService().priceChange(begin, end, null, null);

        // 两条独立序列，各自无基线 → 均不互相比较
        assertEquals(2, report.getRows().size());
        assertNull(report.getRows().get(0).getPreviousPrice());
        assertNull(report.getRows().get(1).getPreviousPrice());
    }

    @Test
    void priceChangeRejectsBadWindow()
    {
        PurchaseStatsReportServiceImpl service = newService();
        assertThrows(ServiceException.class,
                () -> service.priceChange(null, LocalDate.of(2026, 1, 31), null, null));
        assertThrows(ServiceException.class, () -> service.priceChange(
                LocalDate.of(2026, 1, 1), LocalDate.of(2025, 1, 1), null, null));
        assertThrows(ServiceException.class, () -> service.priceChange(
                LocalDate.of(2015, 1, 1), LocalDate.of(2026, 3, 31), null, " M01 "));
        verify(statsMapper, org.mockito.Mockito.never())
                .selectPriceEvents(any(), any(), any());
    }
}
