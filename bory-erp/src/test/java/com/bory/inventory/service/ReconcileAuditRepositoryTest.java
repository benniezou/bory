package com.bory.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import com.bory.common.json.BoryJson;
import com.bory.inventory.domain.ReconcileAudit;
import com.bory.inventory.domain.dto.ReconcileAuditDetail;
import com.bory.inventory.domain.dto.ReconcileDiffItem;
import com.bory.inventory.domain.dto.ReconcileReport;
import com.bory.inventory.domain.dto.WarehouseReconcileError;
import com.bory.inventory.mapper.ReconcileAuditMapper;

/**
 * 对账审计仓储：唯一日期+窗口类型建 RUNNING、SUCCESS 防重、FAILED 重试、报告快照与失败留痕。
 */
class ReconcileAuditRepositoryTest
{
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private static final Instant NOW = Instant.parse("2026-12-28T01:10:00Z");

    private static final LocalDate TARGET_DATE = LocalDate.of(2026, 12, 27);

    private static final String WINDOW_TYPE = ReconcileAuditRepository.WINDOW_TYPE_DAILY;

    private static final Instant WINDOW_START = Instant.parse("2026-12-26T16:00:00Z");

    private static final Instant WINDOW_END = Instant.parse("2026-12-27T16:00:00Z");

    private static final LocalDateTime NOW_LOCAL = LocalDateTime.of(2026, 12, 28, 9, 10);

    private static final LocalDateTime WINDOW_START_LOCAL = LocalDateTime.of(2026, 12, 27, 0, 0);

    private static final LocalDateTime WINDOW_END_LOCAL = LocalDateTime.of(2026, 12, 28, 0, 0);

    private ReconcileAuditMapper mapper;

    private ReconcileAuditRepository repository;

    @BeforeEach
    void setUp()
    {
        mapper = mock(ReconcileAuditMapper.class);
        Clock clock = Clock.fixed(NOW, SHANGHAI);
        repository = new ReconcileAuditRepository(mapper, clock);
    }

    @Test
    void existsSuccessReturnsWhetherSuccessRowExists()
    {
        when(mapper.countSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(1);
        assertTrue(repository.existsSuccess(TARGET_DATE, WINDOW_TYPE));

        when(mapper.countSuccess(TARGET_DATE, WINDOW_TYPE)).thenReturn(0);
        assertFalse(repository.existsSuccess(TARGET_DATE, WINDOW_TYPE));
    }

    @Test
    void claimRunningInsertsRunningAuditWhenAbsent()
    {
        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE)).thenReturn(null);
        when(mapper.insert(any(ReconcileAudit.class))).thenReturn(1);

        assertTrue(repository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END));

        ArgumentCaptor<ReconcileAudit> captor = ArgumentCaptor.forClass(ReconcileAudit.class);
        verify(mapper).insert(captor.capture());
        ReconcileAudit audit = captor.getValue();
        assertNotNull(audit.getId());
        assertEquals(TARGET_DATE, audit.getReconcileDate());
        assertEquals(WINDOW_TYPE, audit.getWindowType());
        assertEquals(WINDOW_START_LOCAL, audit.getWindowStart());
        assertEquals(WINDOW_END_LOCAL, audit.getWindowEnd());
        assertEquals(ReconcileAuditRepository.STATUS_RUNNING, audit.getStatus());
        assertEquals(NOW_LOCAL, audit.getStartedAt());
        assertEquals(NOW_LOCAL, audit.getCreateTime());
        assertEquals(NOW_LOCAL, audit.getUpdateTime());
    }

    @Test
    void claimRunningSkipsExistingSuccessOrRunningRow()
    {
        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE))
                .thenReturn(audit(81L, ReconcileAuditRepository.STATUS_SUCCESS));
        assertFalse(repository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END));

        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE))
                .thenReturn(audit(82L, ReconcileAuditRepository.STATUS_RUNNING));
        assertFalse(repository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END));

        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE))
                .thenReturn(audit(84L, ReconcileAuditRepository.STATUS_PARTIAL_FAILED));
        assertFalse(repository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END));

        verify(mapper, never()).insert(any(ReconcileAudit.class));
        verify(mapper, never()).restartFailed(any(), any(), any(), any());
    }

    @Test
    void claimRunningRetriesFailedRowWithConditionalUpdate()
    {
        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE))
                .thenReturn(audit(83L, ReconcileAuditRepository.STATUS_FAILED));
        when(mapper.restartFailed(83L, WINDOW_START_LOCAL, WINDOW_END_LOCAL, NOW_LOCAL)).thenReturn(1);

        assertTrue(repository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END));
        verify(mapper).restartFailed(83L, WINDOW_START_LOCAL, WINDOW_END_LOCAL, NOW_LOCAL);

        when(mapper.restartFailed(83L, WINDOW_START_LOCAL, WINDOW_END_LOCAL, NOW_LOCAL)).thenReturn(0);
        assertFalse(repository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END));
    }

    @Test
    void claimRunningReturnsFalseWhenInsertHitsUniqueKeyRace()
    {
        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE)).thenReturn(null);
        when(mapper.insert(any(ReconcileAudit.class))).thenThrow(new DuplicateKeyException("uk_reconcile_date_type"));

        assertFalse(repository.claimRunning(TARGET_DATE, WINDOW_TYPE, WINDOW_START, WINDOW_END));
    }

    @Test
    void saveReportStoresSuccessSnapshotAndFinishTime()
    {
        ReconcileDiffItem diff = new ReconcileDiffItem("BALANCE_MISMATCH", "STOCK_RECEIPT", 11L, 101L, 201L,
                new BigDecimal("10.000000"), new BigDecimal("9.500000"), new BigDecimal("-0.500000"),
                "余额与最新流水不一致");
        ReconcileReport report = new ReconcileReport("REC-12345678", WINDOW_START, WINDOW_END,
                Instant.parse("2026-12-28T01:11:00Z"), 1, 1, 1, true, false, List.of(diff), List.of());
        when(mapper.markSuccess(eq(TARGET_DATE), eq(WINDOW_TYPE), eq(report.batchId()), eq(1), eq(false),
                anyString(), eq(NOW_LOCAL))).thenReturn(1);

        repository.saveReport(TARGET_DATE, WINDOW_TYPE, report);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).markSuccess(eq(TARGET_DATE), eq(WINDOW_TYPE), eq(report.batchId()), eq(1), eq(false),
                jsonCaptor.capture(), eq(NOW_LOCAL));
        String json = jsonCaptor.getValue();
        assertTrue(json.contains("\"batchId\":\"REC-12345678\""), json);
        assertTrue(json.contains("\"diffType\":\"BALANCE_MISMATCH\""), json);
        assertTrue(json.contains("\"totalDiffCount\":1"), json);
        assertTrue(json.contains("\"totalWarehouses\":1"), json);
        assertTrue(json.contains("\"succeededWarehouses\":1"), json);
        assertTrue(json.contains("\"completedWithoutErrors\":true"), json);
        assertTrue(json.contains("\"errors\":[]"), json);
        verify(mapper, never()).markPartialFailed(any(), any(), any(), anyInt(), anyBoolean(), any(), any(),
                any());
    }

    @Test
    void saveReportStoresPartialFailedWhenWarehouseErrorsExist()
    {
        WarehouseReconcileError error = new WarehouseReconcileError(202L, "warehouse query timeout");
        ReconcileReport report = new ReconcileReport("REC-87654321", WINDOW_START, WINDOW_END,
                Instant.parse("2026-12-28T01:11:00Z"), 2, 1, 0, false, false, List.of(), List.of(error));
        when(mapper.markPartialFailed(eq(TARGET_DATE), eq(WINDOW_TYPE), eq(report.batchId()), eq(0), eq(false),
                anyString(), anyString(), eq(NOW_LOCAL))).thenReturn(1);

        repository.saveReport(TARGET_DATE, WINDOW_TYPE, report);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> errorCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).markPartialFailed(eq(TARGET_DATE), eq(WINDOW_TYPE), eq(report.batchId()), eq(0), eq(false),
                jsonCaptor.capture(), errorCaptor.capture(), eq(NOW_LOCAL));
        String json = jsonCaptor.getValue();
        assertTrue(json.contains("\"completedWithoutErrors\":false"), json);
        assertTrue(json.contains("\"matched\":false"), json);
        assertTrue(json.contains("\"warehouseId\":\"202\""), json);
        assertTrue(json.contains("\"errorMessage\":\"warehouse query timeout\""), json);
        assertTrue(errorCaptor.getValue().contains("warehouseId=202"), errorCaptor.getValue());
        assertTrue(errorCaptor.getValue().contains("warehouse query timeout"), errorCaptor.getValue());
        verify(mapper, never()).markSuccess(any(), any(), any(), anyInt(), anyBoolean(), any(), any());
    }

    @Test
    void saveReportPartialFailedTruncatesCombinedErrorMessage()
    {
        WarehouseReconcileError error = new WarehouseReconcileError(201L, "x".repeat(1200));
        ReconcileReport report = new ReconcileReport("REC-87654321", WINDOW_START, WINDOW_END, NOW, 1, 0, 0,
                false, false, List.of(), List.of(error));
        when(mapper.markPartialFailed(eq(TARGET_DATE), eq(WINDOW_TYPE), eq(report.batchId()), eq(0), eq(false),
                anyString(), anyString(), eq(NOW_LOCAL))).thenReturn(1);

        repository.saveReport(TARGET_DATE, WINDOW_TYPE, report);

        verify(mapper).markPartialFailed(eq(TARGET_DATE), eq(WINDOW_TYPE), eq(report.batchId()), eq(0), eq(false),
                anyString(), argThat(message -> message != null && message.length() == 1000), eq(NOW_LOCAL));
    }

    @Test
    void saveReportFailsWhenRunningAuditRowIsMissing()
    {
        ReconcileReport report = new ReconcileReport("REC-12345678", WINDOW_START, WINDOW_END, NOW, 1, 1, 0,
                true, true, List.of(), List.of());
        when(mapper.markSuccess(eq(TARGET_DATE), eq(WINDOW_TYPE), eq(report.batchId()), anyInt(), anyBoolean(),
                anyString(), eq(NOW_LOCAL))).thenReturn(0);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> repository.saveReport(TARGET_DATE, WINDOW_TYPE, report));
        assertTrue(ex.getMessage().contains("RUNNING"), ex.getMessage());
    }

    @Test
    void saveReportPartialFailedFailsWhenRunningAuditRowIsMissing()
    {
        ReconcileReport report = new ReconcileReport("REC-12345678", WINDOW_START, WINDOW_END, NOW, 1, 0, 0,
                false, false, List.of(), List.of(new WarehouseReconcileError(201L, "timeout")));
        when(mapper.markPartialFailed(eq(TARGET_DATE), eq(WINDOW_TYPE), eq(report.batchId()), anyInt(), anyBoolean(),
                anyString(), anyString(), eq(NOW_LOCAL))).thenReturn(0);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> repository.saveReport(TARGET_DATE, WINDOW_TYPE, report));
        assertTrue(ex.getMessage().contains("RUNNING"), ex.getMessage());
    }

    @Test
    void markFailedStoresTruncatedErrorMessageAndFinishTime()
    {
        when(mapper.markFailed(eq(TARGET_DATE), eq(WINDOW_TYPE), anyString(), eq(NOW_LOCAL))).thenReturn(1);
        String longError = "x".repeat(1200);

        repository.markFailed(TARGET_DATE, WINDOW_TYPE, longError);

        verify(mapper).markFailed(eq(TARGET_DATE), eq(WINDOW_TYPE),
                argThat(message -> message != null && message.length() == 1000), eq(NOW_LOCAL));
    }

    @Test
    void findByDateReturnsDetailWithParsedReportAndShanghaiInstants()
    {
        ReconcileDiffItem diff = new ReconcileDiffItem("WAREHOUSE_ANOMALY", "INV_BALANCE", 77L, 101L, null,
                new BigDecimal("0.000000"), new BigDecimal("5.000000"), new BigDecimal("5.000000"),
                "余额仓库维度异常");
        WarehouseReconcileError error = new WarehouseReconcileError(202L, "warehouse query timeout");
        ReconcileReport report = new ReconcileReport("REC-12345678", WINDOW_START, WINDOW_END,
                Instant.parse("2026-12-28T01:11:00Z"), 2, 1, 1, false, false, List.of(diff), List.of(error));
        ReconcileAudit audit = audit(91L, ReconcileAuditRepository.STATUS_PARTIAL_FAILED);
        audit.setWindowStart(WINDOW_START_LOCAL);
        audit.setWindowEnd(WINDOW_END_LOCAL);
        audit.setBatchId("REC-12345678");
        audit.setDiffCount(1);
        audit.setMatched(false);
        audit.setErrorMessage("warehouseId=202: warehouse query timeout");
        audit.setStartedAt(NOW_LOCAL);
        audit.setFinishedAt(LocalDateTime.of(2026, 12, 28, 9, 11));
        audit.setReportJson(BoryJson.codec().toJson(report));
        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE)).thenReturn(audit);

        ReconcileAuditDetail detail = repository.findByDate(TARGET_DATE, WINDOW_TYPE);

        assertNotNull(detail);
        assertEquals(91L, detail.id());
        assertEquals(TARGET_DATE, detail.reconcileDate());
        assertEquals(WINDOW_TYPE, detail.windowType());
        assertEquals(WINDOW_START, detail.windowStart());
        assertEquals(WINDOW_END, detail.windowEnd());
        assertEquals(ReconcileAuditRepository.STATUS_PARTIAL_FAILED, detail.status());
        assertEquals("REC-12345678", detail.batchId());
        assertEquals(1, detail.diffCount());
        assertFalse(detail.matched());
        assertEquals("warehouseId=202: warehouse query timeout", detail.errorMessage());
        assertEquals(NOW, detail.startedAt());
        assertEquals(Instant.parse("2026-12-28T01:11:00Z"), detail.finishedAt());
        assertNotNull(detail.report());
        assertEquals("REC-12345678", detail.report().batchId());
        assertEquals(1, detail.report().items().size());
        assertEquals(diff, detail.report().items().get(0));
        assertEquals(1, detail.report().errors().size());
        assertEquals(error, detail.report().errors().get(0));
        verify(mapper).selectByDateAndType(TARGET_DATE, WINDOW_TYPE);
    }

    @Test
    void findByDateReturnsNullWhenAuditAbsent()
    {
        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE)).thenReturn(null);

        assertNull(repository.findByDate(TARGET_DATE, WINDOW_TYPE));
    }

    @Test
    void findByDateToleratesCorruptReportJson()
    {
        ReconcileAudit audit = audit(92L, ReconcileAuditRepository.STATUS_SUCCESS);
        audit.setWindowStart(WINDOW_START_LOCAL);
        audit.setWindowEnd(WINDOW_END_LOCAL);
        audit.setMatched(true);
        audit.setReportJson("{not-json");
        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE)).thenReturn(audit);

        ReconcileAuditDetail detail = repository.findByDate(TARGET_DATE, WINDOW_TYPE);

        assertNotNull(detail);
        assertEquals(92L, detail.id());
        assertEquals(ReconcileAuditRepository.STATUS_SUCCESS, detail.status());
        assertNull(detail.report());
    }

    @Test
    void findByDateKeepsNullReportWhenSnapshotNotYetWritten()
    {
        ReconcileAudit audit = audit(93L, ReconcileAuditRepository.STATUS_RUNNING);
        audit.setWindowStart(WINDOW_START_LOCAL);
        audit.setWindowEnd(WINDOW_END_LOCAL);
        when(mapper.selectByDateAndType(TARGET_DATE, WINDOW_TYPE)).thenReturn(audit);

        ReconcileAuditDetail detail = repository.findByDate(TARGET_DATE, WINDOW_TYPE);

        assertNotNull(detail);
        assertEquals(ReconcileAuditRepository.STATUS_RUNNING, detail.status());
        assertNull(detail.report());
    }

    @Test
    void findLatestQueriesNewestAuditOfWindowType()
    {
        ReconcileAudit audit = audit(94L, ReconcileAuditRepository.STATUS_SUCCESS);
        audit.setWindowStart(WINDOW_START_LOCAL);
        audit.setWindowEnd(WINDOW_END_LOCAL);
        when(mapper.selectLatest(WINDOW_TYPE)).thenReturn(audit);

        ReconcileAuditDetail detail = repository.findLatest(WINDOW_TYPE);

        assertNotNull(detail);
        assertEquals(94L, detail.id());
        assertEquals(TARGET_DATE, detail.reconcileDate());
        verify(mapper).selectLatest(WINDOW_TYPE);
    }

    @Test
    void findLatestReturnsNullWhenNoAuditExists()
    {
        when(mapper.selectLatest(WINDOW_TYPE)).thenReturn(null);

        assertNull(repository.findLatest(WINDOW_TYPE));
    }

    private static ReconcileAudit audit(Long id, String status)
    {
        ReconcileAudit audit = new ReconcileAudit();
        audit.setId(id);
        audit.setReconcileDate(TARGET_DATE);
        audit.setWindowType(WINDOW_TYPE);
        audit.setStatus(status);
        return audit;
    }
}
