package com.bory.gad.resource.usage;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceLoan;
import com.bory.gad.resource.usage.domain.ResourceLoanLine;
import com.bory.gad.resource.usage.mapper.ResourceLoanLineMapper;
import com.bory.gad.resource.usage.mapper.ResourceLoanMapper;
import com.bory.gad.resource.usage.service.impl.ResourceLoanTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * 办公资源借用写事务守卫：建单唯一键翻译/明细落库/审计与幂等键、草稿修改明细替换与保留、
 * 提交/借出确认（明细与资源档案状态回写）/驳回（状态日志+复核留痕）、归还验收（部分/全部归还与资源释放）、
 * 逾期标记与取消的 CAS 失败回滚与审计截断。
 */
class ResourceLoanTxGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_LOAN;

    private ResourceLoanMapper loanMapper;

    private ResourceLoanLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceLoanTxService txService;

    @BeforeEach
    void setUp() {
        loanMapper = mock(ResourceLoanMapper.class);
        lineMapper = mock(ResourceLoanLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceLoanTxService(loanMapper, lineMapper, archiveMapper, auditTrail,
                idempotencyGuard);
    }

    private ResourceLoan loan(long id, long companyId, String status) {
        ResourceLoan loan = new ResourceLoan();
        loan.setId(id);
        loan.setCompanyId(companyId);
        loan.setLoanNo("GAD-RL-000001");
        loan.setBorrowerId(5L);
        loan.setLoanPurpose("项目外借");
        loan.setStatus(status);
        return loan;
    }

    private ResourceLoanLine line(long id, long loanId, long resourceId) {
        ResourceLoanLine line = new ResourceLoanLine();
        line.setId(id);
        line.setLoanId(loanId);
        line.setLineNo(1);
        line.setResourceId(resourceId);
        line.setLoanQty(new BigDecimal("2"));
        line.setReturnedQty(BigDecimal.ZERO);
        line.setLineStatus(UsageConstants.LOAN_LINE_STATUS_PENDING);
        return line;
    }

    private ResourceArchive resource(long id, long companyId) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setStatus(UsageConstants.RESOURCE_STATUS_AVAILABLE);
        return resource;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsLoanLinesAuditAndIdempotency() {
        ResourceLoan loan = loan(0L, 1L, null);
        loan.setId(null);
        ResourceLoanLine line = line(0L, 0L, 10L);
        line.setId(null);
        doAnswer(invocation -> {
            invocation.<ResourceLoan>getArgument(0).setId(300L);
            return 1;
        }).when(loanMapper).insert(any(ResourceLoan.class));

        Long result = txService.create(loan, List.of(line), operator, "k", "fp");

        assertEquals(300L, result);
        verify(loanMapper).insert(loan);
        assertEquals(UsageConstants.LOAN_STATUS_DRAFT, loan.getStatus());
        assertEquals(2L, loan.getBorrowerId());
        assertNotNull(loan.getCreatedAt());
        assertNull(line.getId());
        assertEquals(300L, line.getLoanId());
        assertEquals(BigDecimal.ZERO, line.getReturnedQty());
        assertEquals(UsageConstants.LOAN_LINE_STATUS_PENDING, line.getLineStatus());
        assertNotNull(line.getCreatedAt());
        assertNotNull(line.getUpdatedAt());
        verify(lineMapper).insert(line);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(UsageConstants.LOAN_STATUS_DRAFT), eq(UsageConstants.ACTION_CREATE), eq(operator),
                eq("项目外借"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(loanMapper.insert(any(ResourceLoan.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(loan(0L, 1L, null), List.of(), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("借用单号已存在"));
        verify(lineMapper, never()).insert(any(ResourceLoanLine.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ update

    @Test
    void update_rejectsStaleRow() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        ResourceLoan patch = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, null, true, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用单已被他人修改或删除"));
        verify(lineMapper, never()).delete(any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_replacesLinesWhenRequested() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        ResourceLoan patch = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        patch.setLoanPurpose("新用途");
        ResourceLoanLine line = line(0L, 0L, 10L);
        when(loanMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, List.of(line), true, operator, "k", "fp");

        verify(loanMapper).update(isNull(), any());
        verify(lineMapper).delete(any());
        assertEquals(300L, line.getLoanId());
        assertEquals(UsageConstants.LOAN_LINE_STATUS_PENDING, line.getLineStatus());
        assertEquals(BigDecimal.ZERO, line.getReturnedQty());
        assertNotNull(line.getCreatedAt());
        assertNotNull(line.getUpdatedAt());
        verify(lineMapper).insert(line);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_DRAFT), eq(UsageConstants.LOAN_STATUS_DRAFT),
                eq(UsageConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void update_keepsLinesWhenNotReplacing() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        ResourceLoan patch = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, null, false, operator, "k", "fp");

        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ResourceLoanLine.class));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ submit

    @Test
    void submit_rejectsStaleRow() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用单已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void submit_persistsAuditAndIdempotency() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.update(any(), any())).thenReturn(1);

        txService.submit(current, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_DRAFT), eq(UsageConstants.LOAN_STATUS_SUBMITTED),
                eq(UsageConstants.ACTION_SUBMIT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ confirm

    @Test
    void confirm_updatesLoanLinesAndResources() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        ResourceLoanLine line = line(400L, 300L, 10L);
        ResourceArchive archive = resource(10L, 1L);
        when(loanMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, List.of(line), List.of(archive), operator, "k", "fp");

        verify(loanMapper).update(isNull(), any());
        verify(lineMapper).update(isNull(), any());
        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_SUBMITTED), eq(UsageConstants.LOAN_STATUS_BORROWED),
                eq(UsageConstants.ACTION_CONFIRM), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void confirm_rejectsStaleLoan() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        ResourceLoanLine line = line(400L, 300L, 10L);
        ResourceArchive archive = resource(10L, 1L);
        when(loanMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(line), List.of(archive), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用单已被他人修改或删除"));
        verify(lineMapper, never()).update(any(), any());
        verify(archiveMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsStaleLine() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        ResourceLoanLine line = line(400L, 300L, 10L);
        ResourceArchive archive = resource(10L, 1L);
        when(loanMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(line), List.of(archive), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用明细已被他人修改或删除"));
        verify(archiveMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsStaleArchive() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        ResourceLoanLine line = line(400L, 300L, 10L);
        ResourceArchive archive = resource(10L, 1L);
        when(loanMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(line), List.of(archive), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ reject

    @Test
    void reject_persistsStatusLogAndReview() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        when(loanMapper.update(any(), any())).thenReturn(1);

        txService.reject(current, "资料不全", operator, "k", "fp");

        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_SUBMITTED), eq(UsageConstants.LOAN_STATUS_REJECTED),
                eq(UsageConstants.ACTION_REJECT), eq(operator), eq("资料不全"));
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RL-000001"),
                eq(UsageConstants.ACTION_REJECT),
                eq(UsageConstants.LOAN_STATUS_SUBMITTED), eq(UsageConstants.LOAN_STATUS_REJECTED),
                eq(operator), eq("资料不全"), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void reject_rejectsStaleRow() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        when(loanMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.reject(current, "资料不全", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用单已被他人修改或删除"));
        verify(auditTrail, never()).logReview(any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void reject_truncatesOverlongReason() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        String longReason = "驳回原因".repeat(200);
        when(loanMapper.update(any(), any())).thenReturn(1);

        txService.reject(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RL-000001"),
                eq(UsageConstants.ACTION_REJECT),
                eq(UsageConstants.LOAN_STATUS_SUBMITTED), eq(UsageConstants.LOAN_STATUS_REJECTED),
                eq(operator), reasonCaptor.capture(), isNull());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, reasonCaptor.getValue().length());
    }

    // ------------------------------------------------------------ returnLines

    @Test
    void returnLines_partialReturnAuditsAndSkipsResourceRelease() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        ResourceLoanLine update = new ResourceLoanLine();
        update.setId(400L);
        update.setReturnedQty(new BigDecimal("1"));
        update.setLineStatus(UsageConstants.LOAN_LINE_STATUS_PARTIAL_RETURN);
        update.setConditionAfter("轻微磨损");
        when(loanMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);

        txService.returnLines(current, List.of(update), List.of(), false, operator, "k", "fp");

        verify(loanMapper).update(isNull(), any());
        verify(lineMapper).update(isNull(), any());
        verify(archiveMapper, never()).update(any(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_BORROWED), eq(UsageConstants.LOAN_STATUS_PARTIAL_RETURN),
                eq(UsageConstants.ACTION_RETURN), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void returnLines_fullReturnReleasesResourcesAndAudits() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_PARTIAL_RETURN);
        ResourceLoanLine update = new ResourceLoanLine();
        update.setId(400L);
        update.setReturnedQty(new BigDecimal("2"));
        update.setLineStatus(UsageConstants.LOAN_LINE_STATUS_RETURNED);
        when(loanMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(1);

        txService.returnLines(current, List.of(update), List.of(10L), true, operator, "k", "fp");

        verify(archiveMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_PARTIAL_RETURN), eq(UsageConstants.LOAN_STATUS_RETURNED),
                eq(UsageConstants.ACTION_RETURN), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void returnLines_rejectsStaleLoan() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        when(loanMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.returnLines(current, List.of(), List.of(), true, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用单已被他人修改或删除"));
        verify(lineMapper, never()).update(any(), any());
        verify(archiveMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void returnLines_rejectsStaleLine() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        ResourceLoanLine update = new ResourceLoanLine();
        update.setId(400L);
        update.setReturnedQty(new BigDecimal("2"));
        update.setLineStatus(UsageConstants.LOAN_LINE_STATUS_RETURNED);
        when(loanMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.returnLines(current, List.of(update), List.of(10L), true, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用明细已被他人修改或删除"));
        verify(archiveMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void returnLines_rejectsStaleArchive() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        ResourceLoanLine update = new ResourceLoanLine();
        update.setId(400L);
        update.setReturnedQty(new BigDecimal("2"));
        update.setLineStatus(UsageConstants.LOAN_LINE_STATUS_RETURNED);
        when(loanMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);
        when(archiveMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.returnLines(current, List.of(update), List.of(10L), true, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源档案已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ overdue

    @Test
    void overdue_updatesLoanAndActiveLines() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        when(loanMapper.update(any(), any())).thenReturn(1);
        when(lineMapper.update(any(), any())).thenReturn(1);

        txService.overdue(current, operator, "k", "fp");

        verify(loanMapper).update(isNull(), any());
        verify(lineMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_BORROWED), eq(UsageConstants.LOAN_STATUS_OVERDUE),
                eq(UsageConstants.ACTION_OVERDUE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void overdue_rejectsStaleLoan() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_BORROWED);
        when(loanMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.overdue(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用单已被他人修改或删除"));
        verify(lineMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ cancel

    @Test
    void cancel_persistsAuditAndIdempotency() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, "计划变更", operator, "k", "fp");

        verify(loanMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_DRAFT), eq(UsageConstants.LOAN_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), eq("计划变更"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void cancel_rejectsStaleRow() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_DRAFT);
        when(loanMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, "计划变更", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源借用单已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_truncatesOverlongReason() {
        ResourceLoan current = loan(300L, 1L, UsageConstants.LOAN_STATUS_SUBMITTED);
        String longReason = "取消原因".repeat(200);
        when(loanMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.LOAN_STATUS_SUBMITTED), eq(UsageConstants.LOAN_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), reasonCaptor.capture());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, reasonCaptor.getValue().length());
    }
}
