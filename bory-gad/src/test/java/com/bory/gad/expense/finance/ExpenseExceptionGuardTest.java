package com.bory.gad.expense.finance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseException;
import com.bory.gad.expense.finance.dto.ExpenseExceptionQuery;
import com.bory.gad.expense.finance.dto.ExpenseExceptionRequest;
import com.bory.gad.expense.finance.dto.ExpenseExceptionResolveRequest;
import com.bory.gad.expense.finance.mapper.ExpenseExceptionMapper;
import com.bory.gad.expense.finance.service.impl.ExpenseExceptionServiceImpl;
import com.bory.gad.expense.finance.service.impl.ExpenseExceptionTxService;
import com.bory.gad.expense.finance.vo.ExpenseExceptionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政费用异常记录守卫（GAD-10 批次8C）：
 * 发号 GAD_EXPENSE_EXCEPTION（GAD-EEX）拒绝手工编号；类型/严重程度/关联业务类型固定枚举；
 * business_id 正整数、异常说明必填、责任人可选；OPEN → PROCESSING → RESOLVED/IGNORED → CLOSED，
 * IGNORED/CLOSED 终态；resolve 必填处理结果并写 resolved_by/resolved_at；close 需已存在处理结果与处理人；
 * 公司隔离、幂等回放、审计与 CAS 守卫。
 */
class ExpenseExceptionGuardTest extends ExpenseFinanceGuardTestBase {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_EXCEPTION;

    private ExpenseExceptionMapper exceptionMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseExceptionTxService realTx;
    private ExpenseExceptionServiceImpl service;

    @BeforeEach
    void setUp() {
        exceptionMapper = mock(ExpenseExceptionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        realTx = new ExpenseExceptionTxService(exceptionMapper, auditTrail, idempotencyGuard,
                numberGenerator);
        service = new ExpenseExceptionServiceImpl(realTx, exceptionMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next("GAD_EXPENSE_EXCEPTION", null)).thenReturn("GAD-EEX000001");
        when(exceptionMapper.insert(any(ExpenseException.class))).thenAnswer(invocation -> {
            ExpenseException entity = invocation.getArgument(0);
            entity.setId(8001L);
            return 1;
        });
        when(exceptionMapper.update(isNull(), any())).thenReturn(1);
    }

    private static ExpenseExceptionRequest request() {
        ExpenseExceptionRequest request = new ExpenseExceptionRequest();
        request.setCompanyId(1L);
        request.setExceptionType("duplicate");
        request.setBusinessType("expense");
        request.setBusinessId(100L);
        request.setExceptionDescription("  疑似重复报销  ");
        return request;
    }

    private static ExpenseException exception(long id, long companyId, String status) {
        ExpenseException exception = new ExpenseException();
        exception.setId(id);
        exception.setCompanyId(companyId);
        exception.setExceptionNo("GAD-EEX000001");
        exception.setExceptionType("DUPLICATE");
        exception.setSeverity("NORMAL");
        exception.setBusinessType("EXPENSE");
        exception.setBusinessId(100L);
        exception.setExceptionDescription("疑似重复报销");
        exception.setExceptionStatus(status);
        exception.setAssignedEmployeeId(null);
        exception.setResolution(null);
        exception.setResolvedBy(null);
        exception.setResolvedAt(null);
        exception.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        exception.setUpdatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        return exception;
    }

    private static ExpenseExceptionResolveRequest resolveRequest(String target, String resolution) {
        ExpenseExceptionResolveRequest request = new ExpenseExceptionResolveRequest();
        request.setCompanyId(1L);
        request.setExceptionStatus(target);
        request.setResolution(resolution);
        return request;
    }

    private static void assertServiceMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    @Test
    void create_defaultsSeverityNormalAndWritesOpenWithAudit() {
        String id = service.create(request(), "k");
        assertEquals("8001", id);
        ArgumentCaptor<ExpenseException> captor = ArgumentCaptor.forClass(ExpenseException.class);
        verify(exceptionMapper).insert(captor.capture());
        ExpenseException saved = captor.getValue();
        assertEquals("GAD-EEX000001", saved.getExceptionNo());
        assertEquals("DUPLICATE", saved.getExceptionType());
        assertEquals("NORMAL", saved.getSeverity());
        assertEquals("EXPENSE", saved.getBusinessType());
        assertEquals(100L, saved.getBusinessId());
        assertEquals("疑似重复报销", saved.getExceptionDescription());
        assertEquals("OPEN", saved.getExceptionStatus());
        assertNull(saved.getResolution());
        assertNull(saved.getResolvedBy());
        assertNull(saved.getResolvedAt());
        assertNull(saved.getAssignedEmployeeId());
        assertNotNull(saved.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(8001L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("OPEN"), eq("CREATE"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8001L), eq(1L), eq(2L));
    }

    @Test
    void create_acceptsSeverityAndAssignee() {
        ExpenseExceptionRequest request = request();
        request.setSeverity("high");
        request.setAssignedEmployeeId(900L);
        String id = service.create(request, "k");
        assertEquals("8001", id);
        ArgumentCaptor<ExpenseException> captor = ArgumentCaptor.forClass(ExpenseException.class);
        verify(exceptionMapper).insert(captor.capture());
        assertEquals("HIGH", captor.getValue().getSeverity());
        assertEquals(900L, captor.getValue().getAssignedEmployeeId());
    }

    @Test
    void create_rejectsManualExceptionNoAndInvalidEnums() {
        ExpenseExceptionRequest manual = request();
        manual.setExceptionNo("GAD-EEX999999");
        assertServiceMessage("异常编号由系统生成，不允许手工指定",
                () -> service.create(manual, "k"));
        verify(exceptionMapper, never()).insert(any(ExpenseException.class));

        ExpenseExceptionRequest badType = request();
        badType.setExceptionType("foo");
        assertServiceMessage("异常类型不正确：FOO", () -> service.create(badType, "k"));

        ExpenseExceptionRequest badSeverity = request();
        badSeverity.setSeverity("urgent");
        assertServiceMessage("严重程度不正确：URGENT", () -> service.create(badSeverity, "k"));

        ExpenseExceptionRequest badBusiness = request();
        badBusiness.setBusinessType("order");
        assertServiceMessage("关联业务类型不正确：ORDER", () -> service.create(badBusiness, "k"));

        ExpenseExceptionRequest noType = request();
        noType.setExceptionType(null);
        assertServiceMessage("异常类型不能为空", () -> service.create(noType, "k"));
    }

    @Test
    void create_rejectsMissingBusinessIdAndDescriptionAndBadAssignee() {
        ExpenseExceptionRequest nullBusinessId = request();
        nullBusinessId.setBusinessId(null);
        assertServiceMessage("关联业务ID不能为空", () -> service.create(nullBusinessId, "k"));

        ExpenseExceptionRequest zeroBusinessId = request();
        zeroBusinessId.setBusinessId(0L);
        assertServiceMessage("关联业务ID不能为空", () -> service.create(zeroBusinessId, "k"));

        ExpenseExceptionRequest blankDescription = request();
        blankDescription.setExceptionDescription("   ");
        assertServiceMessage("异常说明不能为空", () -> service.create(blankDescription, "k"));

        ExpenseExceptionRequest badAssignee = request();
        badAssignee.setAssignedEmployeeId(0L);
        assertServiceMessage("处理责任人HRM员工ID格式不正确",
                () -> service.create(badAssignee, "k"));
    }

    @Test
    void create_replaysIdempotentResultAndTranslatesDuplicateNumber() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(8001L);
        assertEquals("8001", service.create(request(), "k"));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(exceptionMapper, never()).insert(any(ExpenseException.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(exceptionMapper.insert(any(ExpenseException.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertServiceMessage("异常编号已存在", () -> service.create(request(), "k"));
    }

    @Test
    void handle_openToProcessingUpdatesAssigneeAndAudits() {
        ExpenseException current = exception(8001L, 1L, "OPEN");
        when(exceptionMapper.selectById(8001L)).thenReturn(current);
        when(exceptionMapper.lockById(8001L)).thenReturn(current);
        ExpenseExceptionVO vo = service.handle(1L, 8001L, 900L, null, "k");
        assertEquals("PROCESSING", vo.getExceptionStatus());
        assertEquals("900", vo.getAssignedEmployeeId());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(8001L), eq(StatusLog.DIM_BUSINESS),
                eq("OPEN"), eq("PROCESSING"), eq("HANDLE"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8001L), eq(1L), eq(2L));
    }

    @Test
    void handle_keepsExistingAssigneeWhenInputNull() {
        ExpenseException current = exception(8001L, 1L, "OPEN");
        current.setAssignedEmployeeId(900L);
        when(exceptionMapper.selectById(8001L)).thenReturn(current);
        when(exceptionMapper.lockById(8001L)).thenReturn(current);
        ExpenseExceptionVO vo = service.handle(1L, 8001L, null, null, "k");
        assertEquals("PROCESSING", vo.getExceptionStatus());
        assertEquals("900", vo.getAssignedEmployeeId());
    }

    @Test
    void handle_rejectsNonOpenAndInvalidAssignee() {
        when(exceptionMapper.selectById(8001L))
                .thenReturn(exception(8001L, 1L, "PROCESSING"));
        assertServiceMessage("当前异常状态不允许开始处理：PROCESSING",
                () -> service.handle(1L, 8001L, null, null, "k"));

        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "OPEN"));
        assertServiceMessage("处理责任人HRM员工ID格式不正确",
                () -> service.handle(1L, 8001L, 0L, null, "k"));
    }

    @Test
    void resolve_processingToResolvedWritesResolutionAndHandler() {
        ExpenseException current = exception(8001L, 1L, "PROCESSING");
        when(exceptionMapper.selectById(8001L)).thenReturn(current);
        when(exceptionMapper.lockById(8001L)).thenReturn(current);
        ExpenseExceptionVO vo = service.resolve(1L, 8001L,
                resolveRequest("resolved", "已追回重复报销"), "k");
        assertEquals("RESOLVED", vo.getExceptionStatus());
        assertEquals("已追回重复报销", vo.getResolution());
        assertEquals("2", vo.getResolvedBy());
        assertNotNull(vo.getResolvedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(8001L), eq(StatusLog.DIM_BUSINESS),
                eq("PROCESSING"), eq("RESOLVED"), eq("RESOLVE"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8001L), eq(1L), eq(2L));
    }

    @Test
    void resolve_processingToIgnoredAllowed() {
        ExpenseException current = exception(8001L, 1L, "PROCESSING");
        when(exceptionMapper.selectById(8001L)).thenReturn(current);
        when(exceptionMapper.lockById(8001L)).thenReturn(current);
        ExpenseExceptionVO vo = service.resolve(1L, 8001L,
                resolveRequest("IGNORED", "误报忽略"), "k");
        assertEquals("IGNORED", vo.getExceptionStatus());
        assertEquals("误报忽略", vo.getResolution());
        assertEquals("2", vo.getResolvedBy());
    }

    @Test
    void resolve_rejectsMissingResolutionAndInvalidTarget() {
        ExpenseException current = exception(8001L, 1L, "PROCESSING");
        when(exceptionMapper.selectById(8001L)).thenReturn(current);
        assertServiceMessage("处理结果不能为空",
                () -> service.resolve(1L, 8001L, resolveRequest("RESOLVED", "  "), "k"));

        assertServiceMessage("异常处理结果状态不正确：CLOSED",
                () -> service.resolve(1L, 8001L, resolveRequest("CLOSED", "处理"), "k"));

        assertServiceMessage("异常处理结果状态不能为空",
                () -> service.resolve(1L, 8001L, resolveRequest(null, "处理"), "k"));
    }

    @Test
    void resolve_rejectsWrongCurrentStateAndTerminalStatuses() {
        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "OPEN"));
        assertServiceMessage("异常状态不允许从 OPEN 流转到 RESOLVED",
                () -> service.resolve(1L, 8001L, resolveRequest("RESOLVED", "处理"), "k"));

        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "IGNORED"));
        assertServiceMessage("异常状态不允许从 IGNORED 流转到 RESOLVED",
                () -> service.resolve(1L, 8001L, resolveRequest("RESOLVED", "处理"), "k"));

        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "CLOSED"));
        assertServiceMessage("异常状态不允许从 CLOSED 流转到 IGNORED",
                () -> service.resolve(1L, 8001L, resolveRequest("IGNORED", "处理"), "k"));
    }

    @Test
    void resolve_txRejectsInvalidTargetWhenCalledDirectly() {
        ExpenseException current = exception(8001L, 1L, "PROCESSING");
        when(exceptionMapper.lockById(8001L)).thenReturn(current);
        assertServiceMessage("异常处理目标状态不正确：CLOSED",
                () -> realTx.resolve(current, "CLOSED", "处理", null, operator, "k", "f"));
    }

    @Test
    void close_resolvedToClosedAuditsAndRecords() {
        ExpenseException current = exception(8001L, 1L, "RESOLVED");
        current.setResolution("已处理");
        current.setResolvedBy(2L);
        current.setResolvedAt(LocalDateTime.of(2026, 1, 31, 10, 0));
        when(exceptionMapper.selectById(8001L)).thenReturn(current);
        when(exceptionMapper.lockById(8001L)).thenReturn(current);
        ExpenseExceptionVO vo = service.close(1L, 8001L, null, "k");
        assertEquals("CLOSED", vo.getExceptionStatus());
        assertEquals("已处理", vo.getResolution());
        assertEquals("2", vo.getResolvedBy());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(8001L), eq(StatusLog.DIM_BUSINESS),
                eq("RESOLVED"), eq("CLOSED"), eq("CLOSE"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8001L), eq(1L), eq(2L));
    }

    @Test
    void close_rejectsNonResolvedStatuses() {
        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "OPEN"));
        assertServiceMessage("仅 RESOLVED 状态异常记录允许关闭：OPEN",
                () -> service.close(1L, 8001L, null, "k"));

        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "PROCESSING"));
        assertServiceMessage("仅 RESOLVED 状态异常记录允许关闭：PROCESSING",
                () -> service.close(1L, 8001L, null, "k"));

        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "IGNORED"));
        assertServiceMessage("仅 RESOLVED 状态异常记录允许关闭：IGNORED",
                () -> service.close(1L, 8001L, null, "k"));

        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "CLOSED"));
        assertServiceMessage("仅 RESOLVED 状态异常记录允许关闭：CLOSED",
                () -> service.close(1L, 8001L, null, "k"));
    }

    @Test
    void close_rejectsMissingResolutionOrHandler() {
        ExpenseException noResolution = exception(8001L, 1L, "RESOLVED");
        noResolution.setResolvedBy(2L);
        when(exceptionMapper.selectById(8001L)).thenReturn(noResolution);
        when(exceptionMapper.lockById(8001L)).thenReturn(noResolution);
        assertServiceMessage("异常记录缺少处理结果或处理人，无法关闭",
                () -> service.close(1L, 8001L, null, "k"));

        ExpenseException noHandler = exception(8001L, 1L, "RESOLVED");
        noHandler.setResolution("已处理");
        when(exceptionMapper.selectById(8001L)).thenReturn(noHandler);
        when(exceptionMapper.lockById(8001L)).thenReturn(noHandler);
        assertServiceMessage("异常记录缺少处理结果或处理人，无法关闭",
                () -> service.close(1L, 8001L, null, "k"));
    }

    @Test
    void handle_casFailureThrowsOptimisticLockMessage() {
        ExpenseException current = exception(8001L, 1L, "OPEN");
        when(exceptionMapper.selectById(8001L)).thenReturn(current);
        when(exceptionMapper.lockById(8001L)).thenReturn(current);
        when(exceptionMapper.update(isNull(), any())).thenReturn(0);
        assertServiceMessage("异常记录已被他人修改或删除，请刷新后重试",
                () -> service.handle(1L, 8001L, null, null, "k"));
    }

    @Test
    void detail_andPage_areCompanyIsolatedAndValidated() {
        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 2L, "OPEN"));
        assertServiceMessage("异常记录不存在", () -> service.detail(1L, 8001L));

        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "OPEN"));
        ExpenseExceptionVO vo = service.detail(1L, 8001L);
        assertEquals("8001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-EEX000001", vo.getExceptionNo());
        assertEquals("100", vo.getBusinessId());

        ExpenseExceptionQuery badSeverity = new ExpenseExceptionQuery();
        badSeverity.setCompanyId(1L);
        badSeverity.setSeverity("BAD");
        assertServiceMessage("严重程度不正确：BAD", () -> service.page(badSeverity));

        ExpenseExceptionQuery badStatus = new ExpenseExceptionQuery();
        badStatus.setCompanyId(1L);
        badStatus.setExceptionStatus("BAD");
        assertServiceMessage("异常状态不正确：BAD", () -> service.page(badStatus));

        Page<ExpenseException> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(exception(8001L, 1L, "OPEN")));
        when(exceptionMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseExceptionQuery query = new ExpenseExceptionQuery();
        query.setCompanyId(1L);
        query.setExceptionType("duplicate");
        query.setBusinessType("expense");
        query.setExceptionStatus("open");
        query.setAssignedEmployeeId(900L);
        query.setKeyword("GAD");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("OPEN", result.getRecords().get(0).getExceptionStatus());
    }

    @Test
    void handle_replaysIdempotentResultWithoutUpdates() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(8001L);
        when(exceptionMapper.selectById(8001L)).thenReturn(exception(8001L, 1L, "PROCESSING"));
        ExpenseExceptionVO vo = service.handle(1L, 8001L, null, null, "k");
        assertEquals("PROCESSING", vo.getExceptionStatus());
        verify(exceptionMapper, never()).lockById(any());
        verify(exceptionMapper, never()).update(isNull(), any());
    }

    @Test
    void stateMachine_exceptionMatrix() {
        assertTrue(ExpenseFinanceConstants.canExceptionTransit("OPEN", "PROCESSING"));
        assertTrue(!ExpenseFinanceConstants.canExceptionTransit("OPEN", "RESOLVED"));
        assertTrue(ExpenseFinanceConstants.canExceptionTransit("PROCESSING", "RESOLVED"));
        assertTrue(ExpenseFinanceConstants.canExceptionTransit("PROCESSING", "IGNORED"));
        assertTrue(ExpenseFinanceConstants.canExceptionTransit("RESOLVED", "CLOSED"));
        assertTrue(!ExpenseFinanceConstants.canExceptionTransit("IGNORED", "CLOSED"));
        assertTrue(!ExpenseFinanceConstants.canExceptionTransit("IGNORED", "PROCESSING"));
        assertTrue(!ExpenseFinanceConstants.canExceptionTransit("CLOSED", "PROCESSING"));
        assertTrue(!ExpenseFinanceConstants.canExceptionTransit("RESOLVED", "IGNORED"));
        assertTrue(ExpenseFinanceConstants.isExceptionTerminal("IGNORED"));
        assertTrue(ExpenseFinanceConstants.isExceptionTerminal("CLOSED"));
        assertTrue(!ExpenseFinanceConstants.isExceptionTerminal("RESOLVED"));
        assertEquals(List.of("RESOLVED", "IGNORED"),
                ExpenseFinanceConstants.EXCEPTION_RESOLVE_TARGETS);
    }
}
