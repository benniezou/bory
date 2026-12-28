package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.domain.dto.WarehouseReconcileError;
import com.bory.inventory.mapper.InventoryReconcileMapper;
import com.bory.inventory.service.ReconcileAlertNotifier;

class InventoryReconcileServiceImplTest
{
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private static final Instant EXECUTED_AT = Instant.parse("2026-12-27T02:00:00Z");

    private InventoryReconcileMapper reconcileMapper;

    private ReconcileAlertNotifier alertNotifier;

    private Clock clock;

    private InventoryReconcileServiceImpl service;

    @BeforeEach
    void setUp()
    {
        reconcileMapper = mock(InventoryReconcileMapper.class);
        alertNotifier = mock(ReconcileAlertNotifier.class);
        clock = Clock.fixed(EXECUTED_AT, SHANGHAI);
        service = new InventoryReconcileServiceImpl(reconcileMapper, alertNotifier, clock);
    }

    @Test
    void reconcileWindowRejectsNullArguments()
    {
        ServiceException nullStart = assertThrows(ServiceException.class,
                () -> service.reconcileWindow(null, Instant.parse("2026-12-26T17:00:00Z")));
        ServiceException nullEnd = assertThrows(ServiceException.class,
                () -> service.reconcileWindow(Instant.parse("2026-12-26T16:00:00Z"), null));

        assertEquals("对账窗口起止时间不能为空", nullStart.getMessage());
        assertEquals("对账窗口起止时间不能为空", nullEnd.getMessage());
        verifyNoInteractions(reconcileMapper, alertNotifier);
    }

    @Test
    void reconcileWindowRejectsNonPositiveWindow()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        ServiceException equal = assertThrows(ServiceException.class,
                () -> service.reconcileWindow(start, start));
        ServiceException reversed = assertThrows(ServiceException.class,
                () -> service.reconcileWindow(start, start.minusSeconds(1)));

        assertEquals("对账结束时间必须晚于开始时间", equal.getMessage());
        assertEquals("对账结束时间必须晚于开始时间", reversed.getMessage());
        verifyNoInteractions(reconcileMapper, alertNotifier);
    }

    @Test
    void reconcileWindowQueriesWarehousesSeriallyAndMergesFallbackDiffs()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");
        ReconcileDiffItem balance201 = item("BALANCE_MISMATCH", "STOCK_RECEIPT", 11L, 201L,
                "10.000000", "9.500000", "-0.500000", "余额与最新流水不一致");
        ReconcileDiffItem reversal201 = item("REVERSAL_UNBALANCED", "STOCK_ISSUE", 12L, 201L,
                "5.000000", "4.000000", "-1.000000", "红冲数量与原流水不一致");
        ReconcileDiffItem duplicate201 = item("DUPLICATE_LEDGER", "PURCHASE_RECEIPT", 13L, 201L,
                "2.000000", "4.000000", "2.000000", "重复流水");
        ReconcileDiffItem balance202 = item("BALANCE_MISMATCH", "STOCK_TRANSFER", 14L, 202L,
                "8.000000", "7.000000", "-1.000000", "余额不一致");
        ReconcileDiffItem anomaly = item("WAREHOUSE_ANOMALY", "STOCK_RECEIPT", 15L, 0L,
                "0.000000", "1.000000", "1.000000", "仓库维度异常");
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(201L, 202L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, start, end))
                .thenReturn(List.of(balance201));
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, start, end))
                .thenReturn(List.of(reversal201));
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, start, end))
                .thenReturn(List.of(duplicate201));
        when(reconcileMapper.findBalanceDiffsByWarehouse(202L, start, end))
                .thenReturn(List.of(balance202));
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(202L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(202L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(List.of(anomaly));

        ReconcileReport report = service.reconcileWindow(start, end);

        assertNotNull(report.batchId());
        assertTrue(report.batchId().matches("REC-[0-9a-f]{8}"), report.batchId());
        assertEquals(start, report.windowStart());
        assertEquals(end, report.windowEnd());
        assertEquals(EXECUTED_AT, report.executedAt());
        assertEquals(2, report.totalWarehouses());
        assertEquals(2, report.succeededWarehouses());
        assertEquals(5, report.totalDiffCount());
        assertTrue(report.completedWithoutErrors());
        assertFalse(report.matched());
        assertEquals(List.of(balance201, reversal201, duplicate201, balance202, anomaly),
                report.items());
        assertTrue(report.errors().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> report.items().add(balance201));
        assertThrows(UnsupportedOperationException.class,
                () -> report.errors().add(new WarehouseReconcileError(201L, "x")));

        InOrder order = inOrder(reconcileMapper);
        order.verify(reconcileMapper).listWarehouseIds();
        order.verify(reconcileMapper).findBalanceDiffsByWarehouse(201L, start, end);
        order.verify(reconcileMapper).findUnbalancedReversalsByWarehouse(201L, start, end);
        order.verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(201L, start, end);
        order.verify(reconcileMapper).findBalanceDiffsByWarehouse(202L, start, end);
        order.verify(reconcileMapper).findUnbalancedReversalsByWarehouse(202L, start, end);
        order.verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(202L, start, end);
        order.verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void reconcileWindowSkipsFailedWarehouseAndContinuesNextWarehouse()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");
        ReconcileDiffItem balance202 = item("BALANCE_MISMATCH", "STOCK_TRANSFER", 21L, 202L,
                "8.000000", "7.000000", "-1.000000", "余额不一致");
        ReconcileDiffItem anomaly = item("WAREHOUSE_ANOMALY", "STOCK_ISSUE", 22L, -1L,
                "0.000000", "2.000000", "2.000000", "仓库维度异常");
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(201L, 202L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, start, end))
                .thenThrow(new IllegalStateException("warehouse query timeout"));
        when(reconcileMapper.findBalanceDiffsByWarehouse(202L, start, end))
                .thenReturn(List.of(balance202));
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(202L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(202L, start, end))
                .thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(List.of(anomaly));

        ReconcileReport report = assertDoesNotThrow(() -> service.reconcileWindow(start, end));

        assertEquals(2, report.totalWarehouses());
        assertEquals(1, report.succeededWarehouses());
        assertFalse(report.completedWithoutErrors());
        assertFalse(report.matched());
        assertEquals(2, report.totalDiffCount());
        assertEquals(List.of(balance202, anomaly), report.items());
        assertEquals(List.of(new WarehouseReconcileError(201L, "warehouse query timeout")),
                report.errors());
        assertThrows(UnsupportedOperationException.class,
                () -> report.errors().add(new WarehouseReconcileError(202L, "x")));
        verify(reconcileMapper).listWarehouseIds();
        verify(reconcileMapper).findBalanceDiffsByWarehouse(201L, start, end);
        verify(reconcileMapper).findBalanceDiffsByWarehouse(202L, start, end);
        verify(reconcileMapper).findUnbalancedReversalsByWarehouse(202L, start, end);
        verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(202L, start, end);
        verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
    }

    @Test
    void reconcileWindowUsesExceptionClassNameWhenMessageIsNull()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(201L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, start, end))
                .thenThrow(new IllegalStateException());
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(List.of());

        ReconcileReport report = service.reconcileWindow(start, end);

        assertEquals(1, report.totalWarehouses());
        assertEquals(0, report.succeededWarehouses());
        assertFalse(report.completedWithoutErrors());
        assertFalse(report.matched());
        assertEquals(List.of(new WarehouseReconcileError(201L, "IllegalStateException")),
                report.errors());
        verify(reconcileMapper).listWarehouseIds();
        verify(reconcileMapper).findBalanceDiffsByWarehouse(201L, start, end);
        verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
    }

    @Test
    void reconcileWindowTreatsNullQueryResultsAsEmptyAndMatched()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(201L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, start, end)).thenReturn(null);
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, start, end)).thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, start, end)).thenReturn(null);
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(null);

        ReconcileReport report = service.reconcileWindow(start, end);

        assertEquals(1, report.totalWarehouses());
        assertEquals(1, report.succeededWarehouses());
        assertEquals(0, report.totalDiffCount());
        assertTrue(report.completedWithoutErrors());
        assertTrue(report.matched());
        assertTrue(report.items().isEmpty());
        assertTrue(report.errors().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> report.items().add(
                item("DUPLICATE_LEDGER", "STOCK_ISSUE", 1L, 201L, "1", "1", "0", "x")));
    }

    @Test
    void reconcileWindowIgnoresNullOrNonPositiveAndDuplicateWarehouseIds()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");
        when(reconcileMapper.listWarehouseIds())
                .thenReturn(Arrays.asList(null, 0L, -1L, 201L, 201L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, start, end)).thenReturn(List.of());
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, start, end)).thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, start, end)).thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(List.of());

        ReconcileReport report = service.reconcileWindow(start, end);

        assertEquals(1, report.totalWarehouses());
        assertEquals(1, report.succeededWarehouses());
        assertTrue(report.completedWithoutErrors());
        assertTrue(report.matched());
        assertTrue(report.errors().isEmpty());
        verify(reconcileMapper).listWarehouseIds();
        verify(reconcileMapper).findBalanceDiffsByWarehouse(201L, start, end);
        verify(reconcileMapper).findUnbalancedReversalsByWarehouse(201L, start, end);
        verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(201L, start, end);
        verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
    }

    @Test
    void reconcileWindowRunsFallbackWhenWarehouseListIsNull()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");
        ReconcileDiffItem anomaly = item("WAREHOUSE_ANOMALY", "STOCK_RECEIPT", 31L, null,
                "0.000000", "3.000000", "3.000000", "仓库维度为空");
        when(reconcileMapper.listWarehouseIds()).thenReturn(null);
        when(reconcileMapper.findWarehouseAnomalies(start, end)).thenReturn(List.of(anomaly));

        ReconcileReport report = service.reconcileWindow(start, end);

        assertEquals(0, report.totalWarehouses());
        assertEquals(0, report.succeededWarehouses());
        assertTrue(report.completedWithoutErrors());
        assertFalse(report.matched());
        assertEquals(1, report.totalDiffCount());
        assertEquals(List.of(anomaly), report.items());
        assertTrue(report.errors().isEmpty());
        verify(reconcileMapper).listWarehouseIds();
        verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
    }

    @Test
    void reconcileWindowPropagatesFallbackQueryFailure()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(start, end))
                .thenThrow(new IllegalStateException("fallback query timeout"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.reconcileWindow(start, end));

        assertEquals("fallback query timeout", ex.getMessage());
        verify(reconcileMapper).listWarehouseIds();
        verify(reconcileMapper).findWarehouseAnomalies(start, end);
        verifyNoMoreInteractions(reconcileMapper);
    }

    @Test
    void reconcileSingleWarehouseQueriesMapperInOrderAndTreatsNullAsEmpty()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");
        ReconcileDiffItem reversal = item("REVERSAL_UNBALANCED", "STOCK_ISSUE", 41L, 201L,
                "1.000000", "0.000000", "-1.000000", "红冲异常");
        ReconcileDiffItem duplicate = item("DUPLICATE_LEDGER", "STOCK_ISSUE", 42L, 201L,
                "1.000000", "2.000000", "1.000000", "重复流水");
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, start, end)).thenReturn(null);
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, start, end))
                .thenReturn(List.of(reversal));
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, start, end))
                .thenReturn(List.of(duplicate));

        List<ReconcileDiffItem> diffs = service.reconcileSingleWarehouse(201L, start, end);

        assertEquals(List.of(reversal, duplicate), diffs);
        assertThrows(UnsupportedOperationException.class, () -> diffs.add(reversal));
        InOrder order = inOrder(reconcileMapper);
        order.verify(reconcileMapper).findBalanceDiffsByWarehouse(201L, start, end);
        order.verify(reconcileMapper).findUnbalancedReversalsByWarehouse(201L, start, end);
        order.verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(201L, start, end);
        verifyNoMoreInteractions(reconcileMapper);
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void reconcileSingleWarehouseRejectsNullWarehouseId()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");
        Instant end = Instant.parse("2026-12-26T17:00:00Z");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reconcileSingleWarehouse(null, start, end));

        assertEquals("仓库ID不能为空", ex.getMessage());
        verifyNoInteractions(reconcileMapper, alertNotifier);
    }

    @Test
    void reconcileSingleWarehouseValidatesWindow()
    {
        Instant start = Instant.parse("2026-12-26T16:00:00Z");

        ServiceException nullWindow = assertThrows(ServiceException.class,
                () -> service.reconcileSingleWarehouse(201L, null, start));
        ServiceException nonPositiveWindow = assertThrows(ServiceException.class,
                () -> service.reconcileSingleWarehouse(201L, start, start));

        assertEquals("对账窗口起止时间不能为空", nullWindow.getMessage());
        assertEquals("对账结束时间必须晚于开始时间", nonPositiveWindow.getMessage());
        verifyNoInteractions(reconcileMapper, alertNotifier);
    }

    @Test
    void reconcileWarehouseAfterReversalUsesFifteenMinuteLookback()
    {
        Instant eventTime = Instant.parse("2026-12-26T16:20:00Z");
        Instant expectedStart = eventTime.minus(Duration.ofMinutes(15));
        Instant expectedEnd = eventTime.plus(Duration.ofMinutes(1));
        ReconcileDiffItem diff = item("REVERSAL_UNBALANCED", "STOCK_ISSUE", 51L, 201L,
                "2.000000", "0.000000", "-2.000000", "红冲异常");
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of(diff));
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());

        List<ReconcileDiffItem> diffs = service.reconcileWarehouseAfterReversal(201L, eventTime);

        assertEquals(List.of(diff), diffs);
        verify(reconcileMapper).findBalanceDiffsByWarehouse(201L, expectedStart, expectedEnd);
        verify(reconcileMapper).findUnbalancedReversalsByWarehouse(201L, expectedStart, expectedEnd);
        verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(201L, expectedStart, expectedEnd);
        verifyNoMoreInteractions(reconcileMapper);
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void reconcileWarehouseAfterReversalUsesClockWhenEventTimeIsNull()
    {
        Instant expectedStart = EXECUTED_AT.minus(Duration.ofMinutes(15));
        Instant expectedEnd = EXECUTED_AT.plus(Duration.ofMinutes(1));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());

        List<ReconcileDiffItem> diffs = service.reconcileWarehouseAfterReversal(201L, null);

        assertTrue(diffs.isEmpty());
        verify(reconcileMapper).findBalanceDiffsByWarehouse(201L, expectedStart, expectedEnd);
        verify(reconcileMapper).findUnbalancedReversalsByWarehouse(201L, expectedStart, expectedEnd);
        verify(reconcileMapper).findDuplicateLedgerEntriesByWarehouse(201L, expectedStart, expectedEnd);
        verifyNoMoreInteractions(reconcileMapper);
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void reconcileAfterReversalUsesFifteenMinuteLookbackAndNotifiesDiff()
    {
        Instant eventTime = Instant.parse("2026-12-26T16:20:00Z");
        Instant expectedStart = eventTime.minus(Duration.ofMinutes(15));
        Instant expectedEnd = eventTime.plus(Duration.ofMinutes(1));
        ReconcileDiffItem diff = item("REVERSAL_UNBALANCED", "STOCK_ISSUE", 21L, 201L,
                "3.000000", "0.000000", "-3.000000", "红冲流水缺少原流水");
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(201L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of(diff));
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(expectedStart, expectedEnd)).thenReturn(List.of());

        ReconcileReport report = service.reconcileAfterReversal(eventTime);

        assertEquals(expectedStart, report.windowStart());
        assertEquals(expectedEnd, report.windowEnd());
        assertEquals(1, report.totalWarehouses());
        assertEquals(1, report.succeededWarehouses());
        assertEquals(1, report.totalDiffCount());
        assertTrue(report.completedWithoutErrors());
        assertFalse(report.matched());
        assertEquals(List.of(diff), report.items());
        assertTrue(report.errors().isEmpty());
        verify(reconcileMapper).findUnbalancedReversalsByWarehouse(201L, expectedStart, expectedEnd);
        verify(alertNotifier).notifyDiff(report);
    }

    @Test
    void reconcileAfterReversalSkipsNotifierWhenMatched()
    {
        Instant eventTime = Instant.parse("2026-12-26T16:20:00Z");
        Instant expectedStart = eventTime.minus(Duration.ofMinutes(15));
        Instant expectedEnd = eventTime.plus(Duration.ofMinutes(1));
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(201L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(expectedStart, expectedEnd)).thenReturn(List.of());

        ReconcileReport report = service.reconcileAfterReversal(eventTime);

        assertTrue(report.completedWithoutErrors());
        assertTrue(report.matched());
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void reconcileAfterReversalSwallowsNotifierFailure()
    {
        Instant eventTime = Instant.parse("2026-12-26T16:20:00Z");
        Instant expectedStart = eventTime.minus(Duration.ofMinutes(15));
        Instant expectedEnd = eventTime.plus(Duration.ofMinutes(1));
        ReconcileDiffItem diff = item("BALANCE_MISMATCH", "STOCK_RECEIPT", 22L, 201L,
                "1.000000", "0.000000", "-1.000000", "余额不一致");
        when(reconcileMapper.listWarehouseIds()).thenReturn(List.of(201L));
        when(reconcileMapper.findBalanceDiffsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of(diff));
        when(reconcileMapper.findUnbalancedReversalsByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findDuplicateLedgerEntriesByWarehouse(201L, expectedStart, expectedEnd))
                .thenReturn(List.of());
        when(reconcileMapper.findWarehouseAnomalies(expectedStart, expectedEnd)).thenReturn(List.of());
        doThrow(new IllegalStateException("alert channel down")).when(alertNotifier).notifyDiff(any());

        ReconcileReport report = assertDoesNotThrow(() -> service.reconcileAfterReversal(eventTime));

        assertFalse(report.matched());
        assertEquals(1, report.totalDiffCount());
        verify(alertNotifier).notifyDiff(report);
    }

    @Test
    void reconcileAfterReversalRejectsNullEventTime()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reconcileAfterReversal(null));

        assertEquals("红冲事件时间不能为空", ex.getMessage());
        verifyNoInteractions(reconcileMapper, alertNotifier);
    }

    private static ReconcileDiffItem item(String diffType, String sourceDocType, Long sourceDocId,
            Long warehouseId, String expectedQty, String actualQty, String diffQty, String detail)
    {
        return new ReconcileDiffItem(diffType, sourceDocType, sourceDocId, 101L, warehouseId,
                new BigDecimal(expectedQty), new BigDecimal(actualQty), new BigDecimal(diffQty), detail);
    }
}
