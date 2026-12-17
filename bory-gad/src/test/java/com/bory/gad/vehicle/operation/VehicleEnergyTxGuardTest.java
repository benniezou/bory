package com.bory.gad.vehicle.operation;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.vehicle.operation.constants.VehicleEnergyConstants;
import com.bory.gad.vehicle.operation.domain.VehicleEnergyRecord;
import com.bory.gad.vehicle.operation.mapper.VehicleEnergyRecordMapper;
import com.bory.gad.vehicle.operation.service.impl.VehicleEnergyTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 能源补给记录写事务：编号/外部流水冲突翻译、草稿更新 CAS、状态 CAS 冲突跳过审计与幂等、
 * 审计原因截断至 500 字符。
 */
class VehicleEnergyTxGuardTest extends VehicleOperationGuardTestBase {

    private static final String BIZ = VehicleEnergyConstants.BIZ_ENERGY;

    private VehicleEnergyRecordMapper energyMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private VehicleEnergyTxService txService;

    @BeforeEach
    void setUp() {
        energyMapper = mock(VehicleEnergyRecordMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new VehicleEnergyTxService(energyMapper, auditTrail, idempotencyGuard);
        when(energyMapper.update(any(), any())).thenReturn(1);
        when(energyMapper.insert(any(VehicleEnergyRecord.class))).thenReturn(1);
    }

    private VehicleEnergyRecord record(long id, long companyId, String status) {
        VehicleEnergyRecord record = new VehicleEnergyRecord();
        record.setId(id);
        record.setCompanyId(companyId);
        record.setSiteId(10L);
        record.setVehicleId(501L);
        record.setEnergyRecordNo("GAD-VEN-000001");
        record.setEnergyType(VehicleEnergyConstants.ENERGY_DIESEL);
        record.setSupplyAt(LocalDateTime.of(2026, 12, 20, 9, 0, 0));
        record.setQuantity(new BigDecimal("40"));
        record.setTotalAmount(new BigDecimal("300"));
        record.setCurrencyCode("CNY");
        record.setSourceType(VehicleEnergyConstants.SOURCE_MANUAL);
        record.setRecordStatus(status);
        record.setRecordedBy(100L);
        return record;
    }

    @Test
    void create_insertsAuditsAndRecordsIdempotency() {
        VehicleEnergyRecord record = record(60L, 1L, VehicleEnergyConstants.STATUS_CONFIRMED);

        Long result = txService.create(record, operator, "k", "fp");

        assertEquals(60L, result);
        assertNotNull(record.getCreatedAt());
        verify(energyMapper).insert(any(VehicleEnergyRecord.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(60L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(VehicleEnergyConstants.STATUS_CONFIRMED), eq(VehicleEnergyConstants.ACTION_CREATE),
                eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 60L, 1L, 2L);
    }

    @Test
    void create_duplicateKeyTranslated() {
        when(energyMapper.insert(any(VehicleEnergyRecord.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        VehicleEnergyRecord record = record(60L, 1L, VehicleEnergyConstants.STATUS_CONFIRMED);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(record, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("能源记录编号已存在或外部交易流水号重复"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void updateDraft_updatesAuditsAndRecordsIdempotency() {
        VehicleEnergyRecord current = record(60L, 1L, VehicleEnergyConstants.STATUS_DRAFT);
        VehicleEnergyRecord patch = record(60L, 1L, VehicleEnergyConstants.STATUS_DRAFT);
        patch.setQuantity(new BigDecimal("45"));

        txService.updateDraft(1L, current, patch, operator, "k", "fp");

        verify(energyMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(60L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleEnergyConstants.STATUS_DRAFT), eq(VehicleEnergyConstants.STATUS_DRAFT),
                eq(VehicleEnergyConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 60L, 1L, 2L);
    }

    @Test
    void updateDraft_translatesDuplicateKeyAndZeroRows() {
        VehicleEnergyRecord current = record(60L, 1L, VehicleEnergyConstants.STATUS_DRAFT);
        VehicleEnergyRecord patch = record(60L, 1L, VehicleEnergyConstants.STATUS_DRAFT);

        doThrow(new DuplicateKeyException("dup")).when(energyMapper).update(any(), any());
        ServiceException exDup = assertThrows(ServiceException.class,
                () -> txService.updateDraft(1L, current, patch, operator, "k", "fp"));
        assertTrue(exDup.getMessage().contains("外部交易流水号已存在"));

        doReturn(0).when(energyMapper).update(any(), any());
        ServiceException exConflict = assertThrows(ServiceException.class,
                () -> txService.updateDraft(1L, current, patch, operator, "k", "fp"));
        assertTrue(exConflict.getMessage().contains("已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void transition_casFailureSkipsAudit() {
        when(energyMapper.update(any(), any())).thenReturn(0);
        VehicleEnergyRecord patch = new VehicleEnergyRecord();
        patch.setRecordStatus(VehicleEnergyConstants.STATUS_CONFIRMED);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.transition(1L, 60L, VehicleEnergyConstants.STATUS_DRAFT, patch,
                        VehicleEnergyConstants.ACTION_CONFIRM, null, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), any(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void transition_successAuditsAndTruncatesReason() {
        VehicleEnergyRecord confirmPatch = new VehicleEnergyRecord();
        confirmPatch.setRecordStatus(VehicleEnergyConstants.STATUS_CONFIRMED);

        txService.transition(1L, 60L, VehicleEnergyConstants.STATUS_DRAFT, confirmPatch,
                VehicleEnergyConstants.ACTION_CONFIRM, null, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(60L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleEnergyConstants.STATUS_DRAFT), eq(VehicleEnergyConstants.STATUS_CONFIRMED),
                eq(VehicleEnergyConstants.ACTION_CONFIRM), eq(operator), isNull());
        verify(idempotencyGuard).record(BIZ, "k", "fp", 60L, 1L, 2L);

        VehicleEnergyRecord reversePatch = new VehicleEnergyRecord();
        reversePatch.setRecordStatus(VehicleEnergyConstants.STATUS_REVERSED);
        StringBuilder longReason = new StringBuilder();
        for (int i = 0; i < 600; i++) {
            longReason.append('r');
        }

        txService.transition(1L, 60L, VehicleEnergyConstants.STATUS_CONFIRMED, reversePatch,
                VehicleEnergyConstants.ACTION_REVERSE, longReason.toString(), operator, "k2", "fp2");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(60L), eq(StatusLog.DIM_BUSINESS),
                eq(VehicleEnergyConstants.STATUS_CONFIRMED), eq(VehicleEnergyConstants.STATUS_REVERSED),
                eq(VehicleEnergyConstants.ACTION_REVERSE), eq(operator), reasonCaptor.capture());
        assertEquals(500, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(BIZ, "k2", "fp2", 60L, 1L, 2L);
    }
}
