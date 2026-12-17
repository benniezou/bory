package com.bory.gad.expense.finance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFile;
import com.bory.gad.expense.finance.dto.ExpenseFileBindRequest;
import com.bory.gad.expense.finance.dto.ExpenseFileQuery;
import com.bory.gad.expense.finance.mapper.ExpenseFileMapper;
import com.bory.gad.expense.finance.service.impl.ExpenseFileServiceImpl;
import com.bory.gad.expense.finance.service.impl.ExpenseFileTxService;
import com.bory.gad.expense.finance.vo.ExpenseFileVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政费用附件关联守卫（GAD-10 批次8C）：
 * 费用单同公司存在、file_relation_id 正整数、附件分类固定枚举；
 * (company_id, expense_id, file_relation_id) 唯一：ACTIVE 重复绑定拒绝、INACTIVE 可重新绑定回 ACTIVE；
 * 解绑仅 ACTIVE → INACTIVE 且重复解绑拒绝；公司隔离列表/详情；审计、幂等与 CAS 守卫；不物理删除。
 */
class ExpenseFileGuardTest extends ExpenseFinanceGuardTestBase {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_FILE;

    private ExpenseFileMapper fileMapper;
    private ExpenseBillMapper billMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ExpenseFileTxService realTx;
    private ExpenseFileServiceImpl service;

    @BeforeEach
    void setUp() {
        fileMapper = mock(ExpenseFileMapper.class);
        billMapper = mock(ExpenseBillMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        realTx = new ExpenseFileTxService(fileMapper, auditTrail, idempotencyGuard);
        service = new ExpenseFileServiceImpl(realTx, fileMapper, billMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(fileMapper.insert(any(ExpenseFile.class))).thenAnswer(invocation -> {
            ExpenseFile entity = invocation.getArgument(0);
            entity.setId(9001L);
            return 1;
        });
        when(fileMapper.update(isNull(), any())).thenReturn(1);
    }

    private static ExpenseFileBindRequest bindRequest() {
        ExpenseFileBindRequest request = new ExpenseFileBindRequest();
        request.setCompanyId(1L);
        request.setExpenseId(3001L);
        request.setFileRelationId(4001L);
        request.setFileCategory("invoice");
        return request;
    }

    private static ExpenseBill bill(long id, long companyId) {
        ExpenseBill bill = new ExpenseBill();
        bill.setId(id);
        bill.setCompanyId(companyId);
        return bill;
    }

    private static ExpenseFile file(long id, long companyId, String category, String status) {
        ExpenseFile file = new ExpenseFile();
        file.setId(id);
        file.setCompanyId(companyId);
        file.setExpenseId(3001L);
        file.setFileRelationId(4001L);
        file.setFileCategory(category);
        file.setRelationStatus(status);
        file.setCreatedBy(2L);
        file.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        return file;
    }

    private static void assertServiceMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    @Test
    void bind_newRelationCreatesActiveWithAuditAndRecord() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L));
        when(fileMapper.selectOne(any())).thenReturn(null);
        String id = service.bind(bindRequest(), "k");
        assertEquals("9001", id);
        ArgumentCaptor<ExpenseFile> captor = ArgumentCaptor.forClass(ExpenseFile.class);
        verify(fileMapper).insert(captor.capture());
        ExpenseFile saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(3001L, saved.getExpenseId());
        assertEquals(4001L, saved.getFileRelationId());
        assertEquals("INVOICE", saved.getFileCategory());
        assertEquals("ACTIVE", saved.getRelationStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9001L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("ACTIVE"), eq("BIND"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9001L), eq(1L), eq(2L));
    }

    @Test
    void bind_rejectsDuplicateActiveBinding() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L));
        when(fileMapper.selectOne(any())).thenReturn(file(9001L, 1L, "INVOICE", "ACTIVE"));
        assertServiceMessage("费用附件关联已存在，请勿重复绑定",
                () -> service.bind(bindRequest(), "k"));
        verify(fileMapper, never()).insert(any(ExpenseFile.class));
        verify(fileMapper, never()).update(isNull(), any());
    }

    @Test
    void bind_rebindsInactiveRelationBackToActive() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L));
        ExpenseFile inactive = file(9001L, 1L, "OTHER", "INACTIVE");
        when(fileMapper.selectOne(any())).thenReturn(inactive);
        when(fileMapper.lockById(9001L)).thenReturn(inactive);
        ExpenseFileBindRequest request = bindRequest();
        request.setFileCategory("receipt");
        String id = service.bind(request, "k");
        assertEquals("9001", id);
        assertEquals("ACTIVE", inactive.getRelationStatus());
        assertEquals("RECEIPT", inactive.getFileCategory());
        assertEquals(2L, inactive.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9001L), eq(StatusLog.DIM_BUSINESS),
                eq("INACTIVE"), eq("ACTIVE"), eq("REBIND"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9001L), eq(1L), eq(2L));
        verify(fileMapper, never()).insert(any(ExpenseFile.class));
    }

    @Test
    void bind_rejectsInvalidCategoryAndMissingFields() {
        ExpenseFileBindRequest badCategory = bindRequest();
        badCategory.setFileCategory("license");
        assertServiceMessage("附件分类不正确：LICENSE",
                () -> service.bind(badCategory, "k"));

        ExpenseFileBindRequest noExpense = bindRequest();
        noExpense.setExpenseId(null);
        assertServiceMessage("费用单ID不能为空", () -> service.bind(noExpense, "k"));

        ExpenseFileBindRequest zeroRelation = bindRequest();
        zeroRelation.setFileRelationId(0L);
        assertServiceMessage("公共附件关系ID不能为空",
                () -> service.bind(zeroRelation, "k"));

        ExpenseFileBindRequest noCompany = bindRequest();
        noCompany.setCompanyId(null);
        assertServiceMessage("缺少公司ID", () -> service.bind(noCompany, "k"));
    }

    @Test
    void bind_rejectsMissingOrCrossCompanyBill() {
        when(billMapper.selectById(3001L)).thenReturn(null);
        assertServiceMessage("费用单不存在或无权访问", () -> service.bind(bindRequest(), "k"));

        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 2L));
        assertServiceMessage("费用单不存在或无权访问", () -> service.bind(bindRequest(), "k"));
    }

    @Test
    void bind_translatesDuplicateKeyOnInsert() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L));
        when(fileMapper.selectOne(any())).thenReturn(null);
        when(fileMapper.insert(any(ExpenseFile.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertServiceMessage("费用附件关联已存在", () -> service.bind(bindRequest(), "k"));
    }

    @Test
    void bind_replaysIdempotentResultWithoutLookups() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(9001L);
        assertEquals("9001", service.bind(bindRequest(), "k"));
        verify(billMapper, never()).selectById(any());
        verify(fileMapper, never()).insert(any(ExpenseFile.class));
        verify(fileMapper, never()).selectOne(any());
    }

    @Test
    void bind_txRejectsRebindOnActiveLockedRow() {
        ExpenseFile active = file(9001L, 1L, "INVOICE", "ACTIVE");
        when(fileMapper.lockById(9001L)).thenReturn(active);
        assertServiceMessage("附件关联已处于绑定状态，不能重复绑定",
                () -> realTx.rebind(active, "INVOICE", null, operator, "k", "f"));
    }

    @Test
    void unbind_activeToInactiveAuditsAndRecords() {
        ExpenseFile active = file(9001L, 1L, "INVOICE", "ACTIVE");
        when(fileMapper.selectById(9001L)).thenReturn(active);
        when(fileMapper.lockById(9001L)).thenReturn(active);
        ExpenseFileVO vo = service.unbind(1L, 9001L, null, "k");
        assertEquals("INACTIVE", vo.getRelationStatus());
        assertEquals("9001", vo.getId());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9001L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("INACTIVE"), eq("UNBIND"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9001L), eq(1L), eq(2L));
    }

    @Test
    void unbind_rejectsRepeatUnbindAndCompanyIsolation() {
        when(fileMapper.selectById(9001L))
                .thenReturn(file(9001L, 1L, "INVOICE", "INACTIVE"));
        assertServiceMessage("附件关联已解绑，不能重复解绑",
                () -> service.unbind(1L, 9001L, null, "k"));

        when(fileMapper.selectById(9001L))
                .thenReturn(file(9001L, 2L, "INVOICE", "ACTIVE"));
        assertServiceMessage("附件关联不存在", () -> service.unbind(1L, 9001L, null, "k"));

        when(fileMapper.selectById(9001L)).thenReturn(null);
        assertServiceMessage("附件关联不存在", () -> service.unbind(1L, 9001L, null, "k"));
    }

    @Test
    void unbind_casFailureThrowsOptimisticLockMessage() {
        ExpenseFile active = file(9001L, 1L, "INVOICE", "ACTIVE");
        when(fileMapper.selectById(9001L)).thenReturn(active);
        when(fileMapper.lockById(9001L)).thenReturn(active);
        when(fileMapper.update(isNull(), any())).thenReturn(0);
        assertServiceMessage("附件关联已被他人修改或删除，请刷新后重试",
                () -> service.unbind(1L, 9001L, null, "k"));
    }

    @Test
    void unbind_replaysIdempotentResultWithoutUpdates() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(9001L);
        when(fileMapper.selectById(9001L)).thenReturn(file(9001L, 1L, "INVOICE", "INACTIVE"));
        ExpenseFileVO vo = service.unbind(1L, 9001L, null, "k");
        assertEquals("INACTIVE", vo.getRelationStatus());
        verify(fileMapper, never()).lockById(any());
        verify(fileMapper, never()).update(isNull(), any());
    }

    @Test
    void detail_returnsStringVoAndIsCompanyIsolated() {
        when(fileMapper.selectById(9001L)).thenReturn(file(9001L, 2L, "INVOICE", "ACTIVE"));
        assertServiceMessage("附件关联不存在", () -> service.detail(1L, 9001L));

        when(fileMapper.selectById(9001L)).thenReturn(file(9001L, 1L, "INVOICE", "ACTIVE"));
        ExpenseFileVO vo = service.detail(1L, 9001L);
        assertEquals("9001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("3001", vo.getExpenseId());
        assertEquals("4001", vo.getFileRelationId());
        assertEquals("INVOICE", vo.getFileCategory());
        assertEquals("ACTIVE", vo.getRelationStatus());
        assertEquals("2", vo.getCreatedBy());
        assertNotNull(vo.getCreatedAt());
    }

    @Test
    void page_validatesFiltersAndMapsRecords() {
        ExpenseFileQuery badCategory = new ExpenseFileQuery();
        badCategory.setCompanyId(1L);
        badCategory.setFileCategory("BAD");
        assertServiceMessage("附件分类不正确：BAD", () -> service.page(badCategory));

        ExpenseFileQuery badStatus = new ExpenseFileQuery();
        badStatus.setCompanyId(1L);
        badStatus.setRelationStatus("BAD");
        assertServiceMessage("关联状态不正确：BAD", () -> service.page(badStatus));

        Page<ExpenseFile> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(file(9001L, 1L, "INVOICE", "ACTIVE")));
        when(fileMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseFileQuery query = new ExpenseFileQuery();
        query.setCompanyId(1L);
        query.setExpenseId(3001L);
        query.setFileCategory("invoice");
        query.setRelationStatus("active");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9001", result.getRecords().get(0).getId());
    }

    @Test
    void constants_fileCategoriesAndStatuses() {
        assertEquals(List.of("INVOICE", "RECEIPT", "CONTRACT", "PROOF", "OTHER"),
                ExpenseFinanceConstants.FILE_CATEGORIES);
        assertEquals(List.of("ACTIVE", "INACTIVE"), ExpenseFinanceConstants.FILE_STATUSES);
    }
}
