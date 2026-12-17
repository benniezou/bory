package com.bory.gad.resource.archive;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceConversion;
import com.bory.gad.resource.archive.domain.ResourceConversionLine;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.mapper.ResourceConversionLineMapper;
import com.bory.gad.resource.archive.mapper.ResourceConversionMapper;
import com.bory.gad.resource.archive.mapper.ResourceStatusHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceVersionMapper;
import com.bory.gad.resource.archive.service.impl.ResourceConversionTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 转换单写事务守卫：建单唯一键翻译、草稿修改 CAS、提交/审核/取消审计与审核留痕，
 * 完成时目标档案/版本/状态历史/初始批次/明细及幂等键同事务落库。
 */
class ResourceConversionTxGuardTest extends ResourceArchiveGuardTestBase {

    private static final String BIZ = ResourceArchiveConstants.BIZ_CONVERSION;

    private ResourceConversionMapper conversionMapper;

    private ResourceConversionLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private ResourceBatchMapper batchMapper;

    private ResourceVersionMapper versionMapper;

    private ResourceStatusHistoryMapper statusHistoryMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceConversionTxService txService;

    @BeforeEach
    void setUp() {
        conversionMapper = mock(ResourceConversionMapper.class);
        lineMapper = mock(ResourceConversionLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        batchMapper = mock(ResourceBatchMapper.class);
        versionMapper = mock(ResourceVersionMapper.class);
        statusHistoryMapper = mock(ResourceStatusHistoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceConversionTxService(conversionMapper, lineMapper, archiveMapper, batchMapper,
                versionMapper, statusHistoryMapper, auditTrail, idempotencyGuard);
    }

    private ResourceConversion conversion(long id, long companyId, String status) {
        ResourceConversion conversion = new ResourceConversion();
        conversion.setId(id);
        conversion.setCompanyId(companyId);
        conversion.setConversionNo("GAD-RCV-000001");
        conversion.setSourceResourceId(10L);
        conversion.setSourceMode(ResourceArchiveConstants.MODE_BATCH);
        conversion.setTargetMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        conversion.setSourceQty(new BigDecimal("2"));
        conversion.setTargetQty(new BigDecimal("2"));
        conversion.setConversionReason("拆分为逐件管理");
        conversion.setStatus(status);
        conversion.setApplicantId(5L);
        return conversion;
    }

    private ResourceConversionLine line(int lineNo, long sourceResourceId, String qty) {
        ResourceConversionLine line = new ResourceConversionLine();
        line.setLineNo(lineNo);
        line.setSourceResourceId(sourceResourceId);
        line.setConvertedQty(new BigDecimal(qty));
        return line;
    }

    private ResourceArchive target(String code) {
        ResourceArchive target = new ResourceArchive();
        target.setCompanyId(1L);
        target.setCategoryId(5L);
        target.setResourceCode(code);
        target.setResourceName("打印机");
        target.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        target.setQuantity(BigDecimal.ONE);
        return target;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsConversionLinesAuditAndIdempotency() {
        ResourceConversion conversion = conversion(0L, 1L, null);
        conversion.setId(null);
        conversationIdStub(conversion, 300L);
        ResourceConversionLine line = line(1, 10L, "2");
        line.setId(9L);

        Long result = txService.create(conversion, List.of(line), operator, "k", "fp");

        assertEquals(300L, result);
        verify(conversionMapper).insert(conversion);
        assertEquals(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT, conversion.getStatus());
        assertNotNull(conversion.getCreatedAt());
        verify(lineMapper).insert(line);
        assertNull(line.getId());
        assertEquals(300L, line.getConversionId());
        assertNotNull(line.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT),
                eq(ResourceArchiveConstants.ACTION_CREATE), eq(operator), eq("拆分为逐件管理"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    private void conversationIdStub(ResourceConversion conversion, long assignedId) {
        doAnswer(invocation -> {
            invocation.<ResourceConversion>getArgument(0).setId(assignedId);
            return 1;
        }).when(conversionMapper).insert(any(ResourceConversion.class));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        ResourceConversion conversion = conversion(0L, 1L, null);
        when(conversionMapper.insert(any(ResourceConversion.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(conversion, List.of(line(1, 10L, "2")), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("转换单号已存在"));
        verify(lineMapper, never()).insert(any(ResourceConversionLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ update / submit

    @Test
    void update_rejectsStaleRow() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        ResourceConversion patch = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        when(conversionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, List.of(), true, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源转换单已被他人修改或删除"));
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ResourceConversionLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_replacesLinesAndAudits() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        ResourceConversion patch = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        ResourceConversionLine line = line(1, 10L, "4");
        line.setId(7L);
        when(conversionMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, List.of(line), true, operator, "k", "fp");

        verify(conversionMapper).update(isNull(), any());
        verify(lineMapper).delete(any());
        verify(lineMapper).insert(line);
        assertNull(line.getId());
        assertEquals(300L, line.getConversionId());
        assertNotNull(line.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT),
                eq(ResourceArchiveConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void update_skipsLinesWhenNotReplacing() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        ResourceConversion patch = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        when(conversionMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, null, false, operator, "k", "fp");

        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ResourceConversionLine.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT),
                eq(ResourceArchiveConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void submit_rejectsStaleRow() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        when(conversionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源转换单已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void submit_persistsAuditAndIdempotency() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_DRAFT);
        when(conversionMapper.update(any(), any())).thenReturn(1);

        txService.submit(current, operator, "k", "fp");

        verify(conversionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_DRAFT),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED),
                eq(ResourceArchiveConstants.ACTION_SUBMIT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ review

    @Test
    void review_rejectsStaleRow() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED);
        ResourceConversion patch = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        patch.setReviewerId(2L);
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewResult(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        when(conversionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.review(current, patch, "同意", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源转换单已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail, never()).logReview(any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void review_logsStatusAndReviewRecordForApproval() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED);
        ResourceConversion patch = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        patch.setReviewerId(2L);
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewResult(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        when(conversionMapper.update(any(), any())).thenReturn(1);

        txService.review(current, patch, "同意转换", operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED),
                eq(ResourceArchiveConstants.ACTION_REVIEW), eq(operator), eq("同意转换"));
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RCV-000001"),
                eq(ResourceArchiveConstants.DECISION_APPROVE),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED),
                eq(operator), eq("同意转换"), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void review_usesDefaultReasonWhenOpinionMissingForRejection() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED);
        ResourceConversion patch = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_REJECTED);
        patch.setReviewerId(2L);
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewResult(ResourceArchiveConstants.CONVERSION_STATUS_REJECTED);
        when(conversionMapper.update(any(), any())).thenReturn(1);

        txService.review(current, patch, null, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_REJECTED),
                eq(ResourceArchiveConstants.ACTION_REVIEW), eq(operator), eq("审核驳回"));
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RCV-000001"),
                eq(ResourceArchiveConstants.DECISION_REJECT),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_SUBMITTED),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_REJECTED),
                eq(operator), isNull(), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ complete

    @Test
    void complete_rejectsStaleRow() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        ResourceConversion patch = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_COMPLETED);
        patch.setCompletedAt(LocalDateTime.now());
        when(conversionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.complete(current, patch, List.of(target("GAD-RS-000101")),
                        List.of(new ResourceVersion()), List.of(new ResourceStatusHistory()), Arrays.asList((ResourceBatch) null),
                        List.of(line(1, 10L, "1")), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源转换单已被他人修改或删除"));
        verify(lineMapper, never()).delete(any());
        verify(archiveMapper, never()).insert(any(ResourceArchive.class));
        verify(versionMapper, never()).insert(any(ResourceVersion.class));
        verify(statusHistoryMapper, never()).insert(any(ResourceStatusHistory.class));
        verify(batchMapper, never()).insert(any(ResourceBatch.class));
        verify(lineMapper, never()).insert(any(ResourceConversionLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void complete_createsTargetsVersionsHistoriesBatchesLinesAuditAndIdempotency() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        ResourceConversion patch = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_COMPLETED);
        patch.setCompletedAt(LocalDateTime.now());
        AtomicLong ids = new AtomicLong(1000L);
        doAnswer(invocation -> {
            invocation.<ResourceArchive>getArgument(0).setId(ids.incrementAndGet());
            return 1;
        }).when(archiveMapper).insert(any(ResourceArchive.class));
        ResourceArchive first = target("GAD-RS-000101");
        ResourceArchive second = target("GAD-RS-000102");
        ResourceVersion version1 = new ResourceVersion();
        ResourceVersion version2 = new ResourceVersion();
        ResourceStatusHistory history1 = new ResourceStatusHistory();
        ResourceStatusHistory history2 = new ResourceStatusHistory();
        ResourceBatch batch = new ResourceBatch();
        batch.setBatchNo("GAD-RS-000102-B001");
        batch.setTotalQty(BigDecimal.ONE);
        batch.setAvailableQty(BigDecimal.ONE);
        ResourceConversionLine line1 = line(1, 10L, "1");
        ResourceConversionLine line2 = line(2, 10L, "1");
        when(conversionMapper.update(any(), any())).thenReturn(1);

        txService.complete(current, patch, List.of(first, second),
                List.of(version1, version2), List.of(history1, history2),
                Arrays.asList(null, batch), List.of(line1, line2), operator, "k", "fp");

        verify(conversionMapper).update(isNull(), any());
        verify(lineMapper).delete(any());
        verify(archiveMapper).insert(first);
        verify(archiveMapper).insert(second);
        assertEquals(1001L, first.getId());
        assertEquals(1002L, second.getId());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, first.getStatus());
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED, first.getOwnershipStatus());
        assertEquals(1, first.getVersionNo());
        assertEquals(2L, first.getCreatedBy());
        assertEquals(2L, first.getUpdatedBy());
        assertNotNull(first.getCreatedAt());
        assertNotNull(first.getUpdatedAt());
        verify(versionMapper).insert(version1);
        verify(versionMapper).insert(version2);
        assertNull(version1.getId());
        assertEquals(1L, version1.getCompanyId());
        assertEquals(1001L, version1.getResourceId());
        assertEquals(1, version1.getVersionNo());
        assertNull(version1.getBeforeSnapshot());
        assertEquals(ResourceArchiveConstants.DEFAULT_CONVERTED_REASON, version1.getChangeReason());
        assertEquals(ResourceArchiveConstants.CHANGE_TYPE_CONVERT, version1.getChangeType());
        assertEquals(2L, version1.getSubmitterId());
        assertNotNull(version1.getSubmittedAt());
        assertNotNull(version1.getEffectiveAt());
        assertNotNull(version1.getCreatedAt());
        assertEquals(1002L, version2.getResourceId());
        verify(statusHistoryMapper).insert(history1);
        verify(statusHistoryMapper).insert(history2);
        assertNull(history1.getId());
        assertEquals(1L, history1.getCompanyId());
        assertEquals(1001L, history1.getResourceId());
        assertNull(history1.getBeforeStatus());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, history1.getAfterStatus());
        assertEquals(ResourceArchiveConstants.DEFAULT_CONVERTED_REASON, history1.getChangeReason());
        assertEquals(ResourceArchiveConstants.SOURCE_TYPE_CONVERSION, history1.getSourceType());
        assertEquals(300L, history1.getSourceId());
        assertEquals(2L, history1.getOperatorId());
        assertNotNull(history1.getOperatedAt());
        assertNotNull(history1.getCreatedAt());
        verify(batchMapper).insert(batch);
        assertNull(batch.getId());
        assertEquals(1002L, batch.getResourceId());
        assertNotNull(batch.getCreatedAt());
        assertNotNull(batch.getUpdatedAt());
        verify(lineMapper).insert(line1);
        verify(lineMapper).insert(line2);
        assertNull(line1.getId());
        assertEquals(300L, line1.getConversionId());
        assertEquals(1001L, line1.getTargetResourceId());
        assertNotNull(line1.getCreatedAt());
        assertEquals(1002L, line2.getTargetResourceId());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_COMPLETED),
                eq(ResourceArchiveConstants.ACTION_COMPLETE), eq(operator), eq("转换完成"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ cancel

    @Test
    void cancel_rejectsStaleRow() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        when(conversionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, "需求取消", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源转换单已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_persistsAuditWithTruncatedReasonAndIdempotency() {
        ResourceConversion current = conversion(300L, 1L, ResourceArchiveConstants.CONVERSION_STATUS_APPROVED);
        String longReason = "C".repeat(600);
        when(conversionMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, longReason, operator, "k", "fp");

        verify(conversionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_APPROVED),
                eq(ResourceArchiveConstants.CONVERSION_STATUS_CANCELLED),
                eq(ResourceArchiveConstants.ACTION_CANCEL), eq(operator), eq(longReason.substring(0, 500)));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }
}
