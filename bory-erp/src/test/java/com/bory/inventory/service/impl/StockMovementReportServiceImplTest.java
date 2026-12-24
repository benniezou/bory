package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.dto.StockMovementLine;
import com.bory.inventory.domain.dto.StockMovementReport;
import com.bory.inventory.mapper.InventoryMovementMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 收发存报表：期初净额 + 窗口内收/发 = 结存，按物料合并、排序、过滤全零行，
 * 并校验日期参数与过滤条件的传递口径（结束日取次日零点开区间）。
 */
@ExtendWith(MockitoExtension.class)
class StockMovementReportServiceImplTest
{
    private static final LocalDate BEGIN = LocalDate.of(2026, 12, 1);

    private static final LocalDate END = LocalDate.of(2026, 12, 10);

    private static final LocalDateTime BEGIN_TIME = LocalDateTime.of(2026, 12, 1, 0, 0);

    private static final LocalDateTime END_TIME = LocalDateTime.of(2026, 12, 11, 0, 0);

    @Mock
    private InventoryMovementMapper movementMapper;

    @InjectMocks
    private StockMovementReportServiceImpl service;

    @Test
    void mergesOpeningAndPeriodByMaterialAndComputesClosing()
    {
        when(movementMapper.selectOpeningByMaterial(BEGIN_TIME, null, null)).thenReturn(List.of(
                row("materialId", 1L, "materialCode", "M-1", "materialName", "螺栓",
                        "openingQty", new BigDecimal("100.000000"),
                        "openingAmount", new BigDecimal("500.00"))));
        when(movementMapper.selectPeriodMovement(BEGIN_TIME, END_TIME, null, null)).thenReturn(List.of(
                row("materialId", 1L, "materialCode", "M-1", "materialName", "螺栓",
                        "inQty", new BigDecimal("30.000000"), "inAmount", new BigDecimal("150.00"),
                        "outQty", new BigDecimal("10.000000"), "outAmount", new BigDecimal("50.00"))));

        StockMovementReport report = service.stockMovement(BEGIN, END, null, null);

        assertEquals(BEGIN, report.getBeginDate());
        assertEquals(END, report.getEndDate());
        assertEquals(1, report.getRows().size());
        StockMovementLine line = report.getRows().get(0);
        assertEquals(1L, line.getMaterialId());
        assertEquals("M-1", line.getMaterialCode());
        assertEquals("螺栓", line.getMaterialName());
        assertEquals(new BigDecimal("100.000000"), line.getOpeningQty());
        assertEquals(new BigDecimal("500.00"), line.getOpeningAmount());
        assertEquals(new BigDecimal("30.000000"), line.getInQty());
        assertEquals(new BigDecimal("150.00"), line.getInAmount());
        assertEquals(new BigDecimal("10.000000"), line.getOutQty());
        assertEquals(new BigDecimal("50.00"), line.getOutAmount());
        assertEquals(new BigDecimal("120.000000"), line.getClosingQty());
        assertEquals(new BigDecimal("600.00"), line.getClosingAmount());
        assertEquals(new BigDecimal("120.000000"), report.getTotalClosingQty());
        assertEquals(new BigDecimal("600.00"), report.getTotalClosingAmount());
        assertEquals(new BigDecimal("100.000000"), report.getTotalOpeningQty());
        assertEquals(new BigDecimal("30.000000"), report.getTotalInQty());
        assertEquals(new BigDecimal("10.000000"), report.getTotalOutQty());
    }

    @Test
    void keepsSingleSidedMaterialsSortsByCodeAndSumsTotals()
    {
        when(movementMapper.selectOpeningByMaterial(BEGIN_TIME, null, null)).thenReturn(List.of(
                row("materialId", 2L, "materialCode", "B-2", "materialName", "垫片",
                        "openingQty", 5, "openingAmount", new BigDecimal("10.00")),
                row("materialId", 1L, "materialCode", "A-1", "materialName", "弹簧",
                        "openingQty", 2, "openingAmount", new BigDecimal("4.00"))));
        when(movementMapper.selectPeriodMovement(BEGIN_TIME, END_TIME, null, null)).thenReturn(List.of(
                row("materialId", 3L, "materialCode", "C-3", "materialName", "螺母",
                        "inQty", new BigDecimal("7.000000"), "inAmount", new BigDecimal("21.00"),
                        "outQty", 0, "outAmount", 0)));

        StockMovementReport report = service.stockMovement(BEGIN, END, null, null);

        List<String> codes = new ArrayList<>();
        for (StockMovementLine line : report.getRows())
        {
            codes.add(line.getMaterialCode());
        }
        assertEquals(List.of("A-1", "B-2", "C-3"), codes);
        assertEquals(new BigDecimal("0.000000"), report.getRows().get(0).getInQty());
        assertEquals(new BigDecimal("2.000000"), report.getRows().get(0).getClosingQty());
        assertEquals(new BigDecimal("5.000000"), report.getRows().get(1).getClosingQty());
        assertEquals(new BigDecimal("0.000000"), report.getRows().get(2).getOpeningQty());
        assertEquals(new BigDecimal("7.000000"), report.getRows().get(2).getInQty());
        assertEquals(new BigDecimal("7.000000"), report.getRows().get(2).getClosingQty());
        assertEquals(new BigDecimal("14.000000"), report.getTotalClosingQty());
        assertEquals(new BigDecimal("35.00"), report.getTotalClosingAmount());
        assertEquals(new BigDecimal("21.00"), report.getTotalInAmount());
    }

    @Test
    void dropsMaterialsWithAllSixColumnsZero()
    {
        when(movementMapper.selectOpeningByMaterial(BEGIN_TIME, null, null)).thenReturn(List.of(
                row("materialId", 4L, "materialCode", "Z-9", "materialName", "呆滞品")));
        when(movementMapper.selectPeriodMovement(BEGIN_TIME, END_TIME, null, null)).thenReturn(List.of());

        StockMovementReport report = service.stockMovement(BEGIN, END, null, null);

        assertTrue(report.getRows().isEmpty());
        assertEquals(new BigDecimal("0.000000"), report.getTotalClosingQty());
        assertEquals(new BigDecimal("0.00"), report.getTotalClosingAmount());
    }

    @Test
    void rejectsMissingOrReversedDates()
    {
        ServiceException missingBegin = assertThrows(ServiceException.class,
                () -> service.stockMovement(null, END, null, null));
        assertEquals("收发存报表起止日期不能为空", missingBegin.getMessage());
        ServiceException missingEnd = assertThrows(ServiceException.class,
                () -> service.stockMovement(BEGIN, null, null, null));
        assertEquals("收发存报表起止日期不能为空", missingEnd.getMessage());
        ServiceException reversed = assertThrows(ServiceException.class,
                () -> service.stockMovement(END, BEGIN, null, null));
        assertEquals("起始日期不能晚于结束日期", reversed.getMessage());
        verifyNoInteractions(movementMapper);
    }

    @Test
    void trimsMaterialCodeAndUsesExclusiveEndOfNextDay()
    {
        when(movementMapper.selectOpeningByMaterial(BEGIN_TIME, 9L, "M-1")).thenReturn(List.of());
        when(movementMapper.selectPeriodMovement(BEGIN_TIME, END_TIME, 9L, "M-1")).thenReturn(List.of(
                row("materialId", 1L, "materialCode", "M-1", "materialName", "螺栓",
                        "inQty", new BigDecimal("1.000000"), "inAmount", new BigDecimal("2.00"),
                        "outQty", 0, "outAmount", 0)));

        StockMovementReport report = service.stockMovement(BEGIN, END, 9L, "  M-1  ");

        assertEquals("M-1", report.getMaterialCode());
        assertEquals(9L, report.getWarehouseSiteId());
        assertEquals(1, report.getRows().size());

        LocalDate single = LocalDate.of(2027, 1, 1);
        when(movementMapper.selectOpeningByMaterial(LocalDateTime.of(2027, 1, 1, 0, 0), null, null))
                .thenReturn(List.of());
        when(movementMapper.selectPeriodMovement(LocalDateTime.of(2027, 1, 1, 0, 0),
                LocalDateTime.of(2027, 1, 2, 0, 0), null, null)).thenReturn(List.of());

        StockMovementReport blank = service.stockMovement(single, single, null, "   ");

        assertNull(blank.getMaterialCode());
        assertTrue(blank.getRows().isEmpty());
    }

    private static Map<String, Object> row(Object... keyValues)
    {
        Map<String, Object> row = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2)
        {
            row.put((String) keyValues[i], keyValues[i + 1]);
        }
        return row;
    }
}
