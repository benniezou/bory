package com.bory.gad.vehicle.operation;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.operation.constants.VehicleDispatchConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleDispatch;
import com.bory.gad.vehicle.operation.mapper.VehicleDispatchMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleApplicationTxService;
import com.bory.gad.vehicle.operation.service.impl.VehicleDispatchTxService;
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
 * 派车单写事务：确认派车重叠时段防重（同车辆/同驾驶员）、关联申请状态与防重校验、
 * CAS 冲突回滚、完成/取消跨表联动用车申请、编号冲突翻译、审计与幂等键落库。
 */
class VehicleDispatchTxGuardTest extends VehicleOperationGuardTestBase {

    private static final String BIZ = VehicleDispatchConstants.BIZ_DISPATCH;

    private VehicleDispatchMapper dispatchMapper;

    private VehicleApplicationTxService applicationTxService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private VehicleDispatchTxService txService;

    @BeforeEach
    void setUp() {
        dispatchMapper = mock(VehicleDispatchMapper.class);
        applicationTxService = mock(VehicleApplicationTxService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new VehicleDispatchTxService(dispatchMapper, applicationTxService, auditTrail,
                idempotencyGuard);
        when(dispatchMapper.update(any(), any())).thenReturn(1);
        when(dispatchMapper.insert(any(VehicleDispatch.class))).thenReturn(1);
        when(dispatchMapper.selectCount(any())).thenReturn(0L);
    }

    private VehicleDispatch dispatch(long id, String status, Long applicationId) {
        VehicleDispatch dispatch = new VehicleDispatch();
        dispatch.setId(id);
        dispatch.setCompanyId(1L);
        dispatch.setSiteId(10L);
        dispatch.setDispatchNo("GAD-VDP-000001");
        dispatch.setApplicationId(applicationId);
        dispatch.setVehicleId(501L);
        dispatch.setDriverId(601L);
        dispatch.setDispatchStatus(status);
        dispatch.setPlannedDepartureAt(LocalDateTime.of(2026, 12, 20, 8, 0, 0));
        dispatch.setPlannedReturnAt(LocalDateTime.of(2026, 12, 20, 12, 0, 0));
        dispatch.setVersion(0);
        return dispatch;
    }

    private VehicleApplication application(long id, String status) {
        VehicleApplication application = new VehicleApplication();
        application.setId(id);
        application.setCompanyId(1L);
        application.setApplicationNo("GAD-VAP-000001");
        application.setApplicationStatus(status);
        return application;
    }

    @Test
    void confirm_marksDispatchConfirmedAndApplicationDispatched() {
        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, 701L));
        when(applicationTxService.selectInCompany(1L, 701L))
                .thenReturn(application(701L, "APPROVED"));

        txService.confirm(1L, 20L, operator, "k", "fp");

        verify(dispatchMapper, times(2)).selectCount(any());
        verify(dispatchMapper).update(any(), any());
        verify(applicationTxService).markDispatched(1L, 701L, 501L, 601L, 2L);
        verify(auditTrail).logStatus(1L, BIZ, 20L, StatusLog.DIM_BUSINESS,
                VehicleDispatchConstants.STATUS_DRAFT, VehicleDispatchConstants.STATUS_CONFIRMED,
                VehicleDispatchConstants.ACTION_CONFIRM, operator, null);
        verify(idempotencyGuard).record(BIZ, "k", "fp", 20L, 1L, 2L);
    }

    @Test
    void confirm_rejectsOverlappingVehicleOrDriver() {
        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, null));
        when(dispatchMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, 20L, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("同一车辆或驾驶员在重叠时间段内已被派车，不能重复派车"));
        verify(dispatchMapper, never()).update(any(), any());
        verify(applicationTxService, never()).selectInCompany(any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void confirm_rejectsMissingNonDraftOrIncompleteDispatch() {
        when(dispatchMapper.selectOne(any())).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, 20L, operator, "k", "fp"));
        assertTrue(exMissing.getMessage().contains("派车单不存在或无权访问"));

        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_CONFIRMED, null));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, 20L, operator, "k", "fp"));
        assertTrue(exStatus.getMessage().contains("仅草稿派车单可确认"));

        VehicleDispatch noTimes = dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, null);
        noTimes.setPlannedReturnAt(null);
        when(dispatchMapper.selectOne(any())).thenReturn(noTimes);
        ServiceException exTimes = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, 20L, operator, "k", "fp"));
        assertTrue(exTimes.getMessage().contains("确认派车前必须填写计划出发时间和计划返回时间"));

        VehicleDispatch badWindow = dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, null);
        badWindow.setPlannedReturnAt(badWindow.getPlannedDepartureAt());
        when(dispatchMapper.selectOne(any())).thenReturn(badWindow);
        ServiceException exWindow = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, 20L, operator, "k", "fp"));
        assertTrue(exWindow.getMessage().contains("计划返回时间必须晚于计划出发时间"));
        verify(dispatchMapper, never()).update(any(), any());
    }

    @Test
    void confirm_rejectsMissingOrUnapprovedApplication() {
        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, 701L));
        when(applicationTxService.selectInCompany(1L, 701L)).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, 20L, operator, "k", "fp"));
        assertTrue(exMissing.getMessage().contains("关联用车申请不存在或无权访问"));

        when(applicationTxService.selectInCompany(1L, 701L)).thenReturn(application(701L, "SUBMITTED"));
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, 20L, operator, "k", "fp"));
        assertTrue(exStatus.getMessage().contains("关联用车申请状态不是已审核通过，不能派车，当前状态：SUBMITTED"));
        verify(dispatchMapper, never()).update(any(), any());
        verify(applicationTxService, never()).markDispatched(any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsDuplicateActiveDispatchForSameApplication() {
        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, 701L));
        when(dispatchMapper.selectCount(any())).thenReturn(0L, 1L);
        when(applicationTxService.selectInCompany(1L, 701L))
                .thenReturn(application(701L, "APPROVED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(1L, 20L, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("该用车申请已存在有效派车单，不能重复派车"));
        verify(dispatchMapper, never()).update(any(), any());
        verify(applicationTxService, never()).markDispatched(any(), any(), any(), any(), any());
    }

    @Test
    void confirm_casFailureSkipsApplicationLinkAuditAndIdempotency() {
        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, 701L));
        when(applicationTxService.selectInCompany(1L, 701L))
                .thenReturn(application(701L, "APPROVED"));
        when(dispatchMapper.update(any(), any())).thenReturn(0);

        assertThrows(ServiceException.class, () -> txService.confirm(1L, 20L, operator, "k", "fp"));

        verify(applicationTxService, never()).markDispatched(any(), any(), any(), any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void complete_requiresReturnedAndCompletesLinkedApplication() {
        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_IN_PROGRESS, 701L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.complete(1L, 20L, operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("仅已归还的派车单可完成"));
        verify(dispatchMapper, never()).update(any(), any());

        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_RETURNED, 701L));

        txService.complete(1L, 20L, operator, "k", "fp");

        verify(dispatchMapper).update(any(), any());
        verify(applicationTxService).completeDispatchedIfAny(1L, 701L);
        verify(auditTrail).logStatus(1L, BIZ, 20L, StatusLog.DIM_BUSINESS,
                VehicleDispatchConstants.STATUS_RETURNED, VehicleDispatchConstants.STATUS_COMPLETED,
                VehicleDispatchConstants.ACTION_COMPLETE, operator, null);
        verify(idempotencyGuard).record(BIZ, "k", "fp", 20L, 1L, 2L);
    }

    @Test
    void cancel_confirmedDispatchRevertsLinkedApplication() {
        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_CONFIRMED, 701L));

        txService.cancel(1L, 20L, "计划变更", operator, "k", "fp");

        verify(dispatchMapper).update(any(), any());
        verify(applicationTxService).revertDispatched(1L, 701L);
        verify(auditTrail).logStatus(1L, BIZ, 20L, StatusLog.DIM_BUSINESS,
                VehicleDispatchConstants.STATUS_CONFIRMED, VehicleDispatchConstants.STATUS_CANCELLED,
                VehicleDispatchConstants.ACTION_CANCEL, operator, "计划变更");
        verify(idempotencyGuard).record(BIZ, "k", "fp", 20L, 1L, 2L);
    }

    @Test
    void cancel_draftDispatchDoesNotRevertApplicationAndRejectsClosedStatus() {
        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, 701L));

        txService.cancel(1L, 20L, null, operator, "k", "fp");

        verify(applicationTxService, never()).revertDispatched(any(), any());
        verify(auditTrail).logStatus(1L, BIZ, 20L, StatusLog.DIM_BUSINESS,
                VehicleDispatchConstants.STATUS_DRAFT, VehicleDispatchConstants.STATUS_CANCELLED,
                VehicleDispatchConstants.ACTION_CANCEL, operator, null);

        when(dispatchMapper.selectOne(any())).thenReturn(dispatch(20L, VehicleDispatchConstants.STATUS_RETURNED, 701L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(1L, 20L, "取消", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("当前状态不可取消"));
    }

    @Test
    void create_insertsAuditsAndRecordsIdempotency() {
        VehicleDispatch dispatch = dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, null);
        dispatch.setCompanyId(1L);

        Long id = txService.create(dispatch, operator, "k", "fp");

        assertEquals(20L, id);
        assertNotNull(dispatch.getCreatedAt());
        assertNotNull(dispatch.getUpdatedAt());
        verify(dispatchMapper).insert(any(VehicleDispatch.class));
        verify(auditTrail).logStatus(1L, BIZ, 20L, StatusLog.DIM_BUSINESS, null,
                VehicleDispatchConstants.STATUS_DRAFT, VehicleDispatchConstants.ACTION_CREATE, operator, null);
        verify(idempotencyGuard).record(BIZ, "k", "fp", 20L, 1L, 2L);
    }

    @Test
    void create_duplicateKeyTranslatedToServiceException() {
        when(dispatchMapper.insert(any(VehicleDispatch.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        VehicleDispatch dispatch = dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(dispatch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("派车单编号已存在"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void updateDraft_successAuditsAndRecordsIdempotency() {
        VehicleDispatch current = dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, null);
        VehicleDispatch patch = dispatch(20L, null, null);

        txService.updateDraft(1L, current, patch, operator, "k", "fp");

        verify(dispatchMapper).update(any(), any());
        verify(auditTrail).logStatus(1L, BIZ, 20L, StatusLog.DIM_BUSINESS,
                VehicleDispatchConstants.STATUS_DRAFT, VehicleDispatchConstants.STATUS_DRAFT,
                VehicleDispatchConstants.ACTION_UPDATE, operator, null);
        verify(idempotencyGuard).record(BIZ, "k", "fp", 20L, 1L, 2L);
    }

    @Test
    void updateDraft_casFailureSkipsAudit() {
        when(dispatchMapper.update(any(), any())).thenReturn(0);
        VehicleDispatch current = dispatch(20L, VehicleDispatchConstants.STATUS_DRAFT, null);

        assertThrows(ServiceException.class,
                () -> txService.updateDraft(1L, current, dispatch(20L, null, null), operator, "k", "fp"));

        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void transition_casFailureSkipsAuditAndSuccessTruncatesReason() {
        when(dispatchMapper.update(any(), any())).thenReturn(0);
        VehicleDispatch patch = dispatch(20L, VehicleDispatchConstants.STATUS_IN_PROGRESS, null);

        assertThrows(ServiceException.class, () -> txService.transition(1L, 20L,
                VehicleDispatchConstants.STATUS_CONFIRMED, patch, VehicleDispatchConstants.ACTION_START, null,
                operator, "k", "fp"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());

        when(dispatchMapper.update(any(), any())).thenReturn(1);
        StringBuilder longReason = new StringBuilder();
        for (int i = 0; i < 600; i++) {
            longReason.append('x');
        }
        txService.transition(1L, 20L, VehicleDispatchConstants.STATUS_DRAFT, patch,
                VehicleDispatchConstants.ACTION_CANCEL, longReason.toString(), operator, "k2", "fp2");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(20L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleDispatchConstants.STATUS_DRAFT), eq(VehicleDispatchConstants.STATUS_IN_PROGRESS),
                eq(VehicleDispatchConstants.ACTION_CANCEL), eq(operator), reasonCaptor.capture());
        assertEquals(500, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(BIZ, "k2", "fp2", 20L, 1L, 2L);
    }
}
