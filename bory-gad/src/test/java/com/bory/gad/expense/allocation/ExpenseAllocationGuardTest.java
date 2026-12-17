package com.bory.gad.expense.allocation;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import com.bory.gad.expense.allocation.domain.ExpenseAllocation;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationLine;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationRule;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationActionRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationUpsertRequest;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationLineMapper;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationMapper;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationRuleMapper;
import com.bory.gad.expense.allocation.service.impl.ExpenseAllocationServiceImpl;
import com.bory.gad.expense.allocation.service.impl.ExpenseAllocationTxService;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationVO;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationValidateVO;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * 费用分摊单守卫：系统发号 GAD-EAL 拒绝手工单号、来源费用单同公司且状态 CONFIRMED/POSTED/CLOSED、
 * 币种一致、规则快照 rule_version、金额平衡与重算、仅 DRAFT 可编辑、确认人不得为创建人、
 * 确认要求至少 1 条明细且金额 6 位精度精确等于总额、CANCELLED 终态、CAS 冲突与幂等回放。
 */
class ExpenseAllocationGuardTest extends ExpenseAllocationGuardTestBase {

    private ExpenseAllocationMapper allocationMapper;
    private ExpenseAllocationLineMapper lineMapper;
    private ExpenseBillMapper billMapper;
    private ExpenseAllocationRuleMapper ruleMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseAllocationServiceImpl service;

    @BeforeEach
    void setUp() {
        allocationMapper = mock(ExpenseAllocationMapper.class);
        lineMapper = mock(ExpenseAllocationLineMapper.class);
        billMapper = mock(ExpenseBillMapper.class);
        ruleMapper = mock(ExpenseAllocationRuleMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        ExpenseAllocationTxService realTx = new ExpenseAllocationTxService(allocationMapper,
                auditTrail, idempotencyGuard, numberGenerator);
        service = new ExpenseAllocationServiceImpl(realTx, allocationMapper, lineMapper,
                billMapper, ruleMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(ExpenseAllocationConstants.NUMBER_ALLOCATION, null))
                .thenReturn("GAD-EAL000001");
        when(allocationMapper.insert(any(ExpenseAllocation.class))).thenAnswer(invocation -> {
            ExpenseAllocation entity = invocation.getArgument(0);
            entity.setId(6001L);
            return 1;
        });
        when(allocationMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L, "CONFIRMED", "CNY"));
        when(ruleMapper.selectById(2001L)).thenReturn(rule(2001L, 1L, 3));
        when(lineMapper.selectList(any())).thenReturn(List.of());
    }

    private static ExpenseBill bill(long id, long companyId, String status, String currency) {
        ExpenseBill bill = new ExpenseBill();
        bill.setId(id);
        bill.setCompanyId(companyId);
        bill.setExpenseNo("GAD-EXP-000001");
        bill.setExpenseStatus(status);
        bill.setCurrencyCode(currency);
        return bill;
    }

    private static ExpenseAllocationRule rule(long id, long companyId, int version) {
        ExpenseAllocationRule rule = new ExpenseAllocationRule();
        rule.setId(id);
        rule.setCompanyId(companyId);
        rule.setRuleCode("RULE-001");
        rule.setRuleVersion(version);
        rule.setRuleStatus("ACTIVE");
        return rule;
    }

    private static ExpenseAllocationUpsertRequest upsert() {
        ExpenseAllocationUpsertRequest request = new ExpenseAllocationUpsertRequest();
        request.setCompanyId(1L);
        request.setSourceExpenseId(3001L);
        request.setRuleId(2001L);
        request.setAllocationDate(LocalDate.of(2026, 3, 1));
        request.setCurrencyCode("cny");
        request.setTotalAmount(new BigDecimal("100.5"));
        request.setAllocationRemark("分摊说明");
        return request;
    }

    private static ExpenseAllocation allocation(long id, long companyId, String status, long createdBy) {
        ExpenseAllocation allocation = new ExpenseAllocation();
        allocation.setId(id);
        allocation.setCompanyId(companyId);
        allocation.setAllocationNo("GAD-EAL000001");
        allocation.setSourceExpenseId(3001L);
        allocation.setRuleId(2001L);
        allocation.setRuleVersion(3);
        allocation.setAllocationDate(LocalDate.of(2026, 3, 1));
        allocation.setCurrencyCode("CNY");
        allocation.setTotalAmount(new BigDecimal("100.000000"));
        allocation.setAllocatedAmount(BigDecimal.ZERO);
        allocation.setRemainingAmount(new BigDecimal("100.000000"));
        allocation.setAllocationStatus(status);
        allocation.setCreatedBy(createdBy);
        return allocation;
    }

    private static ExpenseAllocationLine line(long id, long allocationId, int lineNo, String amount,
                                              String currency) {
        ExpenseAllocationLine line = new ExpenseAllocationLine();
        line.setId(id);
        line.setAllocationId(allocationId);
        line.setLineNo(lineNo);
        line.setTargetCompanyId(2L);
        line.setAllocatedAmount(new BigDecimal(amount));
        line.setCurrencyCode(currency);
        return line;
    }

    private static ExpenseAllocationActionRequest actionRequest() {
        ExpenseAllocationActionRequest request = new ExpenseAllocationActionRequest();
        request.setCompanyId(1L);
        request.setReason("业务原因");
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_generatesNumberSnapshotsRuleVersionAndDefaultsAmounts() {
        String id = service.create(upsert(), "k");
        assertEquals("6001", id);
        ArgumentCaptor<ExpenseAllocation> captor = ArgumentCaptor.forClass(ExpenseAllocation.class);
        verify(allocationMapper).insert(captor.capture());
        ExpenseAllocation saved = captor.getValue();
        assertEquals("GAD-EAL000001", saved.getAllocationNo());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(3001L, saved.getSourceExpenseId());
        assertEquals(2001L, saved.getRuleId());
        assertEquals(3, saved.getRuleVersion());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("DRAFT", saved.getAllocationStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getAllocatedAmount()));
        assertEquals(0, new BigDecimal("100.5").compareTo(saved.getTotalAmount()));
        assertEquals(0, new BigDecimal("100.5").compareTo(saved.getRemainingAmount()));
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION),
                eq(6001L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("CREATE"),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseAllocationConstants.BIZ_ALLOCATION), eq("k"),
                anyString(), eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsManualAllocationNo() {
        ExpenseAllocationUpsertRequest request = upsert();
        request.setAllocationNo("MANUAL-001");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分摊单号由系统生成，不允许手工指定", ex.getMessage());
        verify(allocationMapper, never()).insert(any(ExpenseAllocation.class));
    }

    @Test
    void create_rejectsMissingSourceBill() {
        when(billMapper.selectById(3001L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("来源费用单不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_rejectsSourceBillOfOtherCompany() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 2L, "CONFIRMED", "CNY"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("来源费用单不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_rejectsDraftSourceBill() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L, "DRAFT", "CNY"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertTrue(ex.getMessage().contains("来源费用单状态不允许分摊：DRAFT"));
    }

    @Test
    void create_allowsPostedSourceBill() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L, "POSTED", "CNY"));
        assertEquals("6001", service.create(upsert(), "k"));
    }

    @Test
    void create_allowsClosedSourceBill() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L, "CLOSED", "CNY"));
        assertEquals("6001", service.create(upsert(), "k"));
    }

    @Test
    void create_rejectsCurrencyMismatchWithBill() {
        when(billMapper.selectById(3001L)).thenReturn(bill(3001L, 1L, "CONFIRMED", "USD"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("分摊币种必须与来源费用单币种一致", ex.getMessage());
    }

    @Test
    void create_rejectsRuleOfOtherCompany() {
        when(ruleMapper.selectById(2001L)).thenReturn(rule(2001L, 2L, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("费用分摊规则不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_rejectsMissingAllocationDate() {
        ExpenseAllocationUpsertRequest request = upsert();
        request.setAllocationDate(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分摊日期不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsNonPositiveTotal() {
        ExpenseAllocationUpsertRequest request = upsert();
        request.setTotalAmount(BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("分摊总额必须大于 0", ex.getMessage());
    }

    @Test
    void create_rejectsSourceExpenseIdMissing() {
        ExpenseAllocationUpsertRequest request = upsert();
        request.setSourceExpenseId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("来源费用单ID不能为空", ex.getMessage());
    }

    @Test
    void create_idempotencyReplayReturnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(777L);
        assertEquals("777", service.create(upsert(), "k"));
        verify(allocationMapper, never()).insert(any(ExpenseAllocation.class));
    }

    @Test
    void create_translatesDuplicateNumberConflict() {
        when(allocationMapper.insert(any(ExpenseAllocation.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("分摊单号已存在", ex.getMessage());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNonDraftAllocation() {
        when(allocationMapper.selectById(6001L))
                .thenReturn(allocation(6001L, 1L, "CONFIRMED", 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6001L, upsert(), "k"));
        assertEquals("仅草稿(DRAFT)状态的分摊单允许修改，当前状态：CONFIRMED", ex.getMessage());
        verify(allocationMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsSourceExpenseChange() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        ExpenseAllocationUpsertRequest request = upsert();
        request.setSourceExpenseId(9999L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6001L, request, "k"));
        assertEquals("来源费用单不允许修改", ex.getMessage());
    }

    @Test
    void update_rejectsTotalBelowExistingLinesSum() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "50.000000", "CNY"),
                line(6102L, 6001L, 2, "40.000000", "CNY")));
        ExpenseAllocationUpsertRequest request = upsert();
        request.setTotalAmount(new BigDecimal("80"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6001L, request, "k"));
        assertTrue(ex.getMessage().contains("分摊总额不得小于已录入明细分摊金额合计(90.000000)"));
    }

    @Test
    void update_draftAllocationRecalculatesAmountsAndRecordsAudit() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "60.000000", "CNY")));
        ExpenseAllocationUpsertRequest request = upsert();
        request.setTotalAmount(new BigDecimal("100"));
        service.update(6001L, request, "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(allocationMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("60.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("40.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION),
                eq(6001L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("UPDATE"),
                eq(operator), anyString());
    }

    @Test
    void update_idempotencyReplaySkipsWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6001L);
        service.update(6001L, upsert(), "k");
        verify(allocationMapper, never()).selectById(any());
        verify(allocationMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 校验

    @Test
    void validate_balancedLinesReturnsValid() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "40.000000", "CNY"),
                line(6102L, 6001L, 2, "60.000000", "CNY")));
        ExpenseAllocationValidateVO vo = service.validate(1L, 6001L);
        assertTrue(vo.isValid());
        assertTrue(vo.isBalanced());
        assertEquals(2, vo.getLineCount());
        assertEquals("100.000000", vo.getLinesTotal());
        assertEquals("100.000000", vo.getTotalAmount());
        assertEquals("0.000000", vo.getRemainingAmount());
        assertEquals("校验通过", vo.getMessage());
    }

    @Test
    void validate_emptyLinesReturnsInvalid() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        ExpenseAllocationValidateVO vo = service.validate(1L, 6001L);
        assertFalse(vo.isValid());
        assertFalse(vo.isBalanced());
        assertEquals("分摊单至少需要 1 条分摊明细", vo.getMessage());
    }

    @Test
    void validate_unbalancedLinesReportsDifference() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "90.000000", "CNY")));
        ExpenseAllocationValidateVO vo = service.validate(1L, 6001L);
        assertFalse(vo.isValid());
        assertFalse(vo.isBalanced());
        assertEquals("90.000000", vo.getLinesTotal());
        assertEquals("10.000000", vo.getRemainingAmount());
        assertTrue(vo.getMessage().contains("不一致"));
    }

    @Test
    void validate_currencyMismatchReturnsInvalid() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "100.000000", "USD")));
        ExpenseAllocationValidateVO vo = service.validate(1L, 6001L);
        assertFalse(vo.isValid());
        assertTrue(vo.isBalanced());
        assertEquals("分摊明细币种与分摊单币种不一致", vo.getMessage());
    }

    // ------------------------------------------------------------ 重算

    @Test
    void recalc_rejectsNonDraftAllocation() {
        when(allocationMapper.selectById(6001L))
                .thenReturn(allocation(6001L, 1L, "CONFIRMED", 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.recalc(1L, 6001L, actionRequest(), "k"));
        assertEquals("仅草稿(DRAFT)状态的分摊单允许重算，当前状态：CONFIRMED", ex.getMessage());
    }

    @Test
    void recalc_rejectsLinesExceedingTotal() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "120.000000", "CNY")));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.recalc(1L, 6001L, actionRequest(), "k"));
        assertTrue(ex.getMessage().contains("明细分摊金额合计(120.000000)不得超过分摊总额(100.000000)"));
    }

    @Test
    void recalc_updatesAmountsAndReturnsVo() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "40.000000", "CNY"),
                line(6102L, 6001L, 2, "30.000000", "CNY")));
        ExpenseAllocationVO vo = service.recalc(1L, 6001L, actionRequest(), "k");
        assertEquals("70.000000", vo.getAllocatedAmount());
        assertEquals("30.000000", vo.getRemainingAmount());
        verify(allocationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION),
                eq(6001L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("RECALC"),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseAllocationConstants.BIZ_ALLOCATION), eq("k"),
                anyString(), eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void recalc_idempotencyReplayReturnsCurrentDetail() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6001L);
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        ExpenseAllocationVO vo = service.recalc(1L, 6001L, actionRequest(), "k");
        assertEquals("6001", vo.getId());
        verify(allocationMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 确认

    @Test
    void confirm_rejectsNonDraftAllocation() {
        when(allocationMapper.selectById(6001L))
                .thenReturn(allocation(6001L, 1L, "CONFIRMED", 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, actionRequest(), "k"));
        assertEquals("仅草稿(DRAFT)状态的分摊单允许确认，当前状态：CONFIRMED", ex.getMessage());
    }

    @Test
    void confirm_rejectsCreatorConfirmingOwnAllocation() {
        setOperator(2L);
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, actionRequest(), "k"));
        assertEquals("确认人不得为分摊单创建人本人", ex.getMessage());
        verify(allocationMapper, never()).update(isNull(), any());
    }

    @Test
    void confirm_rejectsEmptyLines() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, actionRequest(), "k"));
        assertEquals("分摊单至少需要 1 条分摊明细才能确认", ex.getMessage());
    }

    @Test
    void confirm_rejectsLineCurrencyMismatch() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "100.000000", "USD")));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, actionRequest(), "k"));
        assertEquals("分摊明细币种与分摊单币种不一致", ex.getMessage());
    }

    @Test
    void confirm_rejectsUnbalancedLines() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "90.000000", "CNY")));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, actionRequest(), "k"));
        assertTrue(ex.getMessage().contains("必须等于分摊总额(100.000000)才能确认"));
    }

    @Test
    void confirm_successSetsAllocatedToLineSumRemainingZeroAndConfirmer() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "33.333333", "CNY"),
                line(6102L, 6001L, 2, "66.666667", "CNY")));
        service.confirm(1L, 6001L, actionRequest(), "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(allocationMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper wrapper = captor.getValue();
        assertTrue(wrapper.getParamNameValuePairs()
                .containsValue(new BigDecimal("100.000000")));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(BigDecimal.ZERO));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(2L));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("CONFIRMED"));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION),
                eq(6001L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CONFIRMED"),
                eq("CONFIRM"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseAllocationConstants.BIZ_ALLOCATION), eq("k"),
                anyString(), eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void confirm_casConflictThrowsConflictException() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "100.000000", "CNY")));
        when(allocationMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 6001L, actionRequest(), "k"));
        assertEquals("费用分摊单已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertTrue(ex.getCode() != null && ex.getCode() == 409);
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(),
                any(), any());
    }

    @Test
    void confirm_idempotencyReplaySkipsValidationAndWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6001L);
        service.confirm(1L, 6001L, actionRequest(), "k");
        verify(allocationMapper, never()).selectById(any());
        verify(allocationMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 取消

    @Test
    void cancel_draftAllocationAllowed() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 1L, "DRAFT", 9L));
        service.cancel(1L, 6001L, actionRequest(), "k");
        verify(allocationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION),
                eq(6001L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CANCELLED"),
                eq("CANCEL"), eq(operator), anyString());
    }

    @Test
    void cancel_confirmedAllocationAllowed() {
        when(allocationMapper.selectById(6001L))
                .thenReturn(allocation(6001L, 1L, "CONFIRMED", 9L));
        service.cancel(1L, 6001L, actionRequest(), "k");
        verify(allocationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION),
                eq(6001L), eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("CANCELLED"),
                eq("CANCEL"), eq(operator), anyString());
    }

    @Test
    void cancel_cancelledTerminalRejected() {
        when(allocationMapper.selectById(6001L))
                .thenReturn(allocation(6001L, 1L, "CANCELLED", 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 6001L, actionRequest(), "k"));
        assertEquals("当前分摊单状态不允许取消：CANCELLED", ex.getMessage());
        verify(allocationMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsReversedDateRange() {
        ExpenseAllocationQuery query = new ExpenseAllocationQuery();
        query.setCompanyId(1L);
        query.setAllocationDateFrom(LocalDate.of(2026, 3, 2));
        query.setAllocationDateTo(LocalDate.of(2026, 3, 1));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("分摊日期起始不能晚于结束日期", ex.getMessage());
    }

    @Test
    void detail_companyIsolationRejected() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(6001L, 2L, "DRAFT", 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 6001L));
        assertEquals("费用分摊单不存在或无权访问", ex.getMessage());
    }
}
