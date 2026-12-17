package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestLineMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import com.bory.gad.meeting.execution.service.impl.MeetingServiceRequestTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * 会议服务申请写事务守卫：草稿新建与明细落库、唯一键冲突翻译、草稿编辑明细整单替换、
 * 各状态流转 CAS 形状（id + company_id + status）与 0 行 → 409、审计原因截断与幂等键同事务落库。
 */
class MeetingServiceRequestTxGuardTest extends MeetingExecutionGuardTestBase {

    private static final String BIZ = MeetingExecutionConstants.BIZ_SERVICE_REQUEST;

    private MeetingServiceRequestMapper requestMapper;

    private MeetingServiceRequestLineMapper lineMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingServiceRequestTxService txService;

    private final LocalDateTime requiredAt = LocalDateTime.of(2026, 12, 20, 9, 0);

    @BeforeEach
    void setUp() {
        requestMapper = mock(MeetingServiceRequestMapper.class);
        lineMapper = mock(MeetingServiceRequestLineMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingServiceRequestTxService(requestMapper, lineMapper, auditTrail, idempotencyGuard);
        when(requestMapper.insert(any(MeetingServiceRequest.class))).thenAnswer(invocation -> {
            invocation.<MeetingServiceRequest>getArgument(0).setId(100L);
            return 1;
        });
        when(lineMapper.insert(any(MeetingServiceRequestLine.class))).thenReturn(1);
        when(requestMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.delete(any())).thenReturn(1);
    }

    private MeetingServiceRequest newRequest(String description) {
        MeetingServiceRequest request = new MeetingServiceRequest();
        request.setCompanyId(1L);
        request.setServiceNo("GAD-MS000001");
        request.setMeetingId(10L);
        request.setServiceType("CATERING");
        request.setRequestedBy(2L);
        request.setRequiredAt(requiredAt);
        request.setServiceDescription(description);
        return request;
    }

    private MeetingServiceRequest current(String status) {
        MeetingServiceRequest request = newRequest("会议茶歇服务");
        request.setId(100L);
        request.setStatus(status);
        request.setRequestedBy(5L);
        return request;
    }

    private MeetingServiceRequestLine line(int lineNo, Long id) {
        MeetingServiceRequestLine line = new MeetingServiceRequestLine();
        line.setId(id);
        line.setLineNo(lineNo);
        line.setItemType("CONSUMABLE");
        line.setItemName("矿泉水");
        return line;
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingServiceRequest> captureUpdate() {
        ArgumentCaptor<Wrapper<MeetingServiceRequest>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(requestMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingServiceRequest>) captor.getValue();
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_persistsDraftLinesAuditAndIdempotency() {
        MeetingServiceRequest request = newRequest("会议茶歇服务");
        MeetingServiceRequestLine first = line(1, 99L);
        MeetingServiceRequestLine second = line(2, null);

        Long id = txService.create(request, List.of(first, second), operator, "key", "fp");

        assertEquals(100L, id);
        assertEquals(MeetingExecutionConstants.SERVICE_STATUS_DRAFT, request.getStatus());
        assertNotNull(request.getCreatedAt());
        assertNotNull(request.getUpdatedAt());
        assertNull(first.getId());
        assertEquals(100L, first.getRequestId());
        assertNotNull(first.getCreatedAt());
        assertEquals(100L, second.getRequestId());
        verify(lineMapper, times(2)).insert(any(MeetingServiceRequestLine.class));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS, null,
                MeetingExecutionConstants.SERVICE_STATUS_DRAFT, MeetingExecutionConstants.ACTION_CREATE,
                operator, "会议茶歇服务");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void create_usesDefaultReasonWhenDescriptionBlankAndTruncatesLongReason() {
        txService.create(newRequest(null), List.of(), operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS, null,
                MeetingExecutionConstants.SERVICE_STATUS_DRAFT, MeetingExecutionConstants.ACTION_CREATE,
                operator, MeetingExecutionConstants.DEFAULT_CREATE_REASON);

        String longDescription = "x".repeat(600);
        txService.create(newRequest(longDescription), List.of(), operator, "key", "fp");
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail, times(2)).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq(MeetingExecutionConstants.SERVICE_STATUS_DRAFT),
                eq(MeetingExecutionConstants.ACTION_CREATE), eq(operator), reasonCaptor.capture());
        assertEquals(MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN,
                reasonCaptor.getAllValues().get(1).length());
    }

    @Test
    void create_translatesDuplicateKeyExceptions() {
        when(requestMapper.insert(any(MeetingServiceRequest.class))).thenThrow(new DuplicateKeyException("dup"));
        MeetingServiceRequest duplicateRequest = newRequest("会议茶歇服务");
        assertEquals("服务申请单号已存在",
                assertThrows(ServiceException.class, () -> txService.create(duplicateRequest, List.of(),
                        operator, "key", "fp")).getMessage());
        verify(lineMapper, never()).insert(any(MeetingServiceRequestLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());

        when(requestMapper.insert(any(MeetingServiceRequest.class))).thenAnswer(invocation -> {
            invocation.<MeetingServiceRequest>getArgument(0).setId(100L);
            return 1;
        });
        when(lineMapper.insert(any(MeetingServiceRequestLine.class))).thenThrow(new DuplicateKeyException("dup"));
        MeetingServiceRequest duplicateLine = newRequest("会议茶歇服务");
        assertEquals("服务申请明细行号重复：1",
                assertThrows(ServiceException.class, () -> txService.create(duplicateLine, List.of(line(1, null)),
                        operator, "key", "fp")).getMessage());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_replacesLinesWithDraftCasAuditAndIdempotency() {
        MeetingServiceRequest patch = newRequest("会议茶歇服务-更新");
        patch.setServiceType("REFRESHMENT");
        MeetingServiceRequestLine newLine = line(1, null);

        txService.update(current("DRAFT"), patch, List.of(newLine), operator, "key", "fp");

        LambdaUpdateWrapper<MeetingServiceRequest> wrapper = captureUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("service_type"), "缺少 service_type 更新: " + set);
        assertTrue(set.contains("service_description"), "缺少 service_description 更新: " + set);
        assertTrue(set.contains("updated_at"), "缺少 updated_at 更新: " + set);
        assertTrue(where.contains("status"), "缺少状态 CAS 条件: " + where);
        assertTrue(where.contains("company_id"), "缺少公司隔离条件: " + where);
        assertTrue(params.contains("REFRESHMENT"));
        assertTrue(params.contains("DRAFT"));
        verify(lineMapper).delete(any());
        assertEquals(100L, newLine.getRequestId());
        assertNotNull(newLine.getCreatedAt());
        verify(lineMapper).insert(newLine);
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_DRAFT, MeetingExecutionConstants.SERVICE_STATUS_DRAFT,
                MeetingExecutionConstants.ACTION_UPDATE, operator, "编辑会议服务申请");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void update_casConflictThrows409WithoutTouchingLinesAuditOrIdempotency() {
        when(requestMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current("DRAFT"), newRequest("更新"), List.of(line(1, null)),
                        operator, "key", "fp"));
        assertEquals("GAD会议服务申请已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(MeetingServiceRequestLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void submit_successWritesCasAuditAndIdempotency() {
        txService.submit(current("DRAFT"), operator, "key", "fp");

        LambdaUpdateWrapper<MeetingServiceRequest> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("status"), wrapper.getSqlSet());
        assertTrue(wrapper.getTargetSql().contains("company_id"), wrapper.getTargetSql());
        assertTrue(wrapper.getTargetSql().contains("status"), wrapper.getTargetSql());
        assertTrue(wrapper.getParamNameValuePairs().values().contains("SUBMITTED"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains("DRAFT"));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_DRAFT,
                MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED,
                MeetingExecutionConstants.ACTION_SUBMIT, operator, "提交会议服务申请");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void submit_casConflictThrows409() {
        when(requestMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current("DRAFT"), operator, "key", "fp"));
        assertEquals("GAD会议服务申请已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_writesConfirmedFieldsAuditsAndRecords() {
        txService.confirm(current("SUBMITTED"), operator, "key", "fp");

        LambdaUpdateWrapper<MeetingServiceRequest> wrapper = captureUpdate();
        String set = wrapper.getSqlSet();
        assertTrue(set.contains("status"), set);
        assertTrue(set.contains("confirmed_by"), set);
        assertTrue(set.contains("confirmed_at"), set);
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains("CONFIRMED"));
        assertTrue(params.contains(2L));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED,
                MeetingExecutionConstants.SERVICE_STATUS_CONFIRMED,
                MeetingExecutionConstants.ACTION_CONFIRM, operator, "确认会议服务申请");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void reject_writesAuditWithReasonTruncatedTo500() {
        String longReason = "因".repeat(600);
        txService.reject(current("SUBMITTED"), longReason, operator, "key", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS),
                eq(MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED),
                eq(MeetingExecutionConstants.SERVICE_STATUS_REJECTED),
                eq(MeetingExecutionConstants.ACTION_REJECT), eq(operator), reasonCaptor.capture());
        assertEquals(MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
        LambdaUpdateWrapper<MeetingServiceRequest> wrapper = captureUpdate();
        assertEquals("REJECTED", wrapper.getParamNameValuePairs().values().stream()
                .filter(value -> "REJECTED".equals(value)).findFirst().orElse(null));
    }

    @Test
    void assign_writesAssigneeAuditsDefaultAndCustomReason() {
        txService.assign(current("REJECTED"), 9L, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingServiceRequest> wrapper = captureUpdate();
        String where = wrapper.getTargetSql();
        assertTrue(wrapper.getSqlSet().contains("status"), wrapper.getSqlSet());
        assertTrue(wrapper.getSqlSet().contains("assigned_to"), wrapper.getSqlSet());
        assertTrue(where.contains("company_id"), where);
        assertTrue(where.contains("status"), where);
        assertTrue(wrapper.getParamNameValuePairs().values().contains("PROCESSING"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains(9L));
        assertTrue(wrapper.getParamNameValuePairs().values().contains("REJECTED"));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_REJECTED,
                MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.ACTION_ASSIGN, operator, "指派服务执行责任人：9");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);

        txService.assign(current("PROCESSING"), 9L, "改派后勤组", operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.ACTION_ASSIGN, operator, "改派后勤组");
    }

    @Test
    void process_writesAuditDefaultReason() {
        txService.process(current("CONFIRMED"), null, operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_CONFIRMED,
                MeetingExecutionConstants.SERVICE_STATUS_PROCESSING,
                MeetingExecutionConstants.ACTION_PROCESS, operator,
                MeetingExecutionConstants.DEFAULT_PROCESS_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void complete_writesResultAuditTruncated() {
        String result = "验收完成".repeat(300);
        txService.complete(current("PROCESSING"), result, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingServiceRequest> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("completed_at"), wrapper.getSqlSet());
        assertTrue(wrapper.getSqlSet().contains("result_description"), wrapper.getSqlSet());
        assertTrue(wrapper.getParamNameValuePairs().values().contains("COMPLETED"));
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(100L), eq(StatusLog.DIM_BUSINESS),
                eq(MeetingExecutionConstants.SERVICE_STATUS_PROCESSING),
                eq(MeetingExecutionConstants.SERVICE_STATUS_COMPLETED),
                eq(MeetingExecutionConstants.ACTION_COMPLETE), eq(operator), reasonCaptor.capture());
        assertEquals(MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void cancel_writesAuditReasonAndCasConflictThrows409() {
        txService.cancel(current("SUBMITTED"), "会议取消", operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.SERVICE_STATUS_SUBMITTED,
                MeetingExecutionConstants.SERVICE_STATUS_CANCELLED,
                MeetingExecutionConstants.ACTION_CANCEL, operator, "会议取消");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);

        when(requestMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current("PROCESSING"), "会议取消", operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(idempotencyGuard, times(1)).record(any(), any(), any(), any(), any(), any());
    }
}
