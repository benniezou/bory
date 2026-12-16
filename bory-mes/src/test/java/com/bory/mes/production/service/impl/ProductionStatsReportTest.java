package com.bory.mes.production.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.dto.MaterialConsumptionLine;
import com.bory.mes.production.domain.dto.MaterialConsumptionReport;
import com.bory.mes.production.domain.dto.ProductionExecutionLine;
import com.bory.mes.production.domain.dto.ProductionExecutionReport;
import com.bory.mes.production.domain.dto.ProductionQualityLine;
import com.bory.mes.production.domain.dto.ProductionQualityReport;
import com.bory.mes.production.mapper.ProductionStatsMapper;
import com.bory.mes.production.service.impl.ProductionStatsReportServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * BORY-12-0182 生产统计首批三指标的聚合口径单测（mock Mapper，不连库）：
 * 质量报表的分母 0 返 null、0082 差异工单归期与车间单列、孤儿报工/车间未维护暴露；
 * 执行达成率的作废/未下达/无计划量剔除、NULL 归期单列、按期/迟交/无完工时间分桶；
 * 物料消耗的应耗/差额/消耗率、孤儿行与无明细工单单列；
 * 参数校验（粒度白名单、窗口上限、日期顺序）与 XML 软删口径守卫。
 */
@ExtendWith(MockitoExtension.class)
class ProductionStatsReportTest
{
    @Mock
    private ProductionStatsMapper statsMapper;

    private ProductionStatsReportServiceImpl newService()
    {
        return new ProductionStatsReportServiceImpl(statsMapper);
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

    private static final LocalDate Q1_BEGIN = LocalDate.of(2026, 1, 1);

    private static final LocalDate Q1_END = LocalDate.of(2026, 3, 31);

    // ---------- 质量（完工合格率 / 报废率） ----------

    @Test
    void qualityZeroDenominatorReturnsNullRateNotZero()
    {
        when(statsMapper.selectQualityByPeriod(Q1_BEGIN, Q1_END.plusDays(1), "%Y-%m", null))
                .thenReturn(List.of(row("period", "2026-01",
                        "reportRows", 10L,
                        "qualifiedQty", new BigDecimal("100.0000"),
                        "scrapQty", new BigDecimal("25"),
                        "workHours", new BigDecimal("8.00"),
                        "nullQualifiedRows", 0, "nullScrapRows", 0,
                        "orphanReportRows", 0, "unknownWorkshopRows", 0)));
        when(statsMapper.selectQualityByWorkshop(Q1_BEGIN, Q1_END.plusDays(1), null))
                .thenReturn(List.of());
        when(statsMapper.selectCompletedDiffOrders(Q1_BEGIN, Q1_END.plusDays(1), null))
                .thenReturn(List.of());

        ProductionQualityReport report = newService().qualityStats(Q1_BEGIN, Q1_END, null, null);

        assertEquals("MONTH", report.getGranularity());
        assertEquals(3, report.getRows().size());
        ProductionQualityLine jan = report.getRows().get(0);
        assertEquals(new BigDecimal("80.00"), jan.getQualifiedRate());
        assertEquals(new BigDecimal("20.00"), jan.getScrapRate());
        // 空档期间分母 0：null 而非 0%，不得把无报工谎报成全报废/全合格
        assertNull(report.getRows().get(1).getQualifiedRate());
        assertNull(report.getRows().get(1).getScrapRate());
        assertEquals(new BigDecimal("80.00"), report.getOverallQualifiedRate());
        assertEquals(0, new BigDecimal("125.0000").compareTo(jan.getReportedTotalQty()));
        assertTrue(report.getNote().contains("null"));
    }

    @Test
    void qualityExposesCompletedVsReportedDiffOrders()
    {
        when(statsMapper.selectQualityByPeriod(Q1_BEGIN, Q1_END.plusDays(1), "%Y-%m", null))
                .thenReturn(List.of());
        when(statsMapper.selectQualityByWorkshop(Q1_BEGIN, Q1_END.plusDays(1), null))
                .thenReturn(List.of(
                        row("workshopSiteId", 7L, "workshopSiteCode", "WS-A",
                                "workshopSiteName", "装配车间", "reportRows", 5L,
                                "qualifiedQty", new BigDecimal("50"), "scrapQty", BigDecimal.ZERO,
                                "workHours", new BigDecimal("2"), "orphanReportRows", 0L,
                                "diffReportRows", 0L),
                        // 车间未维护（NULL）桶必须保留成行，不并入具名车间
                        row("workshopSiteId", null, "workshopSiteCode", "",
                                "workshopSiteName", "", "reportRows", 4L,
                                "qualifiedQty", new BigDecimal("40"), "scrapQty", BigDecimal.ZERO,
                                "workHours", new BigDecimal("1"), "orphanReportRows", 4L,
                                "diffReportRows", 1L)));
        List<Map<String, Object>> diffs = List.of(
                row("moNo", "MO-A", "workshopSiteId", 7L,
                        "completedQty", new BigDecimal("10"),
                        "reportedQualifiedQty", new BigDecimal("11"),
                        "lastReportTime", java.sql.Timestamp.valueOf("2026-01-05 10:00:00"),
                        "actualEndTime", null),
                // 无报工但有实际完工时间 → 按完工时间归期（台账 0082 中“完工无报工”形态）
                row("moNo", "MO-B", "workshopSiteId", null,
                        "completedQty", new BigDecimal("5"),
                        "reportedQualifiedQty", new BigDecimal("3"),
                        "lastReportTime", null,
                        "actualEndTime", java.sql.Timestamp.valueOf("2026-02-01 08:00:00")),
                // 两种时间皆空 → 无法归期，单列 unattributed，不静默丢
                row("moNo", "MO-C", "workshopSiteId", 7L,
                        "completedQty", BigDecimal.ONE, "reportedQualifiedQty", BigDecimal.ZERO,
                        "lastReportTime", null, "actualEndTime", null));
        when(statsMapper.selectCompletedDiffOrders(Q1_BEGIN, Q1_END.plusDays(1), null))
                .thenReturn(diffs);

        ProductionQualityReport report = newService().qualityStats(Q1_BEGIN, Q1_END, "MONTH", null);

        ProductionQualityLine jan = report.getRows().get(0);
        assertEquals(1L, jan.getCompletedDiffOrders());
        assertEquals(0, new BigDecimal("1.0000").compareTo(jan.getCompletedDiffQty()));
        assertEquals("MO-A", jan.getCompletedDiffMoNos());
        ProductionQualityLine feb = report.getRows().get(1);
        assertEquals(1L, feb.getCompletedDiffOrders());
        assertEquals(0, new BigDecimal("2.0000").compareTo(feb.getCompletedDiffQty()));
        assertEquals(3L, report.getTotalCompletedDiffOrders());
        assertEquals(1L, report.getUnattributedDiffOrders());

        // 车间维度：具名车间承接 2 单差异（MO-A/MO-C），NULL 桶承接 MO-B
        ProductionQualityLine wsA = report.getWorkshopRows().get(0);
        assertEquals(2L, wsA.getCompletedDiffOrders());
        assertEquals(new BigDecimal("100.00"), wsA.getQualifiedRate());
        ProductionQualityLine unknown = report.getWorkshopRows().get(1);
        assertNull(unknown.getWorkshopSiteId());
        assertEquals(1L, unknown.getCompletedDiffOrders());
        assertEquals(4L, unknown.getOrphanReportRows());
    }

    @Test
    void qualityDayGranularityUsesWhitelistedFormatAndSurfacesDataGaps()
    {
        LocalDate begin = LocalDate.of(2026, 3, 1);
        LocalDate end = LocalDate.of(2026, 3, 2);
        when(statsMapper.selectQualityByPeriod(eq(begin), eq(end.plusDays(1)), eq("%Y-%m-%d"), eq(8L)))
                .thenReturn(List.of(row("period", "2026-03-01",
                        "reportRows", 3L,
                        "qualifiedQty", new BigDecimal("60"), "scrapQty", new BigDecimal("40"),
                        "workHours", new BigDecimal("3.5"),
                        "nullQualifiedRows", 1L, "nullScrapRows", 2L,
                        "orphanReportRows", 1L, "unknownWorkshopRows", 3L)));
        when(statsMapper.selectQualityByWorkshop(begin, end.plusDays(1), 8L))
                .thenReturn(List.of());
        when(statsMapper.selectCompletedDiffOrders(begin, end.plusDays(1), 8L))
                .thenReturn(List.of());

        ProductionQualityReport report = newService().qualityStats(begin, end, "day", 8L);

        assertEquals("DAY", report.getGranularity());
        assertEquals(2, report.getRows().size());
        ProductionQualityLine d1 = report.getRows().get(0);
        assertEquals(new BigDecimal("60.00"), d1.getQualifiedRate());
        assertEquals(new BigDecimal("40.00"), d1.getScrapRate());
        assertEquals(1L, d1.getNullQualifiedRows());
        assertEquals(2L, d1.getNullScrapRows());
        assertEquals(1L, d1.getOrphanReportRows());
        assertEquals(3L, d1.getUnknownWorkshopRows());
        assertNull(report.getRows().get(1).getQualifiedRate());
    }

    @Test
    void qualityRejectsBadParams()
    {
        ProductionStatsReportServiceImpl service = newService();
        assertThrows(ServiceException.class,
                () -> service.qualityStats(null, Q1_END, "MONTH", null));
        assertThrows(ServiceException.class,
                () -> service.qualityStats(Q1_BEGIN, Q1_BEGIN.minusDays(1), "MONTH", null));
        assertThrows(ServiceException.class,
                () -> service.qualityStats(Q1_BEGIN, Q1_END, "WEEK", null));
        // DAY 粒度窗口上限
        assertThrows(ServiceException.class, () -> service.qualityStats(
                LocalDate.of(2025, 1, 1), LocalDate.of(2026, 3, 31), "DAY", null));
        // MONTH 粒度窗口上限
        assertThrows(ServiceException.class, () -> service.qualityStats(
                LocalDate.of(2015, 1, 1), Q1_END, "MONTH", null));
        verify(statsMapper, never()).selectQualityByPeriod(any(), any(), any(), any());
    }

    // ---------- 工单执行达成率 ----------

    @Test
    void executionExcludesCancelledDraftZeroPlanFromDenominator()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        when(statsMapper.selectExecutionByPeriod(begin, end.plusDays(1), "%Y-%m", null))
                .thenReturn(List.of(row("period", "2026-01",
                        "cancelledOrders", 3L, "draftOrders", 1L, "zeroPlanOrders", 2L,
                        "completedOrders", 4L, "onTimeCompletedOrders", 2L,
                        "lateCompletedOrders", 1L, "completedNoEndOrders", 1L,
                        "partialCompletedOrders", 1L, "inWorkOrders", 2L, "otherStatusOrders", 0L,
                        "planQty", new BigDecimal("200"), "completedQty", new BigDecimal("120"))));

        ProductionExecutionReport report = newService().executionAttainment(begin, end, null, null);

        ProductionExecutionLine jan = report.getRows().get(0);
        // 分母 = 4 完工 + 1 部分 + 2 在途 + 0 其他 = 7（作废 3、未下达 1、无计划量 2 全部剔除）
        assertEquals(7L, jan.getDenominatorOrders());
        assertEquals(3L, jan.getCancelledOrders());
        assertEquals(1L, jan.getDraftOrders());
        assertEquals(2L, jan.getZeroPlanOrders());
        assertEquals(0, new BigDecimal("57.14").compareTo(jan.getOrderAchievementRate()));
        assertEquals(0, new BigDecimal("60.00").compareTo(jan.getQtyAchievementRate()));
        assertEquals(2L, jan.getOnTimeCompletedOrders());
        assertEquals(1L, jan.getLateCompletedOrders());
        assertEquals(1L, jan.getCompletedNoEndOrders());
        assertEquals(new BigDecimal("57.14"), report.getOverallOrderAchievementRate());
        assertEquals(new BigDecimal("60.00"), report.getOverallQtyAchievementRate());
    }

    @Test
    void executionZeroDenominatorYieldsNullRatesAndNullPeriodGoesUnattributed()
    {
        LocalDate begin = LocalDate.of(2026, 2, 1);
        LocalDate end = LocalDate.of(2026, 4, 30);
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(row("period", null,
                "cancelledOrders", 5L, "draftOrders", 0L, "zeroPlanOrders", 0L,
                "completedOrders", 1L, "partialCompletedOrders", 1L,
                "inWorkOrders", 2L, "otherStatusOrders", 0L,
                "planQty", new BigDecimal("30"), "completedQty", new BigDecimal("10")));
        // 3 月：全部作废/未下达 → 分母 0，达成率必须 null 而非 0%
        rows.add(row("period", "2026-03",
                "cancelledOrders", 4L, "draftOrders", 2L,
                "completedOrders", 0L, "partialCompletedOrders", 0L,
                "inWorkOrders", 0L, "otherStatusOrders", 0L,
                "planQty", BigDecimal.ZERO, "completedQty", BigDecimal.ZERO));
        when(statsMapper.selectExecutionByPeriod(begin, end.plusDays(1), "%Y-%m", 9L))
                .thenReturn(rows);

        ProductionExecutionReport report = newService().executionAttainment(begin, end, "MONTH", 9L);

        assertEquals(3, report.getRows().size());
        ProductionExecutionLine mar = report.getRows().get(1);
        assertEquals(0L, mar.getDenominatorOrders());
        assertNull(mar.getOrderAchievementRate());
        assertNull(mar.getQtyAchievementRate());
        // plan_end_date 为 NULL 行：可考核 4 单入 unattributed，5 张作废另列
        assertEquals(4L, report.getUnattributedOrders());
        assertEquals(5L, report.getUnattributedCancelledOrders());
        assertEquals(0L, report.getTotalDenominatorOrders());
        assertNull(report.getOverallOrderAchievementRate());
        assertNull(report.getOverallQtyAchievementRate());
    }

    @Test
    void executionRejectsBadParams()
    {
        ProductionStatsReportServiceImpl service = newService();
        assertThrows(ServiceException.class, () -> service.executionAttainment(
                null, LocalDate.of(2026, 1, 31), null, null));
        assertThrows(ServiceException.class, () -> service.executionAttainment(
                LocalDate.of(2026, 1, 1), LocalDate.of(2025, 12, 31), "MONTH", null));
        assertThrows(ServiceException.class, () -> service.executionAttainment(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "QUARTER", null));
        verify(statsMapper, never()).selectExecutionByPeriod(any(), any(), any(), any());
    }

    // ---------- 物料消耗 ----------

    @Test
    void materialConsumptionComputesExpectedVarianceAndRate()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 6, 30);
        when(statsMapper.selectMaterialConsumption(begin, end.plusDays(1), null))
                .thenReturn(List.of(
                        row("materialId", 101L, "materialCode", "A001", "materialName", "螺钉",
                                "baseUom", "件", "lineCount", 4L,
                                "requiredQty", new BigDecimal("100"),
                                "returnedQty", new BigDecimal("10"),
                                "issuedQty", new BigDecimal("120"), "orderCount", 3L),
                        // 应耗 0：消耗率 null 而非 0%（未领未发不能谎报消耗表现）
                        row("materialId", 102L, "materialCode", "A002", "materialName", "垫片",
                                "baseUom", "件", "lineCount", 1L,
                                "requiredQty", new BigDecimal("10"),
                                "returnedQty", new BigDecimal("10"),
                                "issuedQty", BigDecimal.ZERO, "orderCount", 1L)));
        when(statsMapper.selectMaterialShortage(begin, end.plusDays(1), null))
                .thenReturn(List.of(row("materialId", 103L, "materialCode", "B001",
                        "materialName", "钢板", "baseUom", null, "shortageOrderCount", 2L,
                        "shortageQty", new BigDecimal("88"))));

        MaterialConsumptionReport report = newService().materialConsumption(begin, end, null);

        MaterialConsumptionLine first = report.getRows().get(0);
        assertEquals(0, new BigDecimal("90.0000").compareTo(first.getExpectedQty()));
        assertEquals(0, new BigDecimal("30.0000").compareTo(first.getVarianceQty()));
        assertEquals(0, new BigDecimal("133.33").compareTo(first.getConsumptionRate()));
        MaterialConsumptionLine second = report.getRows().get(1);
        assertNull(second.getConsumptionRate());
        assertEquals(0, new BigDecimal("133.33").compareTo(report.getOverallConsumptionRate()));
        assertEquals(5L, report.getTotalLineCount());
        assertEquals(1, report.getShortageRows().size());
        assertEquals(0, new BigDecimal("88.0000")
                .compareTo(report.getShortageRows().get(0).getShortageQty()));
    }

    @Test
    void materialConsumptionSurfacesOrphanAndNoMaterialOrders()
    {
        LocalDate begin = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 3, 31);
        when(statsMapper.selectMaterialConsumption(begin, end.plusDays(1), null))
                .thenReturn(List.of());
        when(statsMapper.selectOrphanMaterialRows()).thenReturn(List.of(
                row("orphanRows", 6L, "orphanRequiredQty", new BigDecimal("66.6"))));
        when(statsMapper.selectMaterialShortage(begin, end.plusDays(1), null))
                .thenReturn(List.of());
        when(statsMapper.selectOrderWithoutMaterialCount(begin, end.plusDays(1), null))
                .thenReturn(4L);
        when(statsMapper.countConsumptionOrders(begin, end.plusDays(1), null)).thenReturn(0L);

        MaterialConsumptionReport report = newService().materialConsumption(begin, end, null);

        // 孤儿行单列计数并带出需求量，不并入合计、不静默丢
        assertEquals(6L, report.getUnmatchedLineCount());
        assertEquals(0, new BigDecimal("66.6000").compareTo(report.getUnmatchedRequiredQty()));
        assertEquals(0, new BigDecimal("0.0000").compareTo(report.getTotalRequiredQty()));
        assertEquals(4L, report.getOrderWithoutMaterialCount());
        assertTrue(report.getNote().contains("不静默丢"));
    }

    @Test
    void materialConsumptionRejectsBadWindow()
    {
        ProductionStatsReportServiceImpl service = newService();
        assertThrows(ServiceException.class, () -> service.materialConsumption(
                null, LocalDate.of(2026, 3, 31), null));
        assertThrows(ServiceException.class, () -> service.materialConsumption(
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 3, 31), null));
        assertThrows(ServiceException.class, () -> service.materialConsumption(
                LocalDate.of(2025, 1, 1), LocalDate.of(2026, 3, 31), null));
        verify(statsMapper, never()).selectMaterialConsumption(any(), any(), any());
    }

    // ---------- XML 守卫：mapper-locations 扫描路径 + 软删口径 ----------

    @Test
    void statsMapperXmlIsOnClasspathAndFiltersSoftDelete()
    {
        // application.yml mapper-locations: classpath*:mapper/**/*Mapper.xml
        try (InputStream in = ProductionStatsReportTest.class.getClassLoader()
                .getResourceAsStream("mapper/production/ProductionStatsMapper.xml"))
        {
            assertNotNull(in, "ProductionStatsMapper.xml 必须落在 classpath:mapper/**/ 下被扫描");
            String xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(xml.contains("namespace=\"com.bory.mes.production.mapper.ProductionStatsMapper\""));
            // 每条 select 语句必须带软删过滤，口径与 ProductionOrderMapper.xml 一致
            String[] statements = xml.split("<select ");
            int count = 0;
            for (int i = 1; i < statements.length; i++)
            {
                String body = statements[i].substring(0, statements[i].indexOf("</select>"));
                assertTrue(body.contains("del_flag = '0'"),
                        "语句未过滤软删 del_flag: " + body.substring(0, Math.min(60, body.length())));
                count++;
            }
            assertEquals(9, count, "9 条只读聚合 select 全部就位");
        }
        catch (Exception e)
        {
            throw new AssertionError("读取 ProductionStatsMapper.xml 失败", e);
        }
    }
}
