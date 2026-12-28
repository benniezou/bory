package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.mapper.InventoryReconcileMapper;
import com.bory.inventory.service.ReconcileAlertNotifier;

@ExtendWith(MockitoExtension.class)
class InventoryReconcileServiceTest
{
    @Mock
    private InventoryReconcileMapper reconcileMapper;

    @Mock
    private ReconcileAlertNotifier alertNotifier;

    private InventoryReconcileServiceImpl service;

    private Instant start;

    private Instant end;

    @BeforeEach
    void setUp()
    {
        service = new InventoryReconcileServiceImpl(reconcileMapper, alertNotifier);
        start = Instant.parse("2026-12-26T00:00:00Z");
        end = Instant.parse("2026-12-27T00:00:00Z");
    }

    @Test
    void reconcileWindow_whenOneWarehouseFails_shouldIsolateErrorAndContinueOthers()
    {
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(101L, 102L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(101L, start, end))
                .thenThrow(new RuntimeException("SQL 连接超时"));
        ReconcileDiffItem diff102 = new ReconcileDiffItem(
                "BALANCE_MISMATCH",
                null,
                null,
                5001L,
                102L,
                new BigDecimal("10.0000"),
                new BigDecimal("8.0000"),
                new BigDecimal("-2.0000"),
                "仓库余额与台账净额不一致");
        when(reconcileMapper.findBalanceDiffsByWarehouse(102L, start, end))
                .thenReturn(List.of(diff102));
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(102L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(102L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(List.of());

        ReconcileReport report = service.reconcileWindow(start, end);

        assertEquals(2, report.totalWarehouses());
        assertEquals(1, report.succeededWarehouses());
        assertEquals(1, report.totalDiffCount());
        assertFalse(report.completedWithoutErrors());
        assertFalse(report.matched());
        assertEquals(List.of(diff102), report.items());
        assertEquals(1, report.errors().size());
        assertEquals(101L, report.errors().get(0).warehouseId());
        assertEquals("SQL 连接超时", report.errors().get(0).errorMessage());

        verify(reconcileMapper).listWarehouseIds();
        verify(reconcileMapper).findBalanceDiffsByWarehouse(101L, start, end);
        verify(reconcileMapper).findBalanceDiffsByWarehouse(102L, start, end);
        verify(reconcileMapper).findUnbalancedReversalsByWarehouse(102L, start, end);
        verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(102L, start, end);
        verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void reconcileWindow_whenMultipleWarehousesHaveDiffs_shouldAggregateAllItems()
    {
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(101L, 102L));
        ReconcileDiffItem balanceDiff = new ReconcileDiffItem(
                "BALANCE_MISMATCH",
                null,
                null,
                5001L,
                101L,
                new BigDecimal("20.0000"),
                new BigDecimal("19.0000"),
                new BigDecimal("-1.0000"),
                "仓库余额与台账净额不一致");
        ReconcileDiffItem reversalDiff = new ReconcileDiffItem(
                "REVERSAL_UNBALANCED",
                "RECEIPT",
                9001L,
                5002L,
                102L,
                BigDecimal.ZERO,
                new BigDecimal("5.0000"),
                new BigDecimal("5.0000"),
                "红冲单据台账净额未归零");
        ReconcileDiffItem dupDiff = new ReconcileDiffItem(
                "DUPLICATE_LEDGER",
                "RECEIPT",
                9002L,
                5003L,
                102L,
                new BigDecimal("2"),
                new BigDecimal("2"),
                new BigDecimal("1"),
                "存在重复台账分录");
        when(reconcileMapper.findBalanceDiffsByWarehouse(101L, start, end))
                .thenReturn(List.of(balanceDiff));
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(101L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(101L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findBalanceDiffsByWarehouse(102L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(102L, start, end))
                .thenReturn(List.of(reversalDiff));
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(102L, start, end))
                .thenReturn(List.of(dupDiff));
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(List.of());

        ReconcileReport report = service.reconcileWindow(start, end);

        assertEquals(2, report.totalWarehouses());
        assertEquals(2, report.succeededWarehouses());
        assertEquals(3, report.totalDiffCount());
        assertTrue(report.completedWithoutErrors());
        assertFalse(report.matched());
        assertTrue(report.errors().isEmpty());
        assertEquals(List.of(balanceDiff, reversalDiff, dupDiff), report.items());

        verify(reconcileMapper).listWarehouseIds();
        verify(reconcileMapper).findBalanceDiffsByWarehouse(101L, start, end);
        verify(reconcileMapper).findUnbalancedReversalsByWarehouse(101L, start, end);
        verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(101L, start, end);
        verify(reconcileMapper).findBalanceDiffsByWarehouse(102L, start, end);
        verify(reconcileMapper).findUnbalancedReversalsByWarehouse(102L, start, end);
        verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(102L, start, end);
        verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void reconcileWindow_whenWarehouseListIsEmpty_shouldSkipDetailQueriesAndReturnMatched()
    {
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(List.of());

        ReconcileReport report = service.reconcileWindow(start, end);

        assertEquals(0, report.totalWarehouses());
        assertEquals(0, report.succeededWarehouses());
        assertEquals(0, report.totalDiffCount());
        assertTrue(report.completedWithoutErrors());
        assertTrue(report.matched());
        assertTrue(report.items().isEmpty());
        assertTrue(report.errors().isEmpty());

        verify(reconcileMapper).listWarehouseIds();
        verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void reconcileWindow_whenWindowIsInvalid_shouldRejectBeforeQuerying()
    {
        ServiceException nullStart = assertThrows(ServiceException.class,
                () -> service.reconcileWindow(null, end));
        ServiceException nonPositiveWindow = assertThrows(ServiceException.class,
                () -> service.reconcileWindow(end, start));

        assertEquals("对账窗口起止时间不能为空", nullStart.getMessage());
        assertEquals("对账结束时间必须晚于开始时间", nonPositiveWindow.getMessage());
        verifyNoInteractions(reconcileMapper, alertNotifier);
    }
}
