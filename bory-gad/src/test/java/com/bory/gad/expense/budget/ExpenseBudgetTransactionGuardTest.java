package com.bory.gad.expense.budget;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.domain.ExpenseBudgetTransaction;
import com.bory.gad.expense.budget.dto.ExpenseBudgetTransactionCreateRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetTransactionQuery;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetTransactionMapper;
import com.bory.gad.expense.budget.service.impl.ExpenseBudgetTransactionServiceImpl;
import com.bory.gad.expense.budget.service.impl.ExpenseBudgetTransactionTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 预算流水守卫：系统发号 GAD-EBT 拒绝手工编号、idempotencyKey 必填且请求头与请求体一致、
 * (company_id, idempotency_key) 唯一幂等（同内容返回原 ID、异内容拒绝）、仅 ACTIVE/FROZEN 预算可登记且币种一致、
 * RESERVE/RELEASE/ACTUAL/ADJUSTMENT/REVERSAL 五类余额效果、BLOCK 拒绝超支、WARNING 超支备注预警、
 * NONE 放行、ACTUAL 不扣减可用金额、行锁 + CAS 冲突、唯一键冲突翻译与双审计留痕。
 */
class ExpenseBudgetTransactionGuardTest extends ExpenseBudgetGuardTestBase {

    private static final LocalDateTime TX_TIME = LocalDateTime.of(2026, 3, 1, 10, 0, 0);

    private ExpenseBudgetTransactionMapper transactionMapper;
    private ExpenseBudgetMapper budgetMapper;
    private AuditTrail auditTrail;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseBudgetTransactionTxService txService;
    private ExpenseBudgetTransactionServiceImpl service;

    @BeforeEach
    void setUp() {
        transactionMapper = mock(ExpenseBudgetTransactionMapper.class);
        budgetMapper = mock(ExpenseBudgetMapper.class);
        auditTrail = mock(AuditTrail.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        txService = new ExpenseBudgetTransactionTxService(transactionMapper, budgetMapper,
                auditTrail, numberGenerator);
        service = new ExpenseBudgetTransactionServiceImpl(txService, transactionMapper,
                budgetMapper, companyScopeResolver);
        when(numberGenerator.next(ExpenseBudgetConstants.NUMBER_TRANSACTION, null))
                .thenReturn("GAD-EBT000001");
        when(transactionMapper.insert(any(ExpenseBudgetTransaction.class))).thenAnswer(invocation -> {
            ExpenseBudgetTransaction entity = invocation.getArgument(0);
            entity.setId(7801L);
            return 1;
        });
        when(budgetMapper.update(isNull(), any())).thenReturn(1);
        ExpenseBudget budget = budget("ACTIVE", "WARNING", "1000.000000", "0.000000",
                "200.000000", "50.000000", "800.000000");
        when(budgetMapper.selectById(7001L)).thenReturn(budget);
        when(budgetMapper.lockById(7001L)).thenReturn(budget);
        when(transactionMapper.selectByCompanyAndIdempotencyKey(1L, "KEY-1")).thenReturn(null);
    }

    private static ExpenseBudget budget(String status, String controlMode, String budgetAmount,
                                        String adjusted, String consumed, String actual,
                                        String available) {
        ExpenseBudget budget = new ExpenseBudget();
        budget.setId(7001L);
        budget.setCompanyId(1L);
        budget.setBudgetNo("GAD-EBD000001");
        budget.setCurrencyCode("CNY");
        budget.setBudgetAmount(new BigDecimal(budgetAmount));
        budget.setAdjustedAmount(new BigDecimal(adjusted));
        budget.setConsumedAmount(new BigDecimal(consumed));
        budget.setActualAmount(new BigDecimal(actual));
        budget.setAvailableAmount(new BigDecimal(available));
        budget.setControlMode(controlMode);
        budget.setBudgetStatus(status);
        return budget;
    }

    private static ExpenseBudgetTransactionCreateRequest request() {
        ExpenseBudgetTransactionCreateRequest request = new ExpenseBudgetTransactionCreateRequest();
        request.setCompanyId(1L);
        request.setBudgetId(7001L);
        request.setTransactionType("reserve");
        request.setSourceBusinessType("expense_bill");
        request.setSourceBusinessId(3001L);
        request.setSourceLineId(3101L);
        request.setTransactionAmount(new BigDecimal("100"));
        request.setCurrencyCode("cny");
        request.setTransactionDate(TX_TIME);
        request.setIdempotencyKey("KEY-1");
        request.setRemark("登记占用");
        return request;
    }

    private static ExpenseBudgetTransaction transaction(String type, String amount, String remark) {
        ExpenseBudgetTransaction transaction = new ExpenseBudgetTransaction();
        transaction.setCompanyId(1L);
        transaction.setBudgetId(7001L);
        transaction.setTransactionType(type);
        transaction.setSourceBusinessType("EXPENSE_BILL");
        transaction.setSourceBusinessId(3001L);
        transaction.setSourceLineId(3101L);
        transaction.setTransactionAmount(new BigDecimal(amount));
        transaction.setCurrencyCode("CNY");
        transaction.setTransactionDate(TX_TIME);
        transaction.setIdempotencyKey("KEY-1");
        transaction.setRemark(remark);
        return transaction;
    }

    private static ExpenseBudgetTransaction existing(String remark, String amount,
                                                     LocalDateTime date, Long sourceLineId) {
        ExpenseBudgetTransaction existing = new ExpenseBudgetTransaction();
        existing.setId(7801L);
        existing.setCompanyId(1L);
        existing.setBudgetId(7001L);
        existing.setTransactionNo("GAD-EBT000001");
        existing.setTransactionType("RESERVE");
        existing.setSourceBusinessType("EXPENSE_BILL");
        existing.setSourceBusinessId(3001L);
        existing.setSourceLineId(sourceLineId);
        existing.setTransactionAmount(new BigDecimal(amount));
        existing.setCurrencyCode("CNY");
        existing.setTransactionDate(date);
        existing.setIdempotencyKey("KEY-1");
        existing.setRemark(remark);
        return existing;
    }

    // ------------------------------------------------------------ 服务层：新建成功

    @Test
    void create_reserveSuccessGeneratesNumberNormalizesFieldsAndAuditsTwice() {
        String id = service.create(request(), " KEY-1 ");
        assertEquals("7801", id);
        verify(budgetMapper).lockById(7001L);
        ArgumentCaptor<ExpenseBudgetTransaction> captor =
                ArgumentCaptor.forClass(ExpenseBudgetTransaction.class);
        verify(transactionMapper).insert(captor.capture());
        ExpenseBudgetTransaction saved = captor.getValue();
        assertEquals("GAD-EBT000001", saved.getTransactionNo());
        assertEquals("RESERVE", saved.getTransactionType());
        assertEquals("EXPENSE_BILL", saved.getSourceBusinessType());
        assertEquals(3001L, saved.getSourceBusinessId());
        assertEquals(3101L, saved.getSourceLineId());
        assertEquals(new BigDecimal("100.000000"), saved.getTransactionAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(TX_TIME, saved.getTransactionDate());
        assertEquals("KEY-1", saved.getIdempotencyKey());
        assertEquals("登记占用", saved.getRemark());
        assertNotNull(saved.getCreatedAt());
        ArgumentCaptor<LambdaUpdateWrapper> balanceCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), balanceCaptor.capture());
        assertTrue(balanceCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("300.000000")));
        assertTrue(balanceCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("700.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_TRANSACTION),
                eq(7801L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("RESERVE"),
                eq(ExpenseBudgetConstants.ACTION_CREATE), eq(operator), anyString());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(ExpenseBudgetConstants.ACTION_BALANCE_CHANGE), eq(operator), anyString());
    }

    @Test
    void create_allowsNullSourceLineId() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setSourceLineId(null);
        assertEquals("7801", service.create(request, null));
        ArgumentCaptor<ExpenseBudgetTransaction> captor =
                ArgumentCaptor.forClass(ExpenseBudgetTransaction.class);
        verify(transactionMapper).insert(captor.capture());
        assertEquals(null, captor.getValue().getSourceLineId());
    }

    // ------------------------------------------------------------ 服务层：字段与幂等头校验

    @Test
    void create_rejectsManualTransactionNo() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setTransactionNo("MANUAL-001");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("预算流水编号由系统生成，不允许手工指定", ex.getMessage());
    }

    @Test
    void create_rejectsBlankIdempotencyKey() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setIdempotencyKey("  ");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("缺少幂等键（idempotencyKey）", ex.getMessage());
    }

    @Test
    void create_rejectsTooLongIdempotencyKey() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setIdempotencyKey("k".repeat(129));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("幂等键超长，最多 128 字符", ex.getMessage());
    }

    @Test
    void create_rejectsHeaderKeyMismatch() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "OTHER-KEY"));
        assertEquals("请求头 Idempotency-Key 与请求体 idempotencyKey 不一致", ex.getMessage());
    }

    @Test
    void create_rejectsInvalidTransactionType() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setTransactionType("FOO");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("流水类型不正确：FOO", ex.getMessage());
    }

    @Test
    void create_rejectsBlankSourceBusinessType() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setSourceBusinessType(" ");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("来源业务类型不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsMissingSourceBusinessId() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setSourceBusinessId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("来源业务ID不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsNonPositiveSourceLineId() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setSourceLineId(0L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("来源明细ID格式不正确", ex.getMessage());
    }

    @Test
    void create_rejectsZeroAmount() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setTransactionAmount(BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("流水金额必须大于 0", ex.getMessage());
    }

    @Test
    void create_rejectsAmountWithTooManyDecimals() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setTransactionAmount(new BigDecimal("1.1234567"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("流水金额小数位超长，最多 6 位", ex.getMessage());
    }

    @Test
    void create_rejectsMissingCurrency() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setCurrencyCode(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("币种不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsInvalidCurrency() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setCurrencyCode("1234");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("币种必须为 3 位大写字母代码", ex.getMessage());
    }

    @Test
    void create_rejectsMissingTransactionDate() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setTransactionDate(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("流水发生时间不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsMissingBudgetId() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setBudgetId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("预算ID不能为空", ex.getMessage());
    }

    // ------------------------------------------------------------ 服务层：预算引用校验

    @Test
    void create_rejectsBudgetOfOtherCompany() {
        ExpenseBudget other = budget("ACTIVE", "WARNING", "1000.000000", "0.000000",
                "200.000000", "50.000000", "800.000000");
        other.setCompanyId(2L);
        when(budgetMapper.selectById(7001L)).thenReturn(other);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), null));
        assertEquals("行政费用预算不存在", ex.getMessage());
    }

    @Test
    void create_rejectsDraftBudget() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "1000.000000", "0.000000", "200.000000", "50.000000", "800.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), null));
        assertEquals("预算当前状态不允许登记流水（仅 ACTIVE/FROZEN 可登记）：DRAFT", ex.getMessage());
        verify(budgetMapper, never()).lockById(any());
    }

    @Test
    void create_rejectsClosedBudget() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("CLOSED", "WARNING",
                "1000.000000", "0.000000", "200.000000", "50.000000", "800.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), null));
        assertEquals("预算当前状态不允许登记流水（仅 ACTIVE/FROZEN 可登记）：CLOSED", ex.getMessage());
    }

    @Test
    void create_allowsFrozenBudget() {
        ExpenseBudget frozen = budget("FROZEN", "WARNING", "1000.000000", "0.000000",
                "200.000000", "50.000000", "800.000000");
        when(budgetMapper.selectById(7001L)).thenReturn(frozen);
        when(budgetMapper.lockById(7001L)).thenReturn(frozen);
        assertEquals("7801", service.create(request(), null));
        verify(transactionMapper).insert(any(ExpenseBudgetTransaction.class));
    }

    @Test
    void create_rejectsCurrencyMismatchWithBudget() {
        ExpenseBudgetTransactionCreateRequest request = request();
        request.setCurrencyCode("USD");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, null));
        assertEquals("流水币种与预算币种不一致", ex.getMessage());
    }

    // ------------------------------------------------------------ 服务层：业务幂等

    @Test
    void create_sameKeySameContentReturnsExistingIdIncludingWarningRemark() {
        when(transactionMapper.selectByCompanyAndIdempotencyKey(1L, "KEY-1"))
                .thenReturn(existing(
                        "【预算超支预警】可用金额 -50.000000；登记占用",
                        "100.000000", TX_TIME.plusNanos(350_000_000), 3101L));
        assertEquals("7801", service.create(request(), null));
        verify(transactionMapper, never()).insert(any(ExpenseBudgetTransaction.class));
        verify(budgetMapper, never()).lockById(any());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void create_sameKeyDifferentRemarkRejected() {
        when(transactionMapper.selectByCompanyAndIdempotencyKey(1L, "KEY-1"))
                .thenReturn(existing("另一个备注", "100.000000", TX_TIME, 3101L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), null));
        assertEquals("同一幂等键已用于不同的预算流水请求，请更换 idempotencyKey 后重试",
                ex.getMessage());
        verify(transactionMapper, never()).insert(any(ExpenseBudgetTransaction.class));
    }

    @Test
    void create_sameKeyDifferentAmountRejected() {
        when(transactionMapper.selectByCompanyAndIdempotencyKey(1L, "KEY-1"))
                .thenReturn(existing("登记占用", "200.000000", TX_TIME, 3101L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), null));
        assertEquals("同一幂等键已用于不同的预算流水请求，请更换 idempotencyKey 后重试",
                ex.getMessage());
    }

    @Test
    void create_sameKeyDifferentTransactionDateRejected() {
        when(transactionMapper.selectByCompanyAndIdempotencyKey(1L, "KEY-1"))
                .thenReturn(existing("登记占用", "100.000000", TX_TIME.plusSeconds(1), 3101L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), null));
        assertEquals("同一幂等键已用于不同的预算流水请求，请更换 idempotencyKey 后重试",
                ex.getMessage());
    }

    @Test
    void create_sameKeyDifferentSourceLineRejected() {
        when(transactionMapper.selectByCompanyAndIdempotencyKey(1L, "KEY-1"))
                .thenReturn(existing("登记占用", "100.000000", TX_TIME, 9999L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), null));
        assertEquals("同一幂等键已用于不同的预算流水请求，请更换 idempotencyKey 后重试",
                ex.getMessage());
    }

    @Test
    void create_translatesDuplicateKeyToConflict() {
        when(transactionMapper.insert(any(ExpenseBudgetTransaction.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), null));
        assertEquals("预算流水编号或幂等键已存在", ex.getMessage());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 事务层：RESERVE

    @Test
    void tx_reserveIncrementsConsumedAndRecomputesAvailable() {
        Long id = txService.create(transaction("RESERVE", "100", "登记占用"), operator);
        assertEquals(7801L, id);
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper wrapper = captor.getValue();
        assertTrue(wrapper.getParamNameValuePairs()
                .containsValue(new BigDecimal("300.000000")));
        assertTrue(wrapper.getParamNameValuePairs()
                .containsValue(new BigDecimal("700.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_TRANSACTION),
                eq(7801L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("RESERVE"),
                eq(ExpenseBudgetConstants.ACTION_CREATE), eq(operator), anyString());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(ExpenseBudgetConstants.ACTION_BALANCE_CHANGE), eq(operator), anyString());
    }

    @Test
    void tx_reserveBlockModeRejectsOverBudgetWithoutAnyWrite() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("ACTIVE", "BLOCK",
                "1000.000000", "0.000000", "950.000000", "0.000000", "50.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RESERVE", "100", "登记占用"), operator));
        assertEquals("预算可用金额不足（BLOCK 控制模式拒绝超支）：可用 50.000000，本次金额 100.000000",
                ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
        verify(transactionMapper, never()).insert(any(ExpenseBudgetTransaction.class));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void tx_reserveBlockModeAllowsExactZeroAvailable() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("ACTIVE", "BLOCK",
                "1000.000000", "0.000000", "800.000000", "0.000000", "200.000000"));
        ExpenseBudgetTransaction transaction = transaction("RESERVE", "200", "原始备注");
        assertEquals(7801L, txService.create(transaction, operator));
        assertEquals("原始备注", transaction.getRemark());
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("1000.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("0.000000")));
    }

    @Test
    void tx_reserveWarningModeAllowsOverBudgetAndAppendsWarningRemark() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "950.000000", "0.000000", "50.000000"));
        ExpenseBudgetTransaction transaction = transaction("RESERVE", "100", "原始备注");
        txService.create(transaction, operator);
        ArgumentCaptor<ExpenseBudgetTransaction> captor =
                ArgumentCaptor.forClass(ExpenseBudgetTransaction.class);
        verify(transactionMapper).insert(captor.capture());
        assertEquals("【预算超支预警】可用金额 -50.000000；原始备注", captor.getValue().getRemark());
        ArgumentCaptor<LambdaUpdateWrapper> balanceCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), balanceCaptor.capture());
        assertTrue(balanceCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("1050.000000")));
        assertTrue(balanceCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("-50.000000")));
    }

    @Test
    void tx_reserveWarningModeWithoutRemarkWritesWarningOnly() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "950.000000", "0.000000", "50.000000"));
        txService.create(transaction("RESERVE", "100", null), operator);
        ArgumentCaptor<ExpenseBudgetTransaction> captor =
                ArgumentCaptor.forClass(ExpenseBudgetTransaction.class);
        verify(transactionMapper).insert(captor.capture());
        assertEquals("【预算超支预警】可用金额 -50.000000", captor.getValue().getRemark());
    }

    @Test
    void tx_reserveNoneModeAllowsOverBudgetWithoutWarning() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("ACTIVE", "NONE",
                "1000.000000", "0.000000", "950.000000", "0.000000", "50.000000"));
        ExpenseBudgetTransaction transaction = transaction("RESERVE", "100", "原始备注");
        assertEquals(7801L, txService.create(transaction, operator));
        assertEquals("原始备注", transaction.getRemark());
    }

    @Test
    void tx_reserveNullControlModeDefaultsToWarning() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("ACTIVE", null,
                "1000.000000", "0.000000", "950.000000", "0.000000", "50.000000"));
        ExpenseBudgetTransaction transaction = transaction("RESERVE", "100", "原始备注");
        txService.create(transaction, operator);
        ArgumentCaptor<ExpenseBudgetTransaction> captor =
                ArgumentCaptor.forClass(ExpenseBudgetTransaction.class);
        verify(transactionMapper).insert(captor.capture());
        assertEquals("【预算超支预警】可用金额 -50.000000；原始备注", captor.getValue().getRemark());
    }

    // ------------------------------------------------------------ 事务层：RELEASE

    @Test
    void tx_releaseDecrementsConsumedAndRecomputesAvailable() {
        txService.create(transaction("RELEASE", "50", "释放占用"), operator);
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("150.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("850.000000")));
    }

    @Test
    void tx_releaseRejectsExceedingConsumedAmount() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RELEASE", "300", "释放占用"), operator));
        assertEquals("释放金额不能大于预算已占用金额：已占用 200.000000，本次释放 300.000000",
                ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
        verify(transactionMapper, never()).insert(any(ExpenseBudgetTransaction.class));
    }

    @Test
    void tx_releaseAllowsExactConsumedAmount() {
        txService.create(transaction("RELEASE", "200", "全额释放"), operator);
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("0.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("1000.000000")));
    }

    // ------------------------------------------------------------ 事务层：ACTUAL / ADJUSTMENT / REVERSAL

    @Test
    void tx_actualIncrementsActualOnlyAndKeepsAvailableUnchanged() {
        txService.create(transaction("ACTUAL", "100", "实际发生"), operator);
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper wrapper = captor.getValue();
        assertTrue(wrapper.getParamNameValuePairs()
                .containsValue(new BigDecimal("150.000000")));
        assertTrue(wrapper.getParamNameValuePairs()
                .containsValue(new BigDecimal("800.000000")));
        assertTrue(wrapper.getParamNameValuePairs()
                .containsValue(new BigDecimal("200.000000")));
        verify(transactionMapper).insert(any(ExpenseBudgetTransaction.class));
    }

    @Test
    void tx_actualUnderBlockModeStillAllowedWhenAvailableUnchanged() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("ACTIVE", "BLOCK",
                "1000.000000", "0.000000", "200.000000", "50.000000", "800.000000"));
        assertEquals(7801L, txService.create(transaction("ACTUAL", "100", "实际发生"), operator));
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("800.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("150.000000")));
    }

    @Test
    void tx_adjustmentIncrementsAdjustedAndRecomputesAvailable() {
        txService.create(transaction("ADJUSTMENT", "100", "预算调增"), operator);
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("100.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("900.000000")));
    }

    @Test
    void tx_adjustmentUnderBlockModeRejectsStillNegativeAvailable() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("ACTIVE", "BLOCK",
                "1000.000000", "0.000000", "1200.000000", "0.000000", "-200.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("ADJUSTMENT", "100", "预算调增"), operator));
        assertEquals("预算可用金额不足（BLOCK 控制模式拒绝超支）：可用 -200.000000，本次金额 100.000000",
                ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void tx_reversalDecrementsConsumedAndRecomputesAvailable() {
        txService.create(transaction("REVERSAL", "50", "冲销占用"), operator);
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("150.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("850.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_TRANSACTION),
                eq(7801L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("REVERSAL"),
                eq(ExpenseBudgetConstants.ACTION_CREATE), eq(operator), anyString());
    }

    @Test
    void tx_reversalRejectsExceedingConsumedAmount() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("REVERSAL", "300", "冲销占用"), operator));
        assertEquals("冲销金额不能大于预算已占用金额：已占用 200.000000，本次冲销 300.000000",
                ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 事务层：类型/金额/预算校验

    @Test
    void tx_rejectsUnknownTransactionType() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("FOO", "100", "未知类型"), operator));
        assertEquals("流水类型不正确：FOO", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
        verify(transactionMapper, never()).insert(any(ExpenseBudgetTransaction.class));
    }

    @Test
    void tx_rejectsZeroAmount() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RESERVE", "0", "零金额"), operator));
        assertEquals("流水金额必须大于 0", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void tx_rejectsNegativeAmount() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RESERVE", "-5", "负金额"), operator));
        assertEquals("流水金额必须大于 0", ex.getMessage());
    }

    @Test
    void tx_rejectsMissingBudget() {
        when(budgetMapper.lockById(7001L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RESERVE", "100", "登记占用"), operator));
        assertEquals("行政费用预算不存在", ex.getMessage());
    }

    @Test
    void tx_rejectsBudgetOfOtherCompany() {
        ExpenseBudget other = budget("ACTIVE", "WARNING", "1000.000000", "0.000000",
                "200.000000", "50.000000", "800.000000");
        other.setCompanyId(2L);
        when(budgetMapper.lockById(7001L)).thenReturn(other);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RESERVE", "100", "登记占用"), operator));
        assertEquals("行政费用预算不存在", ex.getMessage());
    }

    @Test
    void tx_rejectsDraftBudget() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RESERVE", "100", "登记占用"), operator));
        assertEquals("预算当前状态不允许登记流水（仅 ACTIVE/FROZEN 可登记）：DRAFT", ex.getMessage());
    }

    @Test
    void tx_rejectsClosedBudget() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("CLOSED", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RESERVE", "100", "登记占用"), operator));
        assertEquals("预算当前状态不允许登记流水（仅 ACTIVE/FROZEN 可登记）：CLOSED", ex.getMessage());
    }

    @Test
    void tx_allowsFrozenBudget() {
        when(budgetMapper.lockById(7001L)).thenReturn(budget("FROZEN", "WARNING",
                "1000.000000", "0.000000", "200.000000", "50.000000", "800.000000"));
        assertEquals(7801L, txService.create(transaction("RESERVE", "50", "冻结预算占用"), operator));
        verify(transactionMapper).insert(any(ExpenseBudgetTransaction.class));
    }

    @Test
    void tx_rejectsCurrencyMismatch() {
        ExpenseBudgetTransaction transaction = transaction("RESERVE", "100", "登记占用");
        transaction.setCurrencyCode("USD");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction, operator));
        assertEquals("流水币种与预算币种不一致", ex.getMessage());
    }

    @Test
    void tx_casConflictThrowsConflictAndSkipsInsertAndAudit() {
        when(budgetMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(transaction("RESERVE", "100", "登记占用"), operator));
        assertEquals("行政费用预算已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(409, ex.getCode());
        verify(transactionMapper, never()).insert(any(ExpenseBudgetTransaction.class));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void tx_nullTransactionDateDefaultsToNowAndAuditsTwice() {
        ExpenseBudgetTransaction transaction = transaction("RESERVE", "100", "登记占用");
        transaction.setTransactionDate(null);
        txService.create(transaction, operator);
        ArgumentCaptor<ExpenseBudgetTransaction> captor =
                ArgumentCaptor.forClass(ExpenseBudgetTransaction.class);
        verify(transactionMapper).insert(captor.capture());
        assertNotNull(captor.getValue().getTransactionDate());
        assertNotNull(captor.getValue().getCreatedAt());
        verify(auditTrail, times(2)).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_companyIsolationRejected() {
        ExpenseBudgetTransaction other = existing("登记占用", "100.000000", TX_TIME, 3101L);
        other.setCompanyId(2L);
        when(transactionMapper.selectById(7801L)).thenReturn(other);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 7801L));
        assertEquals("预算流水不存在", ex.getMessage());
    }

    @Test
    void page_rejectsReversedDateRange() {
        ExpenseBudgetTransactionQuery query = new ExpenseBudgetTransactionQuery();
        query.setCompanyId(1L);
        query.setTransactionDateFrom(LocalDate.of(2026, 3, 2));
        query.setTransactionDateTo(LocalDate.of(2026, 3, 1));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("流水开始日期不能晚于结束日期", ex.getMessage());
    }

    @Test
    void page_invalidTransactionTypeRejected() {
        ExpenseBudgetTransactionQuery query = new ExpenseBudgetTransactionQuery();
        query.setCompanyId(1L);
        query.setTransactionType("BAD");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("流水类型不正确：BAD", ex.getMessage());
    }

    @Test
    void page_nullMapperResultReturnsEmptyPage() {
        ExpenseBudgetTransactionQuery query = new ExpenseBudgetTransactionQuery();
        query.setCompanyId(1L);
        when(transactionMapper.selectPage(any(), any())).thenReturn(null);
        assertEquals(0, service.page(query).getTotal());
    }
}
