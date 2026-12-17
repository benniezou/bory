package com.bory.gad.vehicle.operation;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.operation.constants.VehicleApplicationConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleApplicationReview;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationMapper;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationReviewMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleApplicationTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用车申请写事务：新建/草稿更新/状态流转 CAS、审核记录落库与同级别唯一冲突翻译、
 * 审计原因截断，以及派车联动（markDispatched / completeDispatchedIfAny / revertDispatched）。
 */
class VehicleApplicationTxGuardTest extends VehicleOperationGuardTestBase {

    private static final String BIZ = VehicleApplicationConstants.BIZ_APPLICATION;

    private VehicleApplicationMapper applicationMapper;

    private VehicleApplicationReviewMapper reviewMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private VehicleApplicationTxService txService;

    @BeforeEach
    void setUp() {
        applicationMapper = mock(VehicleApplicationMapper.class);
        reviewMapper = mock(VehicleApplicationReviewMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new VehicleApplicationTxService(applicationMapper, reviewMapper, auditTrail,
                idempotencyGuard);
        when(applicationMapper.update(any(), any())).thenReturn(1);
        when(applicationMapper.insert(any(VehicleApplication.class))).thenReturn(1);
        when(reviewMapper.insert(any(VehicleApplicationReview.class))).thenReturn(1);
    }

    private VehicleApplication application(long id, String status) {
        VehicleApplication application = new VehicleApplication();
        application.setId(id);
        application.setCompanyId(1L);
        application.setSiteId(10L);
        application.setApplicationNo("GAD-VAP-000001");
        application.setApplicantId(2L);
        application.setApplicantName("user-2");
        application.setApplicationType(VehicleApplicationConstants.TYPE_OFFICIAL);
        application.setApplicationStatus(status);
        application.setVersion(0);
        return application;
    }

    @Test
    void create_insertsAuditsAndRecordsIdempotency() {
        VehicleApplication application = application(10L, VehicleApplicationConstants.STATUS_DRAFT);

        Long result = txService.create(application, operator, "k", "fp");

        assertEquals(10L, result);
        assertNotNull(application.getCreatedAt());
        assertNotNull(application.getUpdatedAt());
        verify(applicationMapper).insert(any(VehicleApplication.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(VehicleApplicationConstants.STATUS_DRAFT), eq(VehicleApplicationConstants.ACTION_CREATE),
                eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 10L, 1L, 2L);
    }

    @Test
    void create_duplicateKeyTranslated() {
        when(applicationMapper.insert(any(VehicleApplication.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        VehicleApplication application = application(10L, VehicleApplicationConstants.STATUS_DRAFT);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(application, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("用车申请编号已存在"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void updateDraft_casFailureAndSuccess() {
        VehicleApplication current = application(10L, VehicleApplicationConstants.STATUS_DRAFT);
        VehicleApplication patch = application(10L, VehicleApplicationConstants.STATUS_DRAFT);
        patch.setSiteId(11L);
        patch.setUpdatedBy(2L);

        when(applicationMapper.update(any(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.updateDraft(1L, current, patch, operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(applicationMapper.update(any(), any())).thenReturn(1);
        txService.updateDraft(1L, current, patch, operator, "k", "fp");

        verify(applicationMapper, times(2)).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleApplicationConstants.STATUS_DRAFT), eq(VehicleApplicationConstants.STATUS_DRAFT),
                eq(VehicleApplicationConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 10L, 1L, 2L);
    }

    @Test
    void transition_casFailureSkipsAuditAndTruncatesReason() {
        VehicleApplication patch = new VehicleApplication();
        patch.setApplicationStatus(VehicleApplicationConstants.STATUS_CANCELLED);
        patch.setUpdatedBy(2L);

        when(applicationMapper.update(any(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.transition(1L, 10L, VehicleApplicationConstants.STATUS_DRAFT, patch,
                        VehicleApplicationConstants.ACTION_CANCEL, "取消", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(applicationMapper.update(any(), any())).thenReturn(1);
        StringBuilder longReason = new StringBuilder();
        for (int i = 0; i < 600; i++) {
            longReason.append('x');
        }
        txService.transition(1L, 10L, VehicleApplicationConstants.STATUS_DRAFT, patch,
                VehicleApplicationConstants.ACTION_CANCEL, longReason.toString(), operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleApplicationConstants.STATUS_DRAFT), eq(VehicleApplicationConstants.STATUS_CANCELLED),
                eq(VehicleApplicationConstants.ACTION_CANCEL), eq(operator), reasonCaptor.capture());
        assertEquals(500, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 10L, 1L, 2L);
    }

    @Test
    void review_insertsReviewAndAudits() {
        VehicleApplication current = application(10L, VehicleApplicationConstants.STATUS_SUBMITTED);
        LocalDateTime reviewedAt = LocalDateTime.of(2026, 12, 20, 10, 0, 0);
        VehicleApplication patch = new VehicleApplication();
        patch.setApplicationStatus(VehicleApplicationConstants.STATUS_APPROVED);
        patch.setReviewLevel(1);
        patch.setReviewResult(VehicleApplicationConstants.REVIEW_APPROVED);
        patch.setReviewComment("同意");
        patch.setReviewedBy(2L);
        patch.setReviewedAt(reviewedAt);
        patch.setUpdatedBy(2L);
        VehicleApplicationReview review = new VehicleApplicationReview();
        review.setCompanyId(1L);
        review.setApplicationId(10L);
        review.setReviewLevel(1);
        review.setReviewerId(2L);
        review.setReviewerName("user-2");
        review.setReviewResult(VehicleApplicationConstants.REVIEW_APPROVED);
        review.setReviewComment("同意");
        review.setReviewedAt(reviewedAt);

        txService.review(1L, current, patch, review, operator, "k", "fp");

        verify(applicationMapper).update(isNull(), any());
        verify(reviewMapper).insert(any(VehicleApplicationReview.class));
        assertNotNull(review.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleApplicationConstants.STATUS_SUBMITTED), eq(VehicleApplicationConstants.STATUS_APPROVED),
                eq(VehicleApplicationConstants.ACTION_REVIEW), eq(operator), eq("同意"));
        verify(idempotencyGuard).record(BIZ, "k", "fp", 10L, 1L, 2L);
    }

    @Test
    void review_duplicateLevelTranslated() {
        when(reviewMapper.insert(any(VehicleApplicationReview.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        VehicleApplication current = application(10L, VehicleApplicationConstants.STATUS_SUBMITTED);
        VehicleApplication patch = new VehicleApplication();
        patch.setApplicationStatus(VehicleApplicationConstants.STATUS_UNDER_REVIEW);
        patch.setReviewLevel(1);
        patch.setReviewResult(VehicleApplicationConstants.REVIEW_PENDING);
        patch.setReviewLevel(1);
        patch.setReviewedBy(2L);
        patch.setUpdatedBy(2L);
        VehicleApplicationReview review = new VehicleApplicationReview();
        review.setApplicationId(10L);
        review.setReviewLevel(1);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.review(1L, current, patch, review, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("该审核级别的审核记录已存在"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void markDispatched_updatesAuditsAndRejectsInvalidState() {
        when(applicationMapper.selectOne(any())).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> txService.markDispatched(1L, 10L, 501L, 601L, 2L));
        assertTrue(exMissing.getMessage().contains("关联用车申请不存在或无权访问"));

        when(applicationMapper.selectOne(any()))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_SUBMITTED));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> txService.markDispatched(1L, 10L, 501L, 601L, 2L));
        assertTrue(exStatus.getMessage().contains("仅已通过的用车申请可派车，当前状态：SUBMITTED"));
        verify(applicationMapper, never()).update(any(), any());

        when(applicationMapper.selectOne(any()))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_APPROVED));

        txService.markDispatched(1L, 10L, 501L, 601L, 2L);

        verify(applicationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleApplicationConstants.STATUS_APPROVED),
                eq(VehicleApplicationConstants.STATUS_DISPATCHED),
                eq(VehicleApplicationConstants.ACTION_DISPATCH), eq(operator), isNull());
    }

    @Test
    void completeDispatchedIfAny_skipsAndCompletes() {
        txService.completeDispatchedIfAny(null, 10L);
        txService.completeDispatchedIfAny(1L, null);
        verify(applicationMapper, never()).selectOne(any());
        verify(applicationMapper, never()).update(any(), any());

        when(applicationMapper.selectOne(any()))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_COMPLETED));
        txService.completeDispatchedIfAny(1L, 10L);
        verify(applicationMapper, times(1)).selectOne(any());
        verify(applicationMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());

        when(applicationMapper.selectOne(any()))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_DISPATCHED));
        txService.completeDispatchedIfAny(1L, 10L);

        verify(applicationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleApplicationConstants.STATUS_DISPATCHED),
                eq(VehicleApplicationConstants.STATUS_COMPLETED),
                eq(VehicleApplicationConstants.ACTION_COMPLETE), eq(operator), isNull());

        when(applicationMapper.update(any(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.completeDispatchedIfAny(1L, 10L));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    @Test
    void revertDispatched_revertsAndRejectsInvalidState() {
        txService.revertDispatched(1L, null);
        verify(applicationMapper, never()).selectOne(any());
        verify(applicationMapper, never()).update(any(), any());

        when(applicationMapper.selectOne(any())).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> txService.revertDispatched(1L, 10L));
        assertTrue(exMissing.getMessage().contains("关联用车申请不存在或无权访问"));

        when(applicationMapper.selectOne(any()))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_APPROVED));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> txService.revertDispatched(1L, 10L));
        assertTrue(exStatus.getMessage().contains("关联用车申请当前状态不可撤销派车，当前状态：APPROVED"));
        verify(applicationMapper, never()).update(any(), any());

        when(applicationMapper.selectOne(any()))
                .thenReturn(application(10L, VehicleApplicationConstants.STATUS_DISPATCHED));
        txService.revertDispatched(1L, 10L);

        verify(applicationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleApplicationConstants.STATUS_DISPATCHED),
                eq(VehicleApplicationConstants.STATUS_APPROVED),
                eq(VehicleApplicationConstants.ACTION_REVERT), eq(operator), eq("撤销派车释放车辆与驾驶员"));

        when(applicationMapper.update(any(), any())).thenReturn(0);
        ServiceException exConflict = assertThrows(ServiceException.class,
                () -> txService.revertDispatched(1L, 10L));
        assertTrue(exConflict.getMessage().contains("已被他人修改或删除"));
    }
}
