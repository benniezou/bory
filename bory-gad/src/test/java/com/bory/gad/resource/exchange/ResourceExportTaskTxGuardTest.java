package com.bory.gad.resource.exchange;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceExportTask;
import com.bory.gad.resource.exchange.mapper.ResourceExportTaskMapper;
import com.bory.gad.resource.exchange.service.impl.ResourceExportTaskTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.Collection;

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
 * 导出任务写事务守卫：创建/完成/失败/过期的 CAS 拦截、唯一键冲突翻译、审计原因截断与幂等键同事务落库。
 */
class ResourceExportTaskTxGuardTest extends ResourceExchangeGuardTestBase {

    private static final String BIZ = ExchangeConstants.BIZ_EXPORT;

    private ResourceExportTaskMapper exportTaskMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceExportTaskTxService txService;

    @BeforeEach
    void setUp() {
        exportTaskMapper = mock(ResourceExportTaskMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceExportTaskTxService(exportTaskMapper, auditTrail, idempotencyGuard);
    }

    private ResourceExportTask task(long id, String status) {
        ResourceExportTask task = new ResourceExportTask();
        task.setId(id);
        task.setCompanyId(1L);
        task.setExportNo("GAD-REX-000001");
        task.setExportType(ExchangeConstants.EXPORT_TYPE_RESOURCE);
        task.setQuerySnapshot("{}");
        task.setFieldConfig("[]");
        task.setPermissionSnapshot("{}");
        task.setStatus(status);
        return task;
    }

    private Collection<Object> updateParams(int callIndex) {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<ResourceExportTask>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(exportTaskMapper, org.mockito.Mockito.times(callIndex + 1)).update(isNull(), captor.capture());
        LambdaUpdateWrapper<ResourceExportTask> wrapper =
                (LambdaUpdateWrapper<ResourceExportTask>) captor.getAllValues().get(callIndex);
        return wrapper.getParamNameValuePairs().values();
    }

    @Test
    void create_persistsPendingTaskAuditAndIdempotency() {
        ResourceExportTask task = task(0L, "COMPLETED");
        task.setId(null);
        task.setOperatorId(null);
        task.setRequestedAt(null);
        task.setCreatedAt(null);
        doAnswer(inv -> {
            inv.<ResourceExportTask>getArgument(0).setId(300L);
            return 1;
        }).when(exportTaskMapper).insert(any(ResourceExportTask.class));

        Long result = txService.create(task, operator, "k", "fp");

        assertEquals(300L, result);
        assertEquals(ExchangeConstants.EXPORT_STATUS_PENDING, task.getStatus());
        assertEquals(2L, task.getOperatorId());
        assertNotNull(task.getRequestedAt());
        assertNotNull(task.getCreatedAt());
        verify(exportTaskMapper).insert(task);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq(ExchangeConstants.EXPORT_STATUS_PENDING),
                eq(ExchangeConstants.ACTION_CREATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateExportNoException() {
        ResourceExportTask task = task(0L, "PENDING");
        when(exportTaskMapper.insert(any(ResourceExportTask.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(task, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("导出任务编号已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void complete_updatesTaskWithAuditAndIdempotency() {
        ResourceExportTask current = task(300L, ExchangeConstants.EXPORT_STATUS_PENDING);
        LocalDateTime expireAt = LocalDateTime.of(2026, 12, 24, 10, 0);
        when(exportTaskMapper.update(isNull(), any())).thenReturn(1);

        txService.complete(current, 12, 88L, expireAt, operator, "k", "fp");

        Collection<Object> params = updateParams(0);
        assertTrue(params.contains(ExchangeConstants.EXPORT_STATUS_COMPLETED));
        assertTrue(params.contains(12));
        assertTrue(params.contains(88L));
        assertTrue(params.contains(expireAt));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ExchangeConstants.EXPORT_STATUS_PENDING), eq(ExchangeConstants.EXPORT_STATUS_COMPLETED),
                eq(ExchangeConstants.ACTION_COMPLETE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void complete_rejectsStaleStatus() {
        ResourceExportTask current = task(300L, ExchangeConstants.EXPORT_STATUS_PENDING);
        when(exportTaskMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.complete(current, 12, 88L, LocalDateTime.now().plusDays(1),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源导出任务已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void fail_updatesTaskAndTruncatesAuditReason() {
        ResourceExportTask current = task(300L, ExchangeConstants.EXPORT_STATUS_PROCESSING);
        when(exportTaskMapper.update(isNull(), any())).thenReturn(1);
        String errorMessage = "e".repeat(600);

        txService.fail(current, errorMessage, operator, "k", "fp");

        Collection<Object> params = updateParams(0);
        assertTrue(params.contains(ExchangeConstants.EXPORT_STATUS_FAILED));
        assertTrue(params.contains(errorMessage));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ExchangeConstants.EXPORT_STATUS_PROCESSING), eq(ExchangeConstants.EXPORT_STATUS_FAILED),
                eq(ExchangeConstants.ACTION_FAIL), eq(operator), eq("e".repeat(500)));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void fail_rejectsStaleStatus() {
        ResourceExportTask current = task(300L, ExchangeConstants.EXPORT_STATUS_PENDING);
        when(exportTaskMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.fail(current, "导出超时", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源导出任务已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void expire_updatesTaskWithAuditAndIdempotency() {
        ResourceExportTask current = task(300L, ExchangeConstants.EXPORT_STATUS_COMPLETED);
        when(exportTaskMapper.update(isNull(), any())).thenReturn(1);

        txService.expire(current, operator, "k", "fp");

        Collection<Object> params = updateParams(0);
        assertTrue(params.contains(ExchangeConstants.EXPORT_STATUS_EXPIRED));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(ExchangeConstants.EXPORT_STATUS_COMPLETED), eq(ExchangeConstants.EXPORT_STATUS_EXPIRED),
                eq(ExchangeConstants.ACTION_EXPIRE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void expire_rejectsStaleStatus() {
        ResourceExportTask current = task(300L, ExchangeConstants.EXPORT_STATUS_PENDING);
        when(exportTaskMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.expire(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源导出任务已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
