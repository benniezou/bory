package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.dto.PurchaseReconcileLine;
import com.bory.purchase.domain.dto.PurchaseReconcileReport;
import com.bory.purchase.mapper.PurchaseReconcileMapper;

/**
 * 收货链路对账（BORY-12-0081）：差异分解恒等、批次哨兵与入参校验。
 * 存量差异 100% 归 CNERP 迁移批次（LEGACY），LEGACY-only 差异不得触发
 * newDriftAlert；APP 批次任一行级到货差异必须触发。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseReconcileServiceTest
{
    @Mock
    private PurchaseReconcileMapper reconcileMapper;

    private PurchaseReconcileServiceImpl service;

    @BeforeEach
    void setUp()
    {
        service = new PurchaseReconcileServiceImpl(reconcileMapper);
    }

    private static BigDecimal bd(String v)
    {
        return new BigDecimal(v);
    }

    private static Map<String, Object> totals()
    {
        Map<String, Object> row = new HashMap<>();
        row.put("sumPoReceived", bd("1000"));
        row.put("sumArrival", bd("1300"));
        row.put("sumQualified", bd("1200"));
        row.put("unlinkedCount", 2L);
        row.put("unlinkedArrival", bd("50"));
        row.put("unlinkedQualified", bd("40"));
        return row;
    }

    private static Map<String, Object> bucket(String cohort, long arrivalMismatch,
            long qualifiedMismatch, String gapArrival, String gapQualified,
            String orphanArrival, String crossArrival)
    {
        Map<String, Object> row = new HashMap<>();
        row.put("cohort", cohort);
        row.put("totalLines", 100L);
        row.put("arrivalMismatchLines", arrivalMismatch);
        row.put("qualifiedMismatchLines", qualifiedMismatch);
        row.put("overLines", arrivalMismatch);
        row.put("underLines", 0L);
        row.put("sumReceived", bd("1000"));
        row.put("gapArrival", bd(gapArrival));
        row.put("gapQualified", bd(gapQualified));
        row.put("orphanArrival", bd(orphanArrival));
        row.put("crossArrival", bd(crossArrival));
        return row;
    }

    @Test
    void legacyOnlyGapIsClassifiedWithoutAlert()
    {
        when(reconcileMapper.selectReceiptChainTotals()).thenReturn(totals());
        when(reconcileMapper.selectCohortBuckets(any())).thenReturn(List.of(
                bucket("LEGACY", 3L, 1L, "250", "150", "200", "0"),
                bucket("APP", 0L, 0L, "0", "0", "0", "0")));
        when(reconcileMapper.selectMismatchSample(any(), anyInt())).thenReturn(List.of());
        when(reconcileMapper.selectUnlinkedReceiptItems(anyInt())).thenReturn(List.of());

        PurchaseReconcileReport report = service.reconcileReceiptChain(bd("0.0001"), 20);

        // gapTotal = 1300 - 1000 = 300；未挂接 50 → 挂接缺口 250
        assertEquals(0, report.getGapTotal().compareTo(bd("300")));
        assertEquals(0, report.getGapLinked().compareTo(bd("250")));
        // 口径差 = (1300-50) - (1200-40) = 90；残余归 LEGACY 合格口径 150
        assertEquals(0, report.getGapBasis().compareTo(bd("90")));
        assertEquals(0, report.getLegacyGapQualified().compareTo(bd("150")));
        assertEquals(0, report.getAppGapQualified().compareTo(BigDecimal.ZERO));
        assertEquals(3L, report.getLegacyArrivalMismatchLines());
        assertEquals(0L, report.getAppArrivalMismatchLines());
        assertEquals(0, report.getLegacyOrphanArrival().compareTo(bd("200")));
        assertFalse(report.isNewDriftAlert(), "纯 legacy 迁移差异不应触发新漂移告警");
    }

    @Test
    void appCohortDriftTriggersAlert()
    {
        when(reconcileMapper.selectReceiptChainTotals()).thenReturn(totals());
        when(reconcileMapper.selectCohortBuckets(any())).thenReturn(List.of(
                bucket("LEGACY", 0L, 0L, "0", "0", "0", "0"),
                bucket("APP", 1L, 1L, "5", "5", "0", "0")));
        when(reconcileMapper.selectMismatchSample(any(), anyInt())).thenReturn(List.of());
        when(reconcileMapper.selectUnlinkedReceiptItems(anyInt())).thenReturn(List.of());

        PurchaseReconcileReport report = service.reconcileReceiptChain(null, 20);

        assertTrue(report.isNewDriftAlert(), "APP 批次出现行级到货差异必须告警");
        assertEquals(1L, report.getAppQualifiedMismatchLines());
    }

    @Test
    void nullToleranceFallsBackToAuditDefault()
    {
        when(reconcileMapper.selectReceiptChainTotals()).thenReturn(totals());
        when(reconcileMapper.selectCohortBuckets(any())).thenReturn(List.of());
        when(reconcileMapper.selectMismatchSample(any(), anyInt())).thenReturn(List.of());
        when(reconcileMapper.selectUnlinkedReceiptItems(anyInt())).thenReturn(List.of());

        service.reconcileReceiptChain(null, 20);

        ArgumentCaptor<BigDecimal> tol = ArgumentCaptor.forClass(BigDecimal.class);
        verify(reconcileMapper).selectCohortBuckets(tol.capture());
        assertEquals(0, tol.getValue().compareTo(new BigDecimal("0.0001")),
                "默认容差须与 phase10 审计脚本 0.0001 口径一致");
    }

    @Test
    void missingBucketsReadAsZero()
    {
        when(reconcileMapper.selectReceiptChainTotals()).thenReturn(totals());
        when(reconcileMapper.selectCohortBuckets(any())).thenReturn(List.of());
        when(reconcileMapper.selectMismatchSample(any(), anyInt())).thenReturn(List.of());
        when(reconcileMapper.selectUnlinkedReceiptItems(anyInt())).thenReturn(List.of());

        PurchaseReconcileReport report = service.reconcileReceiptChain(new BigDecimal("0.01"), 10);

        assertEquals(0L, report.getLegacyArrivalMismatchLines());
        assertEquals(0L, report.getAppArrivalMismatchLines());
        assertEquals(0, report.getLegacyGapQualified().compareTo(BigDecimal.ZERO));
        assertFalse(report.isNewDriftAlert());
    }

    @Test
    void sampleRowsCarryBothGapBases()
    {
        Map<String, Object> line = new HashMap<>();
        line.put("poItemId", 123L);
        line.put("poId", 456L);
        line.put("lineNo", 1);
        line.put("materialCode", "B8047221");
        line.put("cohort", "LEGACY");
        line.put("receivedQty", bd("1995"));
        line.put("arrivalSum", bd("7877"));
        line.put("qualifiedSum", bd("1995"));
        line.put("orphanArrivalSum", bd("5882"));
        line.put("crossArrivalSum", bd("0"));
        line.put("receiptItemCount", 3L);

        when(reconcileMapper.selectReceiptChainTotals()).thenReturn(totals());
        when(reconcileMapper.selectCohortBuckets(any())).thenReturn(List.of());
        when(reconcileMapper.selectMismatchSample(any(), anyInt())).thenReturn(List.of(line));
        when(reconcileMapper.selectUnlinkedReceiptItems(anyInt())).thenReturn(List.of());

        PurchaseReconcileReport report = service.reconcileReceiptChain(new BigDecimal("0.0001"), 20);

        PurchaseReconcileLine got = report.getMismatchSample().get(0);
        assertEquals("LEGACY", got.getCohort());
        assertEquals(0, got.getGapArrival().compareTo(bd("5882")), "到货口径差 = 7877 - 1995");
        assertEquals(0, got.getGapQualified().compareTo(BigDecimal.ZERO), "合格口径应为零差（实测形态）");
        assertEquals(0, got.getOrphanArrivalSum().compareTo(bd("5882")));
        assertEquals(3L, got.getReceiptItemCount());
    }

    @Test
    void invalidParamsRejected()
    {
        assertThrows(ServiceException.class, () -> service.reconcileReceiptChain(BigDecimal.ZERO, 20));
        assertThrows(ServiceException.class, () -> service.reconcileReceiptChain(bd("-1"), 20));
        assertThrows(ServiceException.class, () -> service.reconcileReceiptChain(bd("0.0001"), 0));
        assertThrows(ServiceException.class, () -> service.reconcileReceiptChain(bd("0.0001"), 501));
    }

    @Test
    void totalsQueryMissingFailsFast()
    {
        when(reconcileMapper.selectReceiptChainTotals()).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.reconcileReceiptChain(null, 20));
        verify(reconcileMapper, org.mockito.Mockito.never()).selectCohortBuckets(any());
    }
}
