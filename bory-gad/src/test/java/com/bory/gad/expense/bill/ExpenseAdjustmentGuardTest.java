package com.bory.gad.expense.bill;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.base.ExpenseGuardTestBase;
import com.bory.gad.expense.bill.constants.ExpenseBillConstants;
import com.bory.gad.expense.bill.domain.ExpenseAdjustment;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentActionRequest;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentQuery;
import com.bory.gad.expense.bill.dto.ExpenseAdjustmentUpsertRequest;
import com.bory.gad.expense.bill.mapper.ExpenseAdjustmentMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.bill.service.impl.ExpenseAdjustmentServiceImpl;
import com.bory.gad.expense.bill.service.impl.ExpenseAdjustmentTxService;
import com.bory.gad.expense.bill.vo.ExpenseAdjustmentVO;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 行政费用调整/冲销守卫：发号（GAD_EXPENSE_ADJUSTMENT）拒绝手工编号、原费用单同公司且限 CONFIRMED/POSTED/CLOSED、
 * 币种一致、冲销/增减金额 &gt; 0 且 CORRECTION 允许 0、DRAFT→CONFIRMED→POSTED / DRAFT|CONFIRMED→CANCELLED、
 * 仅 DRAFT 可编辑且原单不可变、确认人非创建人、终态不可流转、CAS 与幂等回放。
 */
class ExpenseAdjustmentGuardTest extends ExpenseGuardTestBase {

    private ExpenseAdjustmentMapper adjustmentMapper;
    private ExpenseBillMapper billMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseAdjustmentServiceImpl service;

    @BeforeEach
    void setUp() {
        adjustmentMapper = mock(ExpenseAdjustmentMapper.class);
        billMapper = mock(ExpenseBillMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        ExpenseAdjustmentTxService realTx = new ExpenseAdjustmentTxService(adjustmentMapper, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new ExpenseAdjustmentServiceImpl(realTx, adjustmentMapper, billMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next("GAD_EXPENSE_ADJUSTMENT", null)).thenReturn("GAD-EADJ-000001");
        when(adjustmentMapper.insert(any(ExpenseAdjustment.class))).thenAnswer(invocation -> {
            ExpenseAdjustment entity = invocation.getArgument(0);
            entity.setId(6001L);
            return 1;
        });
        when(adjustmentMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED", "CNY"));
    }

    private static ExpenseBill bill(long id, long companyId, String status, String currency) {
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
        bill.setCurrencyCode(currency);
        bill.setNetAmount(new BigDecimal("100"));
        bill.setTaxAmount(new BigDecimal("6"));
        bill.setGrossAmount(new BigDecimal("106"));
        bill.setExpenseStatus(status);
        bill.setFinanceStatus("NOT_SENT");
        bill.setVersion(0);
        bill.setCreatedBy(7L);
        return bill;
    }

    private static ExpenseAdjustmentUpsertRequest request() {
        ExpenseAdjustmentUpsertRequest request = new ExpenseAdjustmentUpsertRequest();
        request.setCompanyId(1L);
        request.setOriginalExpenseId(4001L);
        request.setAdjustmentType("reversal");
        request.setAdjustmentReason(" 费用冲销 ");
        request.setAdjustmentAmount(new BigDecimal("106"));
        request.setCurrencyCode("cny");
        request.setAdjustmentDate(LocalDate.of(2026, 1, 20));
        return request;
    }

    private static ExpenseAdjustment adjustment(long id, long companyId, String status, long createdBy) {
        ExpenseAdjustment adjustment = new ExpenseAdjustment();
        adjustment.setId(id);
        adjustment.setCompanyId(companyId);
        adjustment.setAdjustmentNo("GAD-EADJ-000001");
        adjustment.setOriginalExpenseId(4001L);
        adjustment.setAdjustmentType("REVERSAL");
        adjustment.setAdjustmentReason("费用冲销");
        adjustment.setAdjustmentAmount(new BigDecimal("106"));
        adjustment.setCurrencyCode("CNY");
        adjustment.setAdjustmentDate(LocalDate.of(2026, 1, 20));
        adjustment.setAdjustmentStatus(status);
        adjustment.setCreatedBy(createdBy);
        return adjustment;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_generatesNumberAndDefaultsDraft() {
        String id = service.create(request(), "k");
        assertEquals("6001", id);
        verify(numberGenerator).next("GAD_EXPENSE_ADJUSTMENT", null);
        ArgumentCaptor<ExpenseAdjustment> captor = ArgumentCaptor.forClass(ExpenseAdjustment.class);
        verify(adjustmentMapper).insert(captor.capture());
        ExpenseAdjustment saved = captor.getValue();
        assertEquals("GAD-EADJ-000001", saved.getAdjustmentNo());
        assertEquals(4001L, saved.getOriginalExpenseId());
        assertEquals("REVERSAL", saved.getAdjustmentType());
        assertEquals("费用冲销", saved.getAdjustmentReason());
        assertEquals(0, new BigDecimal("106").compareTo(saved.getAdjustmentAmount()));
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(LocalDate.of(2026, 1, 20), saved.getAdjustmentDate());
        assertEquals("DRAFT", saved.getAdjustmentStatus());
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_ADJUSTMENT"), eq(6001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("CREATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE_ADJUSTMENT"), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsManualAdjustmentNo() {
        ExpenseAdjustmentUpsertRequest request = request();
        request.setAdjustmentNo("GAD-EADJ-999999");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("调整单号由系统生成，不允许手工指定"));
        verifyNoInteractions(numberGenerator);
    }

    @Test
    void create_okForConfirmedPostedAndClosedOriginalBills() {
        for (String status : List.of("CONFIRMED", "POSTED", "CLOSED")) {
            when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, status, "CNY"));
            assertEquals("6001", service.create(request(), "k"));
        }
        verify(adjustmentMapper, org.mockito.Mockito.times(3)).insert(any(ExpenseAdjustment.class));
    }

    @Test
    void create_rejectsOriginalBillNotAdjustable() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", "CNY"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("仅已确认/已过账/已关闭的费用单允许登记调整或冲销，当前状态：DRAFT"));
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", "CNY"));
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex2.getMessage().contains("当前状态：SUBMITTED"));
        verify(adjustmentMapper, never()).insert(any(ExpenseAdjustment.class));
    }

    @Test
    void create_rejectsMissingOrCrossCompanyOriginalBill() {
        when(billMapper.selectById(4001L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("原费用单不存在或无权访问"));
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 2L, "CONFIRMED", "CNY"));
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex2.getMessage().contains("原费用单不存在或无权访问"));
    }

    @Test
    void create_rejectsCurrencyMismatch() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED", "USD"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("调整币种必须与原费用单币种一致"));
    }

    @Test
    void create_rejectsZeroAmountForReversal() {
        ExpenseAdjustmentUpsertRequest request = request();
        request.setAdjustmentAmount(BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("调整金额必须大于 0"));
    }

    @Test
    void create_rejectsNegativeAmountForIncrease() {
        ExpenseAdjustmentUpsertRequest request = request();
        request.setAdjustmentType("increase");
        request.setAdjustmentAmount(new BigDecimal("-5"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("调整金额必须大于 0"));
    }

    @Test
    void create_allowsZeroAmountForCorrection() {
        ExpenseAdjustmentUpsertRequest request = request();
        request.setAdjustmentType("correction");
        request.setAdjustmentAmount(BigDecimal.ZERO);
        assertEquals("6001", service.create(request, "k"));
        ArgumentCaptor<ExpenseAdjustment> captor = ArgumentCaptor.forClass(ExpenseAdjustment.class);
        verify(adjustmentMapper).insert(captor.capture());
        assertEquals("CORRECTION", captor.getValue().getAdjustmentType());
        assertEquals(0, BigDecimal.ZERO.compareTo(captor.getValue().getAdjustmentAmount()));
    }

    @Test
    void create_rejectsInvalidTypeCurrencyAndStatus() {
        ExpenseAdjustmentUpsertRequest badType = request();
        badType.setAdjustmentType("BAD");
        ServiceException ex1 = assertThrows(ServiceException.class,
                () -> service.create(badType, "k"));
        assertTrue(ex1.getMessage().contains("调整类型不正确：BAD"));
        ExpenseAdjustmentUpsertRequest badCurrency = request();
        badCurrency.setCurrencyCode("RMB1");
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.create(badCurrency, "k"));
        assertTrue(ex2.getMessage().contains("调整币种必须为 3 位大写字母代码"));
        ExpenseAdjustmentUpsertRequest badStatus = request();
        badStatus.setAdjustmentStatus("CONFIRMED");
        ServiceException ex3 = assertThrows(ServiceException.class,
                () -> service.create(badStatus, "k"));
        assertTrue(ex3.getMessage().contains("费用调整单状态请通过确认/过账/取消接口维护"));
    }

    @Test
    void create_rejectsMissingDateOrReason() {
        ExpenseAdjustmentUpsertRequest noDate = request();
        noDate.setAdjustmentDate(null);
        ServiceException ex1 = assertThrows(ServiceException.class,
                () -> service.create(noDate, "k"));
        assertTrue(ex1.getMessage().contains("调整日期不能为空"));
        ExpenseAdjustmentUpsertRequest noReason = request();
        noReason.setAdjustmentReason(" ");
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.create(noReason, "k"));
        assertTrue(ex2.getMessage().contains("调整原因不能为空"));
    }

    @Test
    void create_translatesDuplicateKeyRace() {
        when(adjustmentMapper.insert(any(ExpenseAdjustment.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("调整单号已存在"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(),
                any());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6001L);
        assertEquals("6001", service.create(request(), "k"));
        verifyNoInteractions(numberGenerator);
        verify(adjustmentMapper, never()).insert(any(ExpenseAdjustment.class));
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_draftAdjustment_ok() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 7L));
        ExpenseAdjustmentUpsertRequest request = request();
        request.setAdjustmentType("increase");
        request.setAdjustmentAmount(new BigDecimal("50"));
        request.setAdjustmentReason("补录费用");
        service.update(6001L, request, "k");
        verify(adjustmentMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_ADJUSTMENT"), eq(6001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("UPDATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE_ADJUSTMENT"), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void update_rejectsNonDraftAdjustment() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "CONFIRMED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6001L, request(), "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用调整单允许修改，当前状态：CONFIRMED"));
        verify(adjustmentMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsOriginalExpenseChange() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 7L));
        ExpenseAdjustmentUpsertRequest request = request();
        request.setOriginalExpenseId(4999L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6001L, request, "k"));
        assertTrue(ex.getMessage().contains("费用调整单原费用单不允许修改"));
    }

    @Test
    void update_revalidatesOriginalBillStatusAndCurrency() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 7L));
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", "CNY"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6001L, request(), "k"));
        assertTrue(ex.getMessage().contains("仅已确认/已过账/已关闭的费用单允许登记调整或冲销"));
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED", "CNY"));
        ExpenseAdjustmentUpsertRequest usd = request();
        usd.setCurrencyCode("usd");
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.update(6001L, usd, "k"));
        assertTrue(ex2.getMessage().contains("调整币种必须与原费用单币种一致"));
        verify(adjustmentMapper, never()).update(isNull(), any());
    }

    @Test
    void update_casConflictThrows() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 7L));
        when(adjustmentMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6001L, request(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    // ------------------------------------------------------------ 确认/过账/取消

    @Test
    void confirm_rejectsNonDraftAdjustment() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "CONFIRMED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用调整单允许确认，当前状态：CONFIRMED"));
    }

    @Test
    void confirm_rejectsCreatorSelfConfirm() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("复核确认人不得为调整单创建人本人"));
        verify(adjustmentMapper, never()).update(isNull(), any());
    }

    @Test
    void confirm_draftByOther_ok() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 7L));
        service.confirm(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k");
        verify(adjustmentMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_ADJUSTMENT"), eq(6001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CONFIRMED"), eq("CONFIRM"),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE_ADJUSTMENT"), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void confirm_casConflictThrows() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 7L));
        when(adjustmentMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    @Test
    void post_rejectsNonConfirmedAdjustment() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.post(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅已确认(CONFIRMED)状态的费用调整单允许过账，当前状态：DRAFT"));
    }

    @Test
    void post_rejectsTerminalPostedAdjustment() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "POSTED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.post(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅已确认(CONFIRMED)状态的费用调整单允许过账，当前状态：POSTED"));
    }

    @Test
    void post_confirmed_ok() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "CONFIRMED", 7L));
        service.post(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k");
        verify(adjustmentMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_ADJUSTMENT"), eq(6001L),
                eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("POSTED"), eq("POST"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE_ADJUSTMENT"), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void cancel_fromDraft_ok() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "DRAFT", 7L));
        service.cancel(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k");
        verify(adjustmentMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_ADJUSTMENT"), eq(6001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CANCELLED"), eq("CANCEL"),
                eq(operator), anyString());
    }

    @Test
    void cancel_fromConfirmed_ok() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "CONFIRMED", 7L));
        service.cancel(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k");
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE_ADJUSTMENT"), eq(6001L),
                eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("CANCELLED"), eq("CANCEL"),
                eq(operator), anyString());
    }

    @Test
    void cancel_rejectsTerminalStatuses() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "POSTED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("费用调整单当前状态不允许取消：POSTED"));
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 1L, "CANCELLED", 7L));
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k"));
        assertTrue(ex2.getMessage().contains("费用调整单当前状态不允许取消：CANCELLED"));
        verify(adjustmentMapper, never()).update(isNull(), any());
    }

    @Test
    void action_rejectsCompanyMismatch() {
        ExpenseAdjustmentActionRequest request = new ExpenseAdjustmentActionRequest();
        request.setCompanyId(2L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, request, "k"));
        assertTrue(ex.getMessage().contains("请求体公司ID与路径公司ID不一致"));
    }

    @Test
    void action_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6001L);
        service.confirm(1L, 6001L, new ExpenseAdjustmentActionRequest(), "k");
        verify(adjustmentMapper, never()).update(isNull(), any());
        verify(adjustmentMapper, never()).selectById(any());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_rejectsCrossCompanyAccess() {
        when(adjustmentMapper.selectById(6001L)).thenReturn(adjustment(6001L, 2L, "DRAFT", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 6001L));
        assertTrue(ex.getMessage().contains("费用调整单不存在或无权访问"));
    }

    @Test
    void page_mapsRecordsToVOAndRejectsInvalidTypeFilter() {
        Page<ExpenseAdjustment> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(adjustment(6001L, 1L, "DRAFT", 7L)));
        when(adjustmentMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseAdjustmentQuery query = new ExpenseAdjustmentQuery();
        query.setCompanyId(1L);
        query.setAdjustmentType("reversal");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        ExpenseAdjustmentVO vo = result.getRecords().get(0);
        assertEquals("6001", vo.getId());
        assertEquals("GAD-EADJ-000001", vo.getAdjustmentNo());
        assertEquals("REVERSAL", vo.getAdjustmentType());
        assertEquals("DRAFT", vo.getAdjustmentStatus());
        assertEquals("106", vo.getAdjustmentAmount());
        ExpenseAdjustmentQuery bad = new ExpenseAdjustmentQuery();
        bad.setCompanyId(1L);
        bad.setAdjustmentType("BAD");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(bad));
        assertTrue(ex.getMessage().contains("调整类型不正确：BAD"));
    }

    @Test
    void constants_coverAdjustmentStatusesAndTransitions() {
        assertTrue(ExpenseBillConstants.canAdjustmentTransit("DRAFT", "CONFIRMED"));
        assertTrue(ExpenseBillConstants.canAdjustmentTransit("DRAFT", "CANCELLED"));
        assertTrue(ExpenseBillConstants.canAdjustmentTransit("CONFIRMED", "POSTED"));
        assertTrue(ExpenseBillConstants.canAdjustmentTransit("CONFIRMED", "CANCELLED"));
        org.junit.jupiter.api.Assertions.assertFalse(
                ExpenseBillConstants.canAdjustmentTransit("POSTED", "CANCELLED"));
        org.junit.jupiter.api.Assertions.assertFalse(
                ExpenseBillConstants.canAdjustmentTransit("CANCELLED", "CONFIRMED"));
    }
}
