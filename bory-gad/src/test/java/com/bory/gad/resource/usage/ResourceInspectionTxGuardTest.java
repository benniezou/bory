package com.bory.gad.resource.usage;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceInspection;
import com.bory.gad.resource.usage.mapper.ResourceInspectionMapper;
import com.bory.gad.resource.usage.service.impl.ResourceInspectionTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * 办公资源检查记录写事务守卫：创建唯一键翻译与审计、修改/取消 CAS 失败回滚、取消原因截断与幂等键落库。
 */
class ResourceInspectionTxGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_INSPECTION;

    private ResourceInspectionMapper inspectionMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceInspectionTxService txService;

    @BeforeEach
    void setUp() {
        inspectionMapper = mock(ResourceInspectionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceInspectionTxService(inspectionMapper, auditTrail, idempotencyGuard);
    }

    private ResourceInspection inspection(long id, long companyId, String status) {
        ResourceInspection inspection = new ResourceInspection();
        inspection.setId(id);
        inspection.setCompanyId(companyId);
        inspection.setInspectionNo("GAD-RIN-000001");
        inspection.setResourceId(10L);
        inspection.setInspectionType("PERIODIC");
        inspection.setResultStatus("PASS");
        inspection.setStatus(status);
        return inspection;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsInspectionAuditAndIdempotency() {
        ResourceInspection inspection = inspection(0L, 1L, null);
        inspection.setId(null);
        doAnswer(invocation -> {
            invocation.<ResourceInspection>getArgument(0).setId(600L);
            return 1;
        }).when(inspectionMapper).insert(any(ResourceInspection.class));

        Long result = txService.create(inspection, operator, "k", "fp");

        assertEquals(600L, result);
        verify(inspectionMapper).insert(inspection);
        assertEquals(UsageConstants.INSPECTION_STATUS_COMPLETED, inspection.getStatus());
        assertNotNull(inspection.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(600L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(UsageConstants.INSPECTION_STATUS_COMPLETED), eq(UsageConstants.ACTION_CREATE),
                eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(600L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(inspectionMapper.insert(any(ResourceInspection.class)))
                .thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(inspection(0L, 1L, null), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("检查单号已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ update

    @Test
    void update_rejectsStaleRow() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        ResourceInspection patch = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        when(inspectionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源检查记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_persistsPatchAndAudits() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        ResourceInspection patch = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        patch.setResultStatus("FAIL");
        when(inspectionMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, operator, "k", "fp");

        verify(inspectionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(600L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.INSPECTION_STATUS_COMPLETED),
                eq(UsageConstants.INSPECTION_STATUS_COMPLETED),
                eq(UsageConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(600L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ cancel

    @Test
    void cancel_rejectsStaleRow() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        when(inspectionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, "记录有误", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源检查记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_persistsAuditAndIdempotency() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        when(inspectionMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, "记录有误", operator, "k", "fp");

        verify(inspectionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(600L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.INSPECTION_STATUS_COMPLETED),
                eq(UsageConstants.INSPECTION_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), eq("记录有误"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(600L), eq(1L), eq(2L));
    }

    @Test
    void cancel_truncatesOverlongReason() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        String longReason = "取消原因".repeat(200);
        when(inspectionMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(600L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.INSPECTION_STATUS_COMPLETED),
                eq(UsageConstants.INSPECTION_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), reasonCaptor.capture());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(600L), eq(1L), eq(2L));
    }

    @Test
    void cancel_withNullReasonKeepsNull() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        when(inspectionMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, null, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(600L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.INSPECTION_STATUS_COMPLETED),
                eq(UsageConstants.INSPECTION_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(600L), eq(1L), eq(2L));
    }
}
