package com.bory.gad.resource.usage;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceException;
import com.bory.gad.resource.usage.mapper.ResourceExceptionMapper;
import com.bory.gad.resource.usage.service.impl.ResourceExceptionTxService;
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
 * 办公资源异常记录写事务守卫：创建唯一键翻译/描述截断/审计与幂等键、修改 CAS、
 * OPEN→ASSIGNED→PROCESSING→RESOLVED（结果截断）→CLOSED 状态流转审计与任意 CAS 失败回滚。
 */
class ResourceExceptionTxGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_EXCEPTION;

    private ResourceExceptionMapper exceptionMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceExceptionTxService txService;

    @BeforeEach
    void setUp() {
        exceptionMapper = mock(ResourceExceptionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceExceptionTxService(exceptionMapper, auditTrail, idempotencyGuard);
    }

    private ResourceException exception(long id, long companyId, String status) {
        ResourceException exception = new ResourceException();
        exception.setId(id);
        exception.setCompanyId(companyId);
        exception.setExceptionNo("GAD-REP-000001");
        exception.setResourceId(10L);
        exception.setExceptionType("DAMAGE");
        exception.setSeverity("MEDIUM");
        exception.setDescription("外壳破损");
        exception.setStatus(status);
        return exception;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsExceptionAuditAndIdempotency() {
        ResourceException exception = exception(0L, 1L, null);
        exception.setId(null);
        doAnswer(invocation -> {
            invocation.<ResourceException>getArgument(0).setId(700L);
            return 1;
        }).when(exceptionMapper).insert(any(ResourceException.class));

        Long result = txService.create(exception, operator, "k", "fp");

        assertEquals(700L, result);
        verify(exceptionMapper).insert(exception);
        assertEquals(UsageConstants.EXCEPTION_STATUS_OPEN, exception.getStatus());
        assertEquals(2L, exception.getReportedBy());
        assertNotNull(exception.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(700L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(UsageConstants.EXCEPTION_STATUS_OPEN), eq(UsageConstants.ACTION_CREATE),
                eq(operator), eq("外壳破损"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(700L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(exceptionMapper.insert(any(ResourceException.class)))
                .thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(exception(0L, 1L, null), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("异常编号已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_truncatesOverlongDescription() {
        ResourceException exception = exception(0L, 1L, null);
        exception.setId(null);
        exception.setDescription("异常描述".repeat(200));
        doAnswer(invocation -> {
            invocation.<ResourceException>getArgument(0).setId(700L);
            return 1;
        }).when(exceptionMapper).insert(any(ResourceException.class));

        txService.create(exception, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(700L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(UsageConstants.EXCEPTION_STATUS_OPEN), eq(UsageConstants.ACTION_CREATE),
                eq(operator), reasonCaptor.capture());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, reasonCaptor.getValue().length());
    }

    // ------------------------------------------------------------ update

    @Test
    void update_rejectsStaleRow() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN);
        ResourceException patch = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN);
        when(exceptionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源异常记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_persistsPatchAndAudits() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN);
        ResourceException patch = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN);
        patch.setDescription("新描述");
        when(exceptionMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, operator, "k", "fp");

        verify(exceptionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(700L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.EXCEPTION_STATUS_OPEN), eq(UsageConstants.EXCEPTION_STATUS_OPEN),
                eq(UsageConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(700L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ assign / process

    @Test
    void assign_rejectsStaleRow() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN);
        when(exceptionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.assign(current, 9L, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源异常记录已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void assign_persistsAuditAndIdempotency() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_OPEN);
        when(exceptionMapper.update(any(), any())).thenReturn(1);

        txService.assign(current, 9L, operator, "k", "fp");

        verify(exceptionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(700L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.EXCEPTION_STATUS_OPEN), eq(UsageConstants.EXCEPTION_STATUS_ASSIGNED),
                eq(UsageConstants.ACTION_ASSIGN), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(700L), eq(1L), eq(2L));
    }

    @Test
    void process_rejectsStaleRow() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_ASSIGNED);
        when(exceptionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.process(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源异常记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void process_persistsAuditAndIdempotency() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_ASSIGNED);
        when(exceptionMapper.update(any(), any())).thenReturn(1);

        txService.process(current, operator, "k", "fp");

        verify(exceptionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(700L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.EXCEPTION_STATUS_ASSIGNED), eq(UsageConstants.EXCEPTION_STATUS_PROCESSING),
                eq(UsageConstants.ACTION_PROCESS), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(700L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ resolve / verify

    @Test
    void resolve_rejectsStaleRow() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_PROCESSING);
        when(exceptionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.resolve(current, "已更换外壳", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源异常记录已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void resolve_persistsAuditAndTruncatesResolution() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_PROCESSING);
        String longResolution = "处理结果".repeat(200);
        when(exceptionMapper.update(any(), any())).thenReturn(1);

        txService.resolve(current, longResolution, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(700L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.EXCEPTION_STATUS_PROCESSING), eq(UsageConstants.EXCEPTION_STATUS_RESOLVED),
                eq(UsageConstants.ACTION_RESOLVE), eq(operator), reasonCaptor.capture());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(700L), eq(1L), eq(2L));
    }

    @Test
    void verify_rejectsStaleRow() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_RESOLVED);
        when(exceptionMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.verify(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源异常记录已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void verify_persistsAuditAndIdempotency() {
        ResourceException current = exception(700L, 1L, UsageConstants.EXCEPTION_STATUS_RESOLVED);
        when(exceptionMapper.update(any(), any())).thenReturn(1);

        txService.verify(current, operator, "k", "fp");

        verify(exceptionMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(700L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.EXCEPTION_STATUS_RESOLVED), eq(UsageConstants.EXCEPTION_STATUS_CLOSED),
                eq(UsageConstants.ACTION_VERIFY), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(700L), eq(1L), eq(2L));
    }
}
