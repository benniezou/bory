package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingServiceExecution;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.mapper.MeetingServiceExecutionMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import com.bory.gad.meeting.execution.service.impl.MeetingServiceExecutionTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议服务执行记录写事务守卫：创建执行记录插入 PENDING 并 CAS 联动申请 PROCESSING（补齐负责人）、
 * 完成执行记录 CAS（PENDING + completed_at IS NULL）联动申请 COMPLETED、验收 CAS 与驳回重开
 * （申请 COMPLETED → PROCESSING 清空完成信息）、编号唯一冲突翻译、0 行 → 409、审计与幂等键落库。
 */
class MeetingServiceExecutionTxGuardTest extends MeetingExecutionGuardTestBase {

    private static final String BIZ_EXECUTION = MeetingExecutionConstants.BIZ_SERVICE_EXECUTION;

    private static final String BIZ_REQUEST = MeetingExecutionConstants.BIZ_SERVICE_REQUEST;

    private MeetingServiceExecutionMapper executionMapper;

    private MeetingServiceRequestMapper requestMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingServiceExecutionTxService txService;

    private final LocalDateTime completedAt = LocalDateTime.of(2026, 12, 20, 11, 0);

    @BeforeEach
    void setUp() {
        executionMapper = mock(MeetingServiceExecutionMapper.class);
        requestMapper = mock(MeetingServiceRequestMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingServiceExecutionTxService(executionMapper, requestMapper, auditTrail,
                idempotencyGuard);
        when(executionMapper.insert(any(MeetingServiceExecution.class))).thenAnswer(invocation -> {
            invocation.<MeetingServiceExecution>getArgument(0).setId(30L);
            return 1;
        });
        when(executionMapper.update(isNull(), any())).thenReturn(1);
        when(requestMapper.update(isNull(), any())).thenReturn(1);
    }

    private MeetingServiceRequest requestEntity(String status, Long assignedTo) {
        MeetingServiceRequest request = new MeetingServiceRequest();
        request.setId(20L);
        request.setCompanyId(1L);
        request.setServiceNo("GAD-MS000001");
        request.setStatus(status);
        request.setAssignedTo(assignedTo);
        return request;
    }

    private MeetingServiceExecution executionEntity(Long executorId, String acceptanceStatus,
                                                    LocalDateTime completedAtValue) {
        MeetingServiceExecution execution = new MeetingServiceExecution();
        execution.setId(30L);
        execution.setRequestId(20L);
        execution.setExecutionNo("GAD-MSE000001");
        execution.setExecutorId(executorId);
        execution.setAcceptanceStatus(acceptanceStatus);
        execution.setCompletedAt(completedAtValue);
        return execution;
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingServiceRequest> captureRequestUpdate() {
        ArgumentCaptor<Wrapper<MeetingServiceRequest>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(requestMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingServiceRequest>) captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingServiceExecution> captureExecutionUpdate() {
        ArgumentCaptor<Wrapper<MeetingServiceExecution>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(executionMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingServiceExecution>) captor.getValue();
    }

    // ------------------------------------------------------------ 创建

    @Test
    void create_insertsPendingExecutionLinksRequestAuditsAndRecords() {
        MeetingServiceRequest request = requestEntity("CONFIRMED", null);
        MeetingServiceExecution execution = executionEntity(8L, null, null);

        Long id = txService.create(request, execution, operator, "key", "fp");

        assertEquals(30L, id);
        assertEquals(MeetingExecutionConstants.ACCEPTANCE_PENDING, execution.getAcceptanceStatus());
        assertNotNull(execution.getStartedAt());
        assertNotNull(execution.getCreatedAt());
        verify(executionMapper).insert(execution);

        LambdaUpdateWrapper<MeetingServiceRequest> wrapper = captureRequestUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("status"), set);
        assertTrue(set.contains("assigned_to"), set);
        assertTrue(set.contains("updated_at"), set);
        assertTrue(where.contains("company_id"), where);
        assertTrue(where.contains("status"), where);
        assertTrue(where.contains("id"), where);
        assertTrue(params.contains("PROCESSING"));
        assertTrue(params.contains(8L));
        assertTrue(params.contains("CONFIRMED"));

        verify(auditTrail).logStatus(1L, BIZ_REQUEST, 20L, StatusLog.DIM_BUSINESS,
                "CONFIRMED", "PROCESSING", MeetingExecutionConstants.ACTION_EXECUTE, operator,
                "创建会议服务执行记录：GAD-MSE000001");
        verify(auditTrail).logStatus(1L, BIZ_EXECUTION, 30L, StatusLog.DIM_BUSINESS,
                null, MeetingExecutionConstants.ACCEPTANCE_PENDING,
                MeetingExecutionConstants.ACTION_CREATE, operator,
                "创建会议服务执行记录：GAD-MSE000001");
        verify(idempotencyGuard).record(BIZ_EXECUTION, "key", "fp", 30L, 1L, 2L);
    }

    @Test
    void create_keepsExistingRequestAssigneeAndStartedAt() {
        MeetingServiceRequest request = requestEntity("PROCESSING", 5L);
        MeetingServiceExecution execution = executionEntity(8L, null, null);
        LocalDateTime startedAt = LocalDateTime.of(2026, 12, 20, 8, 30);
        execution.setStartedAt(startedAt);

        txService.create(request, execution, operator, "key", "fp");

        assertEquals(startedAt, execution.getStartedAt());
        LambdaUpdateWrapper<MeetingServiceRequest> wrapper = captureRequestUpdate();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(5L));
        assertTrue(params.contains("PROCESSING"));
    }

    @Test
    void create_translatesDuplicateKeyAndRequestCasConflict() {
        when(executionMapper.insert(any(MeetingServiceExecution.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        MeetingServiceRequest request = requestEntity("CONFIRMED", null);
        MeetingServiceExecution execution = executionEntity(8L, null, null);
        assertEquals("服务执行记录编号已存在",
                assertThrows(ServiceException.class,
                        () -> txService.create(request, execution, operator, "key", "fp")).getMessage());
        verify(requestMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());

        when(executionMapper.insert(any(MeetingServiceExecution.class))).thenAnswer(invocation -> {
            invocation.<MeetingServiceExecution>getArgument(0).setId(30L);
            return 1;
        });
        when(requestMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(requestEntity("CONFIRMED", null), execution, operator, "key", "fp"));
        assertEquals("GAD会议服务申请已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 完成

    @Test
    void complete_updatesExecutionAndRequestAuditsAndRecords() {
        MeetingServiceRequest request = requestEntity("PROCESSING", 8L);
        MeetingServiceExecution execution = executionEntity(8L, MeetingExecutionConstants.ACCEPTANCE_PENDING, null);

        txService.complete(request, execution, "服务完成", new BigDecimal("10.00"), "CNY",
                completedAt, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingServiceExecution> executionWrapper = captureExecutionUpdate();
        String executionSet = executionWrapper.getSqlSet();
        String executionWhere = executionWrapper.getTargetSql();
        Collection<Object> executionParams = executionWrapper.getParamNameValuePairs().values();
        assertTrue(executionSet.contains("completed_at"), executionSet);
        assertTrue(executionSet.contains("execution_result"), executionSet);
        assertTrue(executionSet.contains("actual_cost"), executionSet);
        assertTrue(executionSet.contains("currency_code"), executionSet);
        assertTrue(executionWhere.contains("acceptance_status"), executionWhere);
        assertTrue(executionWhere.contains("completed_at"), executionWhere);
        assertTrue(executionWhere.contains("request_id"), executionWhere);
        assertTrue(executionParams.contains(completedAt));
        assertTrue(executionParams.contains("服务完成"));
        assertTrue(executionParams.contains(new BigDecimal("10.00")));
        assertTrue(executionParams.contains("CNY"));
        assertTrue(executionParams.contains("PENDING"));

        LambdaUpdateWrapper<MeetingServiceRequest> requestWrapper = captureRequestUpdate();
        String requestSet = requestWrapper.getSqlSet();
        String requestWhere = requestWrapper.getTargetSql();
        Collection<Object> requestParams = requestWrapper.getParamNameValuePairs().values();
        assertTrue(requestSet.contains("status"), requestSet);
        assertTrue(requestSet.contains("completed_at"), requestSet);
        assertTrue(requestSet.contains("result_description"), requestSet);
        assertTrue(requestSet.contains("updated_at"), requestSet);
        assertTrue(requestWhere.contains("company_id"), requestWhere);
        assertTrue(requestWhere.contains("status"), requestWhere);
        assertTrue(requestParams.contains("COMPLETED"));
        assertTrue(requestParams.contains("服务完成"));
        assertTrue(requestParams.contains("PROCESSING"));

        verify(auditTrail).logStatus(1L, BIZ_REQUEST, 20L, StatusLog.DIM_BUSINESS,
                "PROCESSING", "COMPLETED", MeetingExecutionConstants.ACTION_EXECUTE_COMPLETE, operator,
                "服务完成");
        verify(auditTrail).logStatus(1L, BIZ_EXECUTION, 30L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.ACCEPTANCE_PENDING,
                MeetingExecutionConstants.ACCEPTANCE_PENDING,
                MeetingExecutionConstants.ACTION_EXECUTE_COMPLETE, operator, "服务完成");
        verify(idempotencyGuard).record(BIZ_EXECUTION, "key", "fp", 30L, 1L, 2L);
    }

    @Test
    void complete_executionCasConflictStopsBeforeRequestUpdate() {
        when(executionMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.complete(requestEntity("PROCESSING", 8L),
                        executionEntity(8L, MeetingExecutionConstants.ACCEPTANCE_PENDING, null),
                        "完成", null, null, completedAt, operator, "key", "fp"));
        assertEquals("GAD会议服务执行记录已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(requestMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void complete_requestCasConflictThrows409WithoutAuditOrRecord() {
        when(requestMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.complete(requestEntity("PROCESSING", 8L),
                        executionEntity(8L, MeetingExecutionConstants.ACCEPTANCE_PENDING, null),
                        "完成", null, null, completedAt, operator, "key", "fp"));
        assertEquals("GAD会议服务申请已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 验收

    @Test
    void accept_acceptedUpdatesOnlyExecutionAuditsAndRecords() {
        MeetingServiceExecution execution = executionEntity(8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt);

        txService.accept(1L, null, execution, MeetingExecutionConstants.ACCEPTANCE_ACCEPTED, null,
                operator, "key", "fp");

        LambdaUpdateWrapper<MeetingServiceExecution> wrapper = captureExecutionUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("acceptance_status"), set);
        assertTrue(set.contains("accepted_by"), set);
        assertTrue(set.contains("accepted_at"), set);
        assertTrue(where.contains("acceptance_status"), where);
        assertTrue(where.contains("completed_at"), where);
        assertTrue(where.contains("request_id"), where);
        assertTrue(params.contains("ACCEPTED"));
        assertTrue(params.contains(2L));
        assertTrue(params.contains(completedAt));

        verify(requestMapper, never()).update(any(), any());
        verify(auditTrail).logStatus(1L, BIZ_EXECUTION, 30L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, MeetingExecutionConstants.ACCEPTANCE_ACCEPTED,
                MeetingExecutionConstants.ACTION_ACCEPT, operator,
                MeetingExecutionConstants.DEFAULT_ACCEPT_REASON);
        verify(auditTrail, times(1)).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(BIZ_EXECUTION, "key", "fp", 30L, 1L, 2L);
    }

    @Test
    void accept_rejectedReopensCompletedRequestAndRecords() {
        MeetingServiceRequest request = requestEntity("COMPLETED", 8L);
        MeetingServiceExecution execution = executionEntity(8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt);

        txService.accept(1L, request, execution, MeetingExecutionConstants.ACCEPTANCE_REJECTED, " 需要返工 ",
                operator, "key", "fp");

        LambdaUpdateWrapper<MeetingServiceExecution> executionWrapper = captureExecutionUpdate();
        assertTrue(executionWrapper.getParamNameValuePairs().values().contains("REJECTED"));

        LambdaUpdateWrapper<MeetingServiceRequest> requestWrapper = captureRequestUpdate();
        String set = requestWrapper.getSqlSet();
        String where = requestWrapper.getTargetSql();
        Collection<Object> params = requestWrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("status"), set);
        assertTrue(set.contains("completed_at"), set);
        assertTrue(set.contains("result_description"), set);
        assertTrue(set.contains("updated_at"), set);
        assertTrue(where.contains("company_id"), where);
        assertTrue(where.contains("status"), where);
        assertTrue(params.contains("PROCESSING"));
        assertTrue(params.contains("COMPLETED"));
        assertTrue(params.stream().anyMatch(value -> value == null), "驳回重开应清空完成时间与结果");

        verify(auditTrail).logStatus(1L, BIZ_EXECUTION, 30L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, MeetingExecutionConstants.ACCEPTANCE_REJECTED,
                MeetingExecutionConstants.ACTION_ACCEPT, operator, "需要返工");
        verify(auditTrail).logStatus(1L, BIZ_REQUEST, 20L, StatusLog.DIM_BUSINESS,
                "COMPLETED", "PROCESSING", MeetingExecutionConstants.ACTION_ACCEPT_REJECT, operator,
                "需要返工");
        verify(idempotencyGuard).record(BIZ_EXECUTION, "key", "fp", 30L, 1L, 2L);
    }

    @Test
    void accept_rejectedUsesDefaultReasonAndTruncatesLongReason() {
        MeetingServiceRequest request = requestEntity("COMPLETED", 8L);
        MeetingServiceExecution execution = executionEntity(8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt);
        String longReason = "重".repeat(600);
        txService.accept(1L, request, execution, MeetingExecutionConstants.ACCEPTANCE_REJECTED, longReason,
                operator, "key", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail, times(2)).logStatus(any(), any(), any(), any(), any(), any(), any(), any(),
                reasonCaptor.capture());
        for (String reason : reasonCaptor.getAllValues()) {
            assertEquals(MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN, reason.length());
        }
        verify(auditTrail).logStatus(any(), any(), any(), any(),
                eq(MeetingExecutionConstants.ACCEPTANCE_PENDING),
                eq(MeetingExecutionConstants.ACCEPTANCE_REJECTED),
                eq(MeetingExecutionConstants.ACTION_ACCEPT), eq(operator), any());
    }

    @Test
    void accept_rejectedWithNullRequestThrowsAfterExecutionAudit() {
        MeetingServiceExecution execution = executionEntity(8L,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.accept(1L, null, execution, MeetingExecutionConstants.ACCEPTANCE_REJECTED,
                        null, operator, "key", "fp"));
        assertEquals("验收驳回缺少关联的会议服务申请", ex.getMessage());
        verify(requestMapper, never()).update(any(), any());
        verify(auditTrail).logStatus(1L, BIZ_EXECUTION, 30L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.ACCEPTANCE_PENDING, MeetingExecutionConstants.ACCEPTANCE_REJECTED,
                MeetingExecutionConstants.ACTION_ACCEPT, operator,
                MeetingExecutionConstants.DEFAULT_ACCEPT_REJECT_REASON);
        verify(auditTrail, times(1)).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void accept_executionAndRequestCasConflictsThrow409() {
        when(executionMapper.update(isNull(), any())).thenReturn(0);
        ServiceException executionEx = assertThrows(ServiceException.class,
                () -> txService.accept(1L, requestEntity("COMPLETED", 8L),
                        executionEntity(8L, MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt),
                        MeetingExecutionConstants.ACCEPTANCE_REJECTED, null, operator, "key", "fp"));
        assertEquals("GAD会议服务执行记录已被他人修改或删除，请刷新后重试", executionEx.getMessage());
        assertEquals(HttpStatus.CONFLICT, executionEx.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());

        when(executionMapper.update(isNull(), any())).thenReturn(1);
        when(requestMapper.update(isNull(), any())).thenReturn(0);
        ServiceException requestEx = assertThrows(ServiceException.class,
                () -> txService.accept(1L, requestEntity("COMPLETED", 8L),
                        executionEntity(8L, MeetingExecutionConstants.ACCEPTANCE_PENDING, completedAt),
                        MeetingExecutionConstants.ACCEPTANCE_REJECTED, null, operator, "key", "fp"));
        assertEquals("GAD会议服务申请已被他人修改或删除，请刷新后重试", requestEx.getMessage());
        assertEquals(HttpStatus.CONFLICT, requestEx.getCode());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
