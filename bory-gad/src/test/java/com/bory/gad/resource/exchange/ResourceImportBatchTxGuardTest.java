package com.bory.gad.resource.exchange;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.mapper.ResourceStatusHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceVersionMapper;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceImportBatch;
import com.bory.gad.resource.exchange.domain.ResourceImportLine;
import com.bory.gad.resource.exchange.mapper.ResourceImportBatchMapper;
import com.bory.gad.resource.exchange.mapper.ResourceImportLineMapper;
import com.bory.gad.resource.exchange.service.impl.ResourceImportBatchTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 导入批次写事务守卫：批次/明细/预检/确认建档（资源主档、版本、状态历史、批次扩展、明细回写）/
 * 取消的 CAS 拦截、唯一键冲突翻译、对账快照、审计与幂等键同事务落库。
 */
class ResourceImportBatchTxGuardTest extends ResourceExchangeGuardTestBase {

    private static final String BIZ = ExchangeConstants.BIZ_IMPORT;

    private ResourceImportBatchMapper batchMapper;

    private ResourceImportLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private ResourceBatchMapper batchResourceMapper;

    private ResourceVersionMapper versionMapper;

    private ResourceStatusHistoryMapper statusHistoryMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceImportBatchTxService txService;

    @BeforeEach
    void setUp() {
        batchMapper = mock(ResourceImportBatchMapper.class);
        lineMapper = mock(ResourceImportLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        batchResourceMapper = mock(ResourceBatchMapper.class);
        versionMapper = mock(ResourceVersionMapper.class);
        statusHistoryMapper = mock(ResourceStatusHistoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceImportBatchTxService(batchMapper, lineMapper, archiveMapper,
                batchResourceMapper, versionMapper, statusHistoryMapper, auditTrail, idempotencyGuard);
    }

    private ResourceImportBatch batch(long id, String status) {
        ResourceImportBatch batch = new ResourceImportBatch();
        batch.setId(id);
        batch.setCompanyId(1L);
        batch.setBatchNo("GAD-RIM-000001");
        batch.setImportType("BATCH");
        batch.setFileName("assets.xlsx");
        batch.setStatus(status);
        batch.setValidRows(2);
        batch.setErrorRows(0);
        return batch;
    }

    private ResourceImportLine line(long id, int rowNo) {
        ResourceImportLine line = new ResourceImportLine();
        line.setId(id);
        line.setRowNo(rowNo);
        line.setIdempotencyKey("line-" + rowNo);
        line.setRawData("{}");
        return line;
    }

    private ResourceArchive resource(String code, String name) {
        ResourceArchive resource = new ResourceArchive();
        resource.setCompanyId(1L);
        resource.setCategoryId(5L);
        resource.setResourceCode(code);
        resource.setResourceName(name);
        resource.setManagementMode("BATCH");
        resource.setQuantity(new BigDecimal("3"));
        resource.setUnitCode("台");
        resource.setAcquisitionType("PURCHASE");
        resource.setManagerDeptId(30L);
        resource.setStatus("AVAILABLE");
        resource.setOwnershipStatus("UNASSIGNED");
        resource.setVersionNo(1);
        resource.setCreatedBy(2L);
        resource.setUpdatedBy(2L);
        return resource;
    }

    private ResourceVersion version() {
        ResourceVersion version = new ResourceVersion();
        version.setVersionNo(1);
        version.setChangeType("CREATE");
        version.setChangeReason("导入建档");
        version.setAfterSnapshot("{}");
        version.setSubmitterId(2L);
        return version;
    }

    private ResourceStatusHistory history() {
        ResourceStatusHistory history = new ResourceStatusHistory();
        history.setBeforeStatus(null);
        history.setAfterStatus("AVAILABLE");
        history.setChangeReason("导入建档");
        history.setSourceType("IMPORT");
        history.setOperatorId(2L);
        return history;
    }

    private ResourceBatch batchExtension() {
        ResourceBatch batch = new ResourceBatch();
        batch.setBatchNo("GAD-RS-000001-B001");
        batch.setTotalQty(new BigDecimal("3"));
        batch.setAvailableQty(new BigDecimal("3"));
        batch.setAssignedQty(BigDecimal.ZERO);
        batch.setBorrowedQty(BigDecimal.ZERO);
        batch.setMaintenanceQty(BigDecimal.ZERO);
        batch.setScrappedQty(BigDecimal.ZERO);
        batch.setUnitCode("台");
        batch.setVersionNo(0L);
        return batch;
    }

    @Test
    void create_persistsBatchLinesAuditAndIdempotency() {
        ResourceImportBatch batch = batch(0L, "READY");
        batch.setId(null);
        batch.setCreatedAt(LocalDateTime.of(2000, 1, 1, 0, 0));
        ResourceImportLine line = line(55L, 1);
        line.setDuplicateResourceId(900L);
        line.setCreatedResourceId(901L);
        line.setImportedAt(LocalDateTime.of(2000, 1, 1, 0, 0));
        doAnswer(inv -> {
            inv.<ResourceImportBatch>getArgument(0).setId(100L);
            return 1;
        }).when(batchMapper).insert(any(ResourceImportBatch.class));

        Long result = txService.create(batch, List.of(line), operator, "k", "fp");

        assertEquals(100L, result);
        assertEquals(ExchangeConstants.IMPORT_STATUS_UPLOADED, batch.getStatus());
        assertEquals(1, batch.getTotalRows());
        assertEquals(0, batch.getValidRows());
        assertEquals(0, batch.getErrorRows());
        assertEquals(0, batch.getSuccessRows());
        assertEquals(2L, batch.getOperatorId());
        assertTrue(batch.getCreatedAt().getYear() > 2000);
        verify(batchMapper).insert(batch);
        verify(lineMapper).insert(line);
        assertNull(line.getId());
        assertEquals(100L, line.getBatchId());
        assertEquals(ExchangeConstants.LINE_STATUS_PENDING, line.getStatus());
        assertNull(line.getDuplicateResourceId());
        assertNull(line.getCreatedResourceId());
        assertNull(line.getImportedAt());
        assertNotNull(line.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq(ExchangeConstants.IMPORT_STATUS_UPLOADED),
                eq(ExchangeConstants.ACTION_CREATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(100L), eq(1L), eq(2L));
    }

    @Test
    void create_defaultsTotalRowsWhenLinesNull() {
        ResourceImportBatch batch = batch(0L, "UPLOADED");
        batch.setId(null);
        doAnswer(inv -> {
            inv.<ResourceImportBatch>getArgument(0).setId(101L);
            return 1;
        }).when(batchMapper).insert(any(ResourceImportBatch.class));

        Long result = txService.create(batch, null, operator, "k", "fp");

        assertEquals(101L, result);
        assertEquals(0, batch.getTotalRows());
        verify(lineMapper, never()).insert(any(ResourceImportLine.class));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(101L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateBatchNoException() {
        ResourceImportBatch batch = batch(0L, "UPLOADED");
        when(batchMapper.insert(any(ResourceImportBatch.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(batch, List.of(line(1L, 1)), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("导入批次号已存在"));
        verify(lineMapper, never()).insert(any(ResourceImportLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void replaceLines_replacesAllLinesAndAudits() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_ERROR);
        ResourceImportLine line = line(999L, 2);
        line.setStatus(ExchangeConstants.LINE_STATUS_VALID);
        when(batchMapper.update(isNull(), any())).thenReturn(1);

        txService.replaceLines(current, List.of(line), operator, "k", "fp");

        verify(batchMapper).update(isNull(), any());
        verify(lineMapper).delete(any());
        verify(lineMapper).insert(line);
        assertNull(line.getId());
        assertEquals(100L, line.getBatchId());
        assertEquals(ExchangeConstants.LINE_STATUS_PENDING, line.getStatus());
        assertNull(line.getDuplicateResourceId());
        assertNull(line.getCreatedResourceId());
        assertNull(line.getImportedAt());
        assertNotNull(line.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS),
                eq(ExchangeConstants.IMPORT_STATUS_ERROR), eq(ExchangeConstants.IMPORT_STATUS_ERROR),
                eq(ExchangeConstants.ACTION_REPLACE_LINES), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(100L), eq(1L), eq(2L));
    }

    @Test
    void replaceLines_rejectsStaleStatus() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.replaceLines(current, List.of(line(1L, 1)), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源导入批次已被他人修改或删除"));
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ResourceImportLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void precheck_updatesBatchAndLinesWithAudit() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_UPLOADED);
        ResourceImportLine line = line(201L, 1);
        line.setStatus(ExchangeConstants.LINE_STATUS_VALID);
        line.setNormalizedData("{\"resourceName\":\"笔记本\"}");
        line.setValidationResult("{\"valid\":true}");
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.update(isNull(), any())).thenReturn(1);

        txService.precheck(current, List.of(line), 1, 0, ExchangeConstants.IMPORT_STATUS_READY,
                operator, "k", "fp");

        verify(batchMapper).update(isNull(), any());
        verify(lineMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS),
                eq(ExchangeConstants.IMPORT_STATUS_UPLOADED), eq(ExchangeConstants.IMPORT_STATUS_READY),
                eq(ExchangeConstants.ACTION_PRECHECK), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(100L), eq(1L), eq(2L));
    }

    @Test
    void precheck_rejectsStaleBatch() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.precheck(current, List.of(line(201L, 1)), 1, 0,
                        ExchangeConstants.IMPORT_STATUS_READY, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源导入批次已被他人修改或删除"));
        verify(lineMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void precheck_rejectsStaleLine() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.precheck(current, List.of(line(201L, 1)), 1, 0,
                        ExchangeConstants.IMPORT_STATUS_READY, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源导入明细已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_createsArchivesVersionsHistoriesBatchAndReconciliation() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_READY);
        current.setValidRows(2);
        current.setErrorRows(0);
        ResourceImportLine line1 = line(201L, 1);
        ResourceImportLine line2 = line(202L, 2);
        ResourceArchive resource1 = resource("GAD-RS-000001", "笔记本电脑");
        ResourceArchive resource2 = resource("GAD-RS-000002", "投影仪");
        resource1.setId(777L);
        ResourceVersion version1 = version();
        ResourceVersion version2 = version();
        ResourceStatusHistory history1 = history();
        ResourceStatusHistory history2 = history();
        ResourceBatch extension = batchExtension();
        ResourceImportBatchTxService.ConfirmItem item1 = new ResourceImportBatchTxService.ConfirmItem(
                line1, resource1, version1, history1, extension);
        ResourceImportBatchTxService.ConfirmItem item2 = new ResourceImportBatchTxService.ConfirmItem(
                line2, resource2, version2, history2, null);
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        AtomicLong archiveIds = new AtomicLong(500L);
        doAnswer(inv -> {
            inv.<ResourceArchive>getArgument(0).setId(archiveIds.getAndIncrement());
            return 1;
        }).when(archiveMapper).insert(any(ResourceArchive.class));

        txService.confirm(current, List.of(item1, item2), operator, "k", "fp");

        verify(batchMapper, times(3)).update(isNull(), any());
        verify(archiveMapper).insert(resource1);
        verify(archiveMapper).insert(resource2);
        assertEquals(500L, resource1.getId());
        assertEquals(501L, resource2.getId());

        verify(versionMapper).insert(version1);
        verify(versionMapper).insert(version2);
        assertEquals(500L, version1.getResourceId());
        assertEquals(1L, version1.getCompanyId());
        assertEquals(501L, version2.getResourceId());
        assertNotNull(version1.getSubmittedAt());
        assertNotNull(version1.getEffectiveAt());
        assertNotNull(version1.getCreatedAt());

        verify(statusHistoryMapper).insert(history1);
        verify(statusHistoryMapper).insert(history2);
        assertEquals(500L, history1.getResourceId());
        assertEquals(100L, history1.getSourceId());
        assertEquals(2L, history1.getOperatorId());
        assertNotNull(history1.getOperatedAt());
        assertNotNull(history1.getCreatedAt());
        assertEquals(501L, history2.getResourceId());
        assertEquals(100L, history2.getSourceId());

        verify(batchResourceMapper).insert(extension);
        assertEquals(500L, extension.getResourceId());
        assertNotNull(extension.getCreatedAt());
        assertNotNull(extension.getUpdatedAt());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<ResourceImportBatch>> batchWrappers = ArgumentCaptor.forClass(Wrapper.class);
        verify(batchMapper, times(3)).update(isNull(), batchWrappers.capture());
        LambdaUpdateWrapper<ResourceImportBatch> completedWrapper =
                (LambdaUpdateWrapper<ResourceImportBatch>) batchWrappers.getAllValues().get(2);
        Collection<Object> batchParams = completedWrapper.getParamNameValuePairs().values();
        assertTrue(batchParams.contains(ExchangeConstants.IMPORT_STATUS_COMPLETED));
        assertTrue(batchParams.contains(2));
        assertTrue(batchParams.stream().anyMatch(v -> v instanceof String s
                && s.contains("\"successRows\":2") && s.contains("\"validRows\":2") && s.contains("\"errorRows\":0")));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<ResourceImportLine>> lineWrappers = ArgumentCaptor.forClass(Wrapper.class);
        verify(lineMapper, times(2)).update(isNull(), lineWrappers.capture());
        LambdaUpdateWrapper<ResourceImportLine> firstLineWrapper =
                (LambdaUpdateWrapper<ResourceImportLine>) lineWrappers.getAllValues().get(0);
        assertTrue(firstLineWrapper.getParamNameValuePairs().values().contains(500L));
        assertTrue(firstLineWrapper.getParamNameValuePairs().values()
                .contains(ExchangeConstants.LINE_STATUS_IMPORTED));

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS),
                eq(ExchangeConstants.IMPORT_STATUS_READY), eq(ExchangeConstants.IMPORT_STATUS_COMPLETED),
                eq(ExchangeConstants.ACTION_CONFIRM), eq(operator), eq(ExchangeConstants.IMPORT_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(100L), eq(1L), eq(2L));
    }

    @Test
    void confirm_rejectsStaleReadyStatus() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_READY);
        ResourceImportBatchTxService.ConfirmItem item = new ResourceImportBatchTxService.ConfirmItem(
                line(201L, 1), resource("GAD-RS-000001", "笔记本"), version(), history(), null);
        when(batchMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(item), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源导入批次已被他人修改或删除"));
        verify(archiveMapper, never()).insert(any(ResourceArchive.class));
        verify(versionMapper, never()).insert(any(ResourceVersion.class));
        verify(statusHistoryMapper, never()).insert(any(ResourceStatusHistory.class));
        verify(batchResourceMapper, never()).insert(any(ResourceBatch.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_translatesDuplicateResourceCodeException() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_READY);
        ResourceImportBatchTxService.ConfirmItem item = new ResourceImportBatchTxService.ConfirmItem(
                line(201L, 1), resource("GAD-RS-000001", "笔记本"), version(), history(), batchExtension());
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(archiveMapper.insert(any(ResourceArchive.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(item), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("资源编码已存在"));
        verify(versionMapper, never()).insert(any(ResourceVersion.class));
        verify(statusHistoryMapper, never()).insert(any(ResourceStatusHistory.class));
        verify(batchResourceMapper, never()).insert(any(ResourceBatch.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_transitionsWithAuditAndIdempotency() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_READY);
        when(batchMapper.update(isNull(), any())).thenReturn(1);

        txService.cancel(current, "重复上传", operator, "k", "fp");

        verify(batchMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS),
                eq(ExchangeConstants.IMPORT_STATUS_READY), eq(ExchangeConstants.IMPORT_STATUS_CANCELLED),
                eq(ExchangeConstants.ACTION_CANCEL), eq(operator), eq("重复上传"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(100L), eq(1L), eq(2L));
    }

    @Test
    void cancel_rejectsStaleStatus() {
        ResourceImportBatch current = batch(100L, ExchangeConstants.IMPORT_STATUS_READY);
        when(batchMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, null, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源导入批次已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
