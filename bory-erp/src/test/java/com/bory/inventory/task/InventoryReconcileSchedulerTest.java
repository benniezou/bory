package com.bory.inventory.task;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.domain.dto.WarehouseReconcileError;
import com.bory.inventory.service.IInventoryReconcileService;
import com.bory.inventory.service.ReconcileAlertNotifier;
import com.bory.inventory.service.ReconcileAuditRepository;

/**
 * 单机库存对账调度：进程内互斥防重叠、审计表防重、前一日窗口、差异告警与异常收口。
 */
class InventoryReconcileSchedulerTest
{
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private static final String WINDOW_TYPE = ReconcileAuditRepository.WINDOW_TYPE_DAILY;

    private static final Instant NOW = Instant.parse("2026-12-27T17:10:00Z");

    private static final LocalDate TARGET_DATE = LocalDate.of(2026, 12, 27);

    private static final Instant WINDOW_START = Instant.parse("2026-12-26T16:00:00Z");

    private static final Instant WINDOW_END = Instant.parse("2026-12-27T16:00:00Z");

    private IInventoryReconcileService reconcileService;

    private ReconcileAuditRepository auditRepository;

    private ReconcileAlertNotifier alertNotifier;

    private InventoryReconcileScheduler scheduler;

    @BeforeEach
    void setUp() throws Exception
    {
        reconcileService = mock(IInventoryReconcileService.class);
        auditRepository = mock(ReconcileAuditRepository.class);
        alertNotifier = mock(ReconcileAlertNotifier.class);
        Clock clock = Clock.fixed(NOW, SHANGHAI);
        scheduler = new InventoryReconcileScheduler(reconcileService, auditRepository, alertNotifier, clock);
        setField(scheduler, "schedulerEnabled", true);
    }

    @AfterEach
    void tearDown()
    {
        // 无需清理：每个测试独立实例
    }

    @Test
    void dailyReconcileSkipsWhenSchedulerDisabled() throws Exception
    {
        setField(scheduler, "schedulerEnabled", false);

        scheduler.dailyReconcile();

        verifyNoInteractions(reconcileService, auditRepository, alertNotifier);
    }

    @Test
    void dailyReconcileRunsPreviousShanghaiDayAndSkipsNotifierWhenMatched() throws Exception
    {
        ReconcileReport report = report(true, 0, List.of());
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(false);
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(true);
        when(reconcileService.reconcileWindow(WINDOW_START, WINDOW_END)).thenReturn(report);

        scheduler.dailyReconcile();

        InOrder order = inOrder(auditRepository, reconcileService);
        order.verify(auditRepository).existsSuccess(TARGET_DATE, WINDOW_TYPE);
        order.verify(auditRepository).claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END);
        order.verify(reconcileService).reconcileWindow(WINDOW_START, WINDOW_END);
        order.verify(auditRepository).saveReport(TARGET_DATE, WINDOW_TYPE, report);
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void dailyReconcileSkipsWhenSuccessAuditAlreadyExists()
    {
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(true);

        scheduler.dailyReconcile();

        verify(auditRepository).existsSuccess(TARGET_DATE, WINDOW_TYPE);
        verify(auditRepository, never()).claimRunning(any(), anyString(), any(), any());
        verifyNoInteractions(reconcileService, alertNotifier);
    }

    @Test
    void dailyReconcileSkipsWhenAuditClaimLost()
    {
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(false);
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(false);

        scheduler.dailyReconcile();

        verify(auditRepository).claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END);
        verifyNoInteractions(reconcileService, alertNotifier);
    }

    @Test
    void dailyReconcileSavesReportBeforeNotifyingDiff()
    {
        ReconcileDiffItem diff = new ReconcileDiffItem("DUPLICATE_LEDGER", "STOCK_ISSUE", 31L, 101L, 201L,
                new BigDecimal("1.000000"), new BigDecimal("2.000000"), new BigDecimal("1.000000"), "重复流水");
        ReconcileReport report = report(false, 1, List.of(diff));
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(false);
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(true);
        when(reconcileService.reconcileWindow(WINDOW_START, WINDOW_END)).thenReturn(report);

        scheduler.dailyReconcile();

        InOrder order = inOrder(auditRepository, alertNotifier);
        order.verify(auditRepository).saveReport(TARGET_DATE, WINDOW_TYPE, report);
        order.verify(alertNotifier).notifyDiff(report);
    }

    @Test
    void dailyReconcileSavesPartialFailedReportAndNotifiesWhenWarehouseErrorsExist()
    {
        WarehouseReconcileError error = new WarehouseReconcileError(202L, "warehouse query timeout");
        ReconcileReport report = new ReconcileReport("REC-12345678", WINDOW_START, WINDOW_END, NOW, 2, 1, 0,
                false, false, List.of(), List.of(error));
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(false);
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(true);
        when(reconcileService.reconcileWindow(WINDOW_START, WINDOW_END)).thenReturn(report);

        scheduler.dailyReconcile();

        InOrder order = inOrder(auditRepository, alertNotifier);
        order.verify(auditRepository).saveReport(TARGET_DATE, WINDOW_TYPE, report);
        order.verify(alertNotifier).notifyDiff(report);
        verify(auditRepository, never()).markFailed(any(), anyString(), anyString());
    }

    @Test
    void dailyReconcileKeepsSuccessAuditWhenNotifierFails()
    {
        ReconcileReport report = report(false, 1, List.of(new ReconcileDiffItem("BALANCE_MISMATCH", "STOCK_RECEIPT",
                11L, 101L, 201L, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ONE, "余额不一致")));
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(false);
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(true);
        when(reconcileService.reconcileWindow(WINDOW_START, WINDOW_END)).thenReturn(report);
        doThrow(new IllegalStateException("alert channel down")).when(alertNotifier).notifyDiff(report);

        assertDoesNotThrow(scheduler::dailyReconcile);

        verify(auditRepository).saveReport(TARGET_DATE, WINDOW_TYPE, report);
        verify(auditRepository, never()).markFailed(any(), anyString(), anyString());
        verify(alertNotifier).notifyDiff(report);
    }

    @Test
    void dailyReconcileMarksFailedWhenReconcileFails()
    {
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(false);
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(true);
        when(reconcileService.reconcileWindow(WINDOW_START, WINDOW_END))
                .thenThrow(new IllegalStateException("db unavailable"));

        assertDoesNotThrow(scheduler::dailyReconcile);

        verify(auditRepository).markFailed(TARGET_DATE, WINDOW_TYPE, "db unavailable");
        verify(auditRepository, never()).saveReport(any(), anyString(), any());
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void dailyReconcileMarksFailedWhenSaveReportFails()
    {
        ReconcileReport report = report(true, 0, List.of());
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(false);
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(true);
        when(reconcileService.reconcileWindow(WINDOW_START, WINDOW_END)).thenReturn(report);
        doThrow(new IllegalStateException("audit update failed"))
                .when(auditRepository).saveReport(TARGET_DATE, WINDOW_TYPE, report);

        assertDoesNotThrow(scheduler::dailyReconcile);

        verify(auditRepository).markFailed(TARGET_DATE, WINDOW_TYPE, "audit update failed");
        verifyNoInteractions(alertNotifier);
    }

    @Test
    void dailyReconcileReleasesRunningGuardAfterFailure()
    {
        ReconcileReport report = report(true, 0, List.of());
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(false);
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(true);
        when(reconcileService.reconcileWindow(WINDOW_START, WINDOW_END))
                .thenThrow(new IllegalStateException("db unavailable"))
                .thenReturn(report);

        assertDoesNotThrow(scheduler::dailyReconcile);
        assertDoesNotThrow(scheduler::dailyReconcile);

        verify(reconcileService, times(2)).reconcileWindow(WINDOW_START, WINDOW_END);
        verify(auditRepository).saveReport(TARGET_DATE, WINDOW_TYPE, report);
    }

    @Test
    void dailyReconcilePreventsOverlappingExecution() throws Exception
    {
        CountDownLatch enteredExists = new CountDownLatch(1);
        CountDownLatch releaseExists = new CountDownLatch(1);
        ReconcileReport report = report(true, 0, List.of());
        when(auditRepository.existsSuccess(TARGET_DATE, WINDOW_TYPE)).thenAnswer(invocation -> {
            enteredExists.countDown();
            assertTrue(releaseExists.await(5, TimeUnit.SECONDS));
            return false;
        });
        when(auditRepository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END)).thenReturn(true);
        when(reconcileService.reconcileWindow(WINDOW_START, WINDOW_END)).thenReturn(report);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try
        {
            Future<?> first = pool.submit(scheduler::dailyReconcile);
            assertTrue(enteredExists.await(2, TimeUnit.SECONDS));
            Future<?> second = pool.submit(scheduler::dailyReconcile);
            second.get(2, TimeUnit.SECONDS);
            releaseExists.countDown();
            first.get(5, TimeUnit.SECONDS);
        }
        finally
        {
            releaseExists.countDown();
            pool.shutdownNow();
        }

        verify(auditRepository, times(1)).existsSuccess(TARGET_DATE, WINDOW_TYPE);
        verify(reconcileService, times(1)).reconcileWindow(WINDOW_START, WINDOW_END);
        verify(auditRepository, times(1)).saveReport(TARGET_DATE, WINDOW_TYPE, report);
    }

    private static ReconcileReport report(boolean matched, int totalDiffCount, List<ReconcileDiffItem> items)
    {
        return new ReconcileReport("REC-12345678", WINDOW_START, WINDOW_END, NOW, 1, 1, totalDiffCount,
                true, matched, items, List.of());
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
        assertEquals(value, field.get(target));
    }
}
