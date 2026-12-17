package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingException;
import com.bory.gad.meeting.execution.mapper.MeetingExceptionMapper;
import com.bory.gad.meeting.execution.service.impl.MeetingExceptionTxService;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议现场异常写事务守卫：登记 OPEN 状态与唯一键冲突翻译、编辑/指派/解决/复核关闭的
 * id + company_id + status CAS 形状、0 行 → 409、审计原因默认与截断、幂等键同事务落库。
 */
class MeetingExceptionTxGuardTest extends MeetingExecutionGuardTestBase {

    private static final String BIZ = MeetingExecutionConstants.BIZ_EXCEPTION;

    private static final String LABEL = "GAD会议现场异常";

    private MeetingExceptionMapper exceptionMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingExceptionTxService txService;

    private final LocalDateTime ten = LocalDateTime.of(2026, 12, 20, 10, 0);

    @BeforeEach
    void setUp() {
        exceptionMapper = mock(MeetingExceptionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingExceptionTxService(exceptionMapper, auditTrail, idempotencyGuard);
        when(exceptionMapper.insert(any(MeetingException.class))).thenAnswer(invocation -> {
            invocation.<MeetingException>getArgument(0).setId(200L);
            return 1;
        });
        when(exceptionMapper.update(isNull(), any())).thenReturn(1);
    }

    private MeetingException newException(String description) {
        MeetingException entity = new MeetingException();
        entity.setCompanyId(1L);
        entity.setExceptionNo("GAD-MEX000001");
        entity.setMeetingId(10L);
        entity.setExceptionType("EQUIPMENT");
        entity.setSeverity("MEDIUM");
        entity.setDescription(description);
        entity.setOccurredAt(ten);
        return entity;
    }

    private MeetingException current(String status) {
        MeetingException entity = newException("投影仪故障");
        entity.setId(200L);
        entity.setStatus(status);
        return entity;
    }

    private MeetingException patch() {
        MeetingException patch = new MeetingException();
        patch.setExceptionType("EQUIPMENT");
        patch.setSeverity("HIGH");
        patch.setDescription("新描述");
        patch.setOccurredAt(ten.plusMinutes(5));
        return patch;
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingException> captureUpdate() {
        ArgumentCaptor<Wrapper<MeetingException>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(exceptionMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingException>) captor.getValue();
    }

    // ------------------------------------------------------------ 登记

    @Test
    void create_setsOpenAuditsDescriptionAndRecords() {
        MeetingException entity = newException("投影仪故障");

        Long id = txService.create(entity, operator, "key", "fp");

        assertEquals(200L, id);
        assertEquals(MeetingExecutionConstants.EXCEPTION_STATUS_OPEN, entity.getStatus());
        assertNotNull(entity.getCreatedAt());
        verify(exceptionMapper).insert(entity);
        verify(auditTrail).logStatus(1L, BIZ, 200L, StatusLog.DIM_BUSINESS,
                null, MeetingExecutionConstants.EXCEPTION_STATUS_OPEN,
                MeetingExecutionConstants.ACTION_CREATE, operator, "投影仪故障");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 200L, 1L, 2L);
    }

    @Test
    void create_defaultsBlankDescriptionAndTruncatesLongReason() {
        txService.create(newException("  "), operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 200L, StatusLog.DIM_BUSINESS,
                null, MeetingExecutionConstants.EXCEPTION_STATUS_OPEN,
                MeetingExecutionConstants.ACTION_CREATE, operator, "登记会议现场异常");

        txService.create(newException("异".repeat(600)), operator, "key", "fp");
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail, org.mockito.Mockito.times(2)).logStatus(eq(1L), eq(BIZ), eq(200L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(MeetingExecutionConstants.EXCEPTION_STATUS_OPEN),
                eq(MeetingExecutionConstants.ACTION_CREATE), eq(operator), reasonCaptor.capture());
        assertEquals(MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN,
                reasonCaptor.getAllValues().get(1).length());
    }

    @Test
    void create_translatesDuplicateKeyWithoutAuditOrRecord() {
        when(exceptionMapper.insert(any(MeetingException.class))).thenThrow(new DuplicateKeyException("dup"));
        MeetingException entity = newException("投影仪故障");
        assertEquals("异常编号已存在",
                assertThrows(ServiceException.class,
                        () -> txService.create(entity, operator, "key", "fp")).getMessage());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_writesFieldsWithStatusCasAuditAndRecord() {
        MeetingException patch = patch();
        txService.update(current("OPEN"), patch, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingException> wrapper = captureUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("exception_type"), set);
        assertTrue(set.contains("severity"), set);
        assertTrue(set.contains("description"), set);
        assertTrue(set.contains("occurred_at"), set);
        assertTrue(where.contains("id"), where);
        assertTrue(where.contains("company_id"), where);
        assertTrue(where.contains("status"), where);
        assertTrue(params.contains("HIGH"));
        assertTrue(params.contains("新描述"));
        assertTrue(params.contains(ten.plusMinutes(5)));
        assertTrue(params.contains("OPEN"));
        verify(auditTrail).logStatus(1L, BIZ, 200L, StatusLog.DIM_BUSINESS,
                "OPEN", "OPEN", MeetingExecutionConstants.ACTION_UPDATE, operator, "编辑会议现场异常");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 200L, 1L, 2L);
    }

    @Test
    void update_casConflictThrows409WithoutAuditOrRecord() {
        when(exceptionMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current("OPEN"), patch(), operator, "key", "fp"));
        assertEquals(LABEL + "已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 指派

    @Test
    void assign_setsProcessingAndAssigneeWithDefaultAndCustomReason() {
        txService.assign(current("OPEN"), 9L, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingException> wrapper = captureUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("status"), set);
        assertTrue(set.contains("assigned_to"), set);
        assertTrue(where.contains("status"), where);
        assertTrue(where.contains("company_id"), where);
        assertTrue(params.contains("PROCESSING"));
        assertTrue(params.contains(9L));
        assertTrue(params.contains("OPEN"));
        verify(auditTrail).logStatus(1L, BIZ, 200L, StatusLog.DIM_BUSINESS,
                "OPEN", "PROCESSING", MeetingExecutionConstants.ACTION_ASSIGN, operator,
                "指派异常处理责任人：9");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 200L, 1L, 2L);

        txService.assign(current("PROCESSING"), 9L, " 改派网络组 ", operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 200L, StatusLog.DIM_BUSINESS,
                "PROCESSING", "PROCESSING", MeetingExecutionConstants.ACTION_ASSIGN, operator, "改派网络组");
    }

    @Test
    void assign_casConflictThrows409() {
        when(exceptionMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.assign(current("OPEN"), 9L, null, operator, "key", "fp"));
        assertEquals(LABEL + "已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 解决

    @Test
    void resolve_writesResolvedFieldsAuditTruncatedAndRecord() {
        String resolution = "修".repeat(600);
        txService.resolve(current("PROCESSING"), resolution, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingException> wrapper = captureUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("status"), set);
        assertTrue(set.contains("resolution"), set);
        assertTrue(set.contains("resolved_by"), set);
        assertTrue(set.contains("resolved_at"), set);
        assertTrue(where.contains("status"), where);
        assertTrue(params.contains("RESOLVED"));
        assertTrue(params.contains(2L));
        assertTrue(params.contains("PROCESSING"));
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(200L), eq(StatusLog.DIM_BUSINESS),
                eq("PROCESSING"), eq("RESOLVED"), eq(MeetingExecutionConstants.ACTION_RESOLVE),
                eq(operator), reasonCaptor.capture());
        assertEquals(MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(BIZ, "key", "fp", 200L, 1L, 2L);
    }

    @Test
    void resolve_casConflictThrows409() {
        when(exceptionMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.resolve(current("PROCESSING"), "已修复", operator, "key", "fp"));
        assertEquals(LABEL + "已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 复核关闭

    @Test
    void verify_writesClosedFieldsDefaultAndCustomReason() {
        txService.verify(current("RESOLVED"), null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingException> wrapper = captureUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("status"), set);
        assertTrue(set.contains("verified_by"), set);
        assertTrue(set.contains("verified_at"), set);
        assertTrue(where.contains("status"), where);
        assertTrue(params.contains("CLOSED"));
        assertTrue(params.contains(2L));
        assertTrue(params.contains("RESOLVED"));
        verify(auditTrail).logStatus(1L, BIZ, 200L, StatusLog.DIM_BUSINESS,
                "RESOLVED", "CLOSED", MeetingExecutionConstants.ACTION_VERIFY, operator,
                MeetingExecutionConstants.DEFAULT_VERIFY_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 200L, 1L, 2L);

        txService.verify(current("RESOLVED"), " 复核通过 ", operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 200L, StatusLog.DIM_BUSINESS,
                "RESOLVED", "CLOSED", MeetingExecutionConstants.ACTION_VERIFY, operator, "复核通过");
    }

    @Test
    void verify_casConflictThrows409() {
        when(exceptionMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.verify(current("RESOLVED"), null, operator, "key", "fp"));
        assertEquals(LABEL + "已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
