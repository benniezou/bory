package com.bory.gad.expense.bill;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.base.ExpenseGuardTestBase;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.domain.ExpenseBillLine;
import com.bory.gad.expense.bill.dto.ExpenseBillLineQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillLineReplaceRequest;
import com.bory.gad.expense.bill.dto.ExpenseBillLineRequest;
import com.bory.gad.expense.bill.mapper.ExpenseBillLineMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.bill.service.impl.ExpenseBillLineServiceImpl;
import com.bory.gad.expense.bill.service.impl.ExpenseBillLineTxService;
import com.bory.gad.expense.bill.vo.ExpenseBillLineVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政费用明细守卫：(expense_id, line_no) 唯一、行号自动/指定、仅 DRAFT 主单可增改删/整体替换、
 * 金额平衡与税率/数量校验、分类停用校验、主单金额联动（CAS+version）、审计与幂等回放。
 */
class ExpenseBillLineGuardTest extends ExpenseGuardTestBase {

    private ExpenseBillLineMapper lineMapper;
    private ExpenseBillMapper billMapper;
    private ExpenseCategoryMapper categoryMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ExpenseBillLineServiceImpl service;

    @BeforeEach
    void setUp() {
        lineMapper = mock(ExpenseBillLineMapper.class);
        billMapper = mock(ExpenseBillMapper.class);
        categoryMapper = mock(ExpenseCategoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ExpenseBillLineTxService realTx = new ExpenseBillLineTxService(lineMapper, billMapper, auditTrail,
                idempotencyGuard);
        service = new ExpenseBillLineServiceImpl(realTx, lineMapper, billMapper, categoryMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(lineMapper.insert(any(ExpenseBillLine.class))).thenAnswer(invocation -> {
            ExpenseBillLine entity = invocation.getArgument(0);
            entity.setId(5001L);
            return 1;
        });
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.delete(any())).thenReturn(1);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(billMapper.update(isNull(), any())).thenReturn(1);
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L, "ACTIVE"));
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT"));
    }

    private static ExpenseCategory category(long id, long companyId, String status) {
        ExpenseCategory category = new ExpenseCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryName("差旅费");
        category.setStatus(status);
        return category;
    }

    private static ExpenseBill bill(long id, long companyId, String status) {
        ExpenseBill bill = new ExpenseBill();
        bill.setId(id);
        bill.setCompanyId(companyId);
        bill.setExpenseNo("GAD-EXP-000001");
        bill.setExpenseTitle("出差费用");
        bill.setExpenseType("DIRECT");
        bill.setSourceDomain("GAD");
        bill.setSourceBusinessType("MEAL");
        bill.setExpenseCategoryId(10L);
        bill.setExpenseDate(LocalDate.of(2026, 1, 15));
        bill.setCurrencyCode("CNY");
        bill.setNetAmount(BigDecimal.ZERO);
        bill.setTaxAmount(BigDecimal.ZERO);
        bill.setGrossAmount(BigDecimal.ZERO);
        bill.setExpenseStatus(status);
        bill.setFinanceStatus("NOT_SENT");
        bill.setVersion(0);
        bill.setCreatedBy(7L);
        return bill;
    }

    private static ExpenseBillLine existingLine(long id, long expenseId, int lineNo, String net,
                                                String tax, String gross) {
        ExpenseBillLine line = new ExpenseBillLine();
        line.setId(id);
        line.setExpenseId(expenseId);
        line.setLineNo(lineNo);
        line.setLineDescription("已有明细");
        line.setExpenseCategoryId(10L);
        line.setNetAmount(new BigDecimal(net));
        line.setTaxAmount(new BigDecimal(tax));
        line.setGrossAmount(new BigDecimal(gross));
        return line;
    }

    private static ExpenseBillLineRequest request() {
        ExpenseBillLineRequest request = new ExpenseBillLineRequest();
        request.setCompanyId(1L);
        request.setExpenseId(4001L);
        request.setLineDescription(" 机票 ");
        request.setExpenseCategoryId(10L);
        request.setQuantity(new BigDecimal("2"));
        request.setUnitCode("次");
        request.setUnitPrice(new BigDecimal("50"));
        request.setNetAmount(new BigDecimal("100"));
        request.setTaxRate(new BigDecimal("0.06"));
        request.setTaxAmount(new BigDecimal("6"));
        request.setGrossAmount(new BigDecimal("106"));
        return request;
    }

    // ------------------------------------------------------------ 新增

    @Test
    void add_autoAssignsLineNoAndSyncsBillTotals() {
        String id = service.add(request(), "k");
        assertEquals("5001", id);
        ArgumentCaptor<ExpenseBillLine> captor = ArgumentCaptor.forClass(ExpenseBillLine.class);
        verify(lineMapper).insert(captor.capture());
        ExpenseBillLine saved = captor.getValue();
        assertEquals(1, saved.getLineNo());
        assertEquals(4001L, saved.getExpenseId());
        assertEquals("机票", saved.getLineDescription());
        assertEquals(0, new BigDecimal("100").compareTo(saved.getNetAmount()));
        assertEquals(0, new BigDecimal("6").compareTo(saved.getTaxAmount()));
        assertEquals(0, new BigDecimal("106").compareTo(saved.getGrossAmount()));
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_LINE"), eq(5001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("ADD"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE_LINE"), eq("k"), anyString(), eq(5001L),
                eq(1L), eq(2L));
    }

    @Test
    void add_keepsSpecifiedLineNo() {
        ExpenseBillLineRequest request = request();
        request.setLineNo(5);
        service.add(request, "k");
        ArgumentCaptor<ExpenseBillLine> captor = ArgumentCaptor.forClass(ExpenseBillLine.class);
        verify(lineMapper).insert(captor.capture());
        assertEquals(5, captor.getValue().getLineNo());
    }

    @Test
    void add_autoLineNoIncrementsFromExistingMax() {
        when(lineMapper.selectList(any())).thenReturn(List.of(
                existingLine(5009L, 4001L, 3, "10", "0", "10")));
        service.add(request(), "k");
        ArgumentCaptor<ExpenseBillLine> captor = ArgumentCaptor.forClass(ExpenseBillLine.class);
        verify(lineMapper).insert(captor.capture());
        assertEquals(4, captor.getValue().getLineNo());
    }

    @Test
    void add_rejectsDuplicateSpecifiedLineNo() {
        when(lineMapper.selectList(any())).thenReturn(List.of(
                existingLine(5009L, 4001L, 2, "10", "0", "10")));
        ExpenseBillLineRequest request = request();
        request.setLineNo(2);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request, "k"));
        assertTrue(ex.getMessage().contains("费用明细行号已存在"));
        verify(lineMapper, never()).insert(any(ExpenseBillLine.class));
    }

    @Test
    void add_rejectsNonDraftBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request(), "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用单允许维护明细，当前状态：SUBMITTED"));
        verify(lineMapper, never()).insert(any(ExpenseBillLine.class));
    }

    @Test
    void add_rejectsCrossCompanyBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 2L, "DRAFT"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request(), "k"));
        assertTrue(ex.getMessage().contains("费用单不存在或无权访问"));
    }

    @Test
    void add_rejectsInactiveCategory() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L, "INACTIVE"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request(), "k"));
        assertTrue(ex.getMessage().contains("费用分类已停用，不允许使用"));
    }

    @Test
    void add_rejectsUnbalancedLineAmounts() {
        ExpenseBillLineRequest request = request();
        request.setGrossAmount(new BigDecimal("107"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request, "k"));
        assertTrue(ex.getMessage().contains("费用明细含税金额必须等于不含税金额与税额之和"));
    }

    @Test
    void add_rejectsNonPositiveLineNo() {
        ExpenseBillLineRequest request = request();
        request.setLineNo(0);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request, "k"));
        assertTrue(ex.getMessage().contains("费用明细行号必须为正整数"));
    }

    @Test
    void add_rejectsNegativeQuantity() {
        ExpenseBillLineRequest request = request();
        request.setQuantity(new BigDecimal("-1"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request, "k"));
        assertTrue(ex.getMessage().contains("数量不能为负数"));
    }

    @Test
    void add_rejectsTaxRateOutOfRange() {
        ExpenseBillLineRequest request = request();
        request.setTaxRate(new BigDecimal("1.2"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request, "k"));
        assertTrue(ex.getMessage().contains("税率必须在 0 到 1 之间"));
    }

    @Test
    void add_rejectsBlankDescription() {
        ExpenseBillLineRequest request = request();
        request.setLineDescription("  ");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request, "k"));
        assertTrue(ex.getMessage().contains("明细说明不能为空"));
    }

    @Test
    void add_translatesDuplicateKeyRace() {
        when(lineMapper.insert(any(ExpenseBillLine.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request(), "k"));
        assertTrue(ex.getMessage().contains("费用明细行号已存在"));
        verify(billMapper, never()).update(isNull(), any());
    }

    @Test
    void add_billTotalsCasConflictThrows() {
        when(billMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.add(request(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    @Test
    void add_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(5001L);
        assertEquals("5001", service.add(request(), "k"));
        verify(lineMapper, never()).insert(any(ExpenseBillLine.class));
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_okRecomputesBillTotalsExcludingSelf() {
        ExpenseBillLine current = existingLine(5001L, 4001L, 1, "100", "6", "106");
        when(lineMapper.selectById(5001L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(current,
                existingLine(5002L, 4001L, 2, "50", "0", "50")));
        ExpenseBillLineRequest request = request();
        request.setNetAmount(new BigDecimal("60"));
        request.setTaxAmount(new BigDecimal("3"));
        request.setGrossAmount(new BigDecimal("63"));
        service.update(5001L, request, "k");
        verify(lineMapper).update(isNull(), any());
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_LINE"), eq(5001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("UPDATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE_LINE"), eq("k"), anyString(), eq(5001L),
                eq(1L), eq(2L));
    }

    @Test
    void update_rejectsDuplicateLineNo() {
        ExpenseBillLine current = existingLine(5001L, 4001L, 1, "100", "6", "106");
        when(lineMapper.selectById(5001L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(current,
                existingLine(5002L, 4001L, 2, "50", "0", "50")));
        ExpenseBillLineRequest request = request();
        request.setLineNo(2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(5001L, request, "k"));
        assertTrue(ex.getMessage().contains("费用明细行号已存在"));
        verify(lineMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsLineBelongingToAnotherBill() {
        ExpenseBillLine current = existingLine(5001L, 4999L, 1, "100", "6", "106");
        when(lineMapper.selectById(5001L)).thenReturn(current);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(5001L, request(), "k"));
        assertTrue(ex.getMessage().contains("费用明细不存在或无权访问"));
    }

    @Test
    void update_rejectsNonDraftBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(5001L, request(), "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用单允许维护明细"));
    }

    @Test
    void update_lineCasConflictThrows() {
        ExpenseBillLine current = existingLine(5001L, 4001L, 1, "100", "6", "106");
        when(lineMapper.selectById(5001L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(current));
        when(lineMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(5001L, request(), "k"));
        assertTrue(ex.getMessage().contains("行政费用明细已被他人修改或删除"));
    }

    @Test
    void update_translatesDuplicateKeyRace() {
        ExpenseBillLine current = existingLine(5001L, 4001L, 1, "100", "6", "106");
        when(lineMapper.selectById(5001L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(current));
        when(lineMapper.update(isNull(), any())).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(5001L, request(), "k"));
        assertTrue(ex.getMessage().contains("费用明细行号已存在"));
    }

    // ------------------------------------------------------------ 删除

    @Test
    void delete_okRecomputesBillTotals() {
        ExpenseBillLine current = existingLine(5001L, 4001L, 1, "100", "6", "106");
        when(lineMapper.selectById(5001L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(current,
                existingLine(5002L, 4001L, 2, "50", "0", "50")));
        service.delete(1L, 5001L, "k");
        verify(lineMapper).delete(any());
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_LINE"), eq(5001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("DELETE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE_LINE"), eq("k"), anyString(), eq(5001L),
                eq(1L), eq(2L));
    }

    @Test
    void delete_rejectsNonDraftBill() {
        when(lineMapper.selectById(5001L)).thenReturn(
                existingLine(5001L, 4001L, 1, "100", "6", "106"));
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.delete(1L, 5001L, "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用单允许维护明细"));
        verify(lineMapper, never()).delete(any());
    }

    @Test
    void delete_rejectsMissingLine() {
        when(lineMapper.selectById(5001L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.delete(1L, 5001L, "k"));
        assertTrue(ex.getMessage().contains("费用明细不存在或无权访问"));
    }

    @Test
    void delete_lineCasConflictThrows() {
        when(lineMapper.selectById(5001L)).thenReturn(
                existingLine(5001L, 4001L, 1, "100", "6", "106"));
        when(lineMapper.delete(any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.delete(1L, 5001L, "k"));
        assertTrue(ex.getMessage().contains("行政费用明细已被他人修改或删除"));
        verify(billMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 整体替换

    @Test
    void replace_assignsSequentialLineNosAndReturnsBillId() {
        ExpenseBillLineReplaceRequest replace = replaceRequest(item(), item());
        String billId = service.replace(replace, "k");
        assertEquals("4001", billId);
        verify(lineMapper).delete(any());
        ArgumentCaptor<ExpenseBillLine> captor = ArgumentCaptor.forClass(ExpenseBillLine.class);
        verify(lineMapper, times(2)).insert(captor.capture());
        List<ExpenseBillLine> inserted = captor.getAllValues();
        assertEquals(1, inserted.get(0).getLineNo());
        assertEquals(2, inserted.get(1).getLineNo());
        assertEquals(4001L, inserted.get(0).getExpenseId());
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_LINE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("REPLACE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE_LINE"), eq("k"), anyString(), eq(4001L),
                eq(1L), eq(2L));
    }

    @Test
    void replace_rejectsDuplicateLineNos() {
        ExpenseBillLineRequest first = item();
        first.setLineNo(1);
        ExpenseBillLineRequest second = item();
        second.setLineNo(1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(first, second), "k"));
        assertTrue(ex.getMessage().contains("费用明细行号已存在"));
        verify(lineMapper, never()).delete(any());
    }

    @Test
    void replace_rejectsItemCompanyMismatch() {
        ExpenseBillLineRequest item = item();
        item.setCompanyId(2L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(item), "k"));
        assertTrue(ex.getMessage().contains("请求体公司ID与路径公司ID不一致"));
    }

    @Test
    void replace_rejectsItemExpenseMismatch() {
        ExpenseBillLineRequest item = item();
        item.setExpenseId(4999L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(item), "k"));
        assertTrue(ex.getMessage().contains("明细行费用单ID与替换目标不一致"));
    }

    @Test
    void replace_rejectsNonDraftBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(item()), "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用单允许维护明细"));
        verify(lineMapper, never()).delete(any());
    }

    @Test
    void replace_rejectsInactiveCategory() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L, "INACTIVE"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(item()), "k"));
        assertTrue(ex.getMessage().contains("费用分类已停用，不允许使用"));
    }

    @Test
    void replace_emptyItemsZeroesBillTotals() {
        ExpenseBillLineReplaceRequest replace = new ExpenseBillLineReplaceRequest();
        replace.setCompanyId(1L);
        replace.setExpenseId(4001L);
        replace.setItems(List.of());
        assertEquals("4001", service.replace(replace, "k"));
        verify(lineMapper).delete(any());
        verify(lineMapper, never()).insert(any(ExpenseBillLine.class));
        verify(billMapper).update(isNull(), any());
    }

    @Test
    void replace_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(4001L);
        assertEquals("4001", service.replace(replaceRequest(item()), "k"));
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(ExpenseBillLine.class));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_returnsVOAndRejectsCrossCompany() {
        when(lineMapper.selectById(5001L)).thenReturn(
                existingLine(5001L, 4001L, 2, "100", "6", "106"));
        ExpenseBillLineVO vo = service.detail(1L, 5001L);
        assertEquals("5001", vo.getId());
        assertEquals("4001", vo.getExpenseId());
        assertEquals(2, vo.getLineNo());
        assertEquals("100", vo.getNetAmount());
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 2L, "DRAFT"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 5001L));
        assertTrue(ex.getMessage().contains("费用明细不存在或无权访问"));
    }

    @Test
    void page_mapsRecordsToVO() {
        Page<ExpenseBillLine> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(existingLine(5001L, 4001L, 1, "100", "6", "106")));
        when(lineMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseBillLineQuery query = new ExpenseBillLineQuery();
        query.setCompanyId(1L);
        query.setExpenseId(4001L);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        ExpenseBillLineVO vo = result.getRecords().get(0);
        assertEquals("5001", vo.getId());
        assertEquals("106", vo.getGrossAmount());
    }

    @Test
    void page_requiresExpenseId() {
        ExpenseBillLineQuery query = new ExpenseBillLineQuery();
        query.setCompanyId(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertTrue(ex.getMessage().contains("费用单ID不能为空"));
    }

    private static ExpenseBillLineRequest item() {
        ExpenseBillLineRequest item = request();
        item.setLineNo(null);
        item.setExpenseId(null);
        return item;
    }

    private static ExpenseBillLineReplaceRequest replaceRequest(ExpenseBillLineRequest... items) {
        ExpenseBillLineReplaceRequest replace = new ExpenseBillLineReplaceRequest();
        replace.setCompanyId(1L);
        replace.setExpenseId(4001L);
        replace.setItems(List.of(items));
        return replace;
    }
}
