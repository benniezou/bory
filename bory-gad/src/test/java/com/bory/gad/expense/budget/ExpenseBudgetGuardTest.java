package com.bory.gad.expense.budget;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.base.domain.ExpenseBudgetPeriod;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.mapper.ExpenseBudgetPeriodMapper;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.dto.ExpenseBudgetActionRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetQuery;
import com.bory.gad.expense.budget.dto.ExpenseBudgetStatusRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetUpsertRequest;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import com.bory.gad.expense.budget.service.impl.ExpenseBudgetServiceImpl;
import com.bory.gad.expense.budget.service.impl.ExpenseBudgetTxService;
import com.bory.gad.expense.budget.vo.ExpenseBudgetVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;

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
import static org.mockito.Mockito.when;

/**
 * 行政费用预算守卫：系统发号 GAD-EBD 拒绝手工编号、期间同公司 OPEN、分类同公司、部门为正整数、
 * 金额 &gt; 0 且最多 6 位小数、默认控制模式 WARNING、available = budget + adjusted - consumed 且 actual 不扣减、
 * DRAFT → ACTIVE/CLOSED、ACTIVE ↔ FROZEN、ACTIVE/FROZEN → CLOSED、CLOSED 终态、仅 DRAFT 可编辑、
 * BLOCK 可用金额不得为负、WARNING 已负预算可保持负值、重算与 CAS 冲突、幂等回放。
 */
class ExpenseBudgetGuardTest extends ExpenseBudgetGuardTestBase {

    private ExpenseBudgetMapper budgetMapper;
    private ExpenseBudgetPeriodMapper periodMapper;
    private ExpenseCategoryMapper categoryMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseBudgetServiceImpl service;

    @BeforeEach
    void setUp() {
        budgetMapper = mock(ExpenseBudgetMapper.class);
        periodMapper = mock(ExpenseBudgetPeriodMapper.class);
        categoryMapper = mock(ExpenseCategoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        ExpenseBudgetTxService realTx = new ExpenseBudgetTxService(budgetMapper, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new ExpenseBudgetServiceImpl(realTx, budgetMapper, periodMapper, categoryMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(ExpenseBudgetConstants.NUMBER_BUDGET, null))
                .thenReturn("GAD-EBD000001");
        when(budgetMapper.insert(any(ExpenseBudget.class))).thenAnswer(invocation -> {
            ExpenseBudget entity = invocation.getArgument(0);
            entity.setId(7001L);
            return 1;
        });
        when(budgetMapper.update(isNull(), any())).thenReturn(1);
        when(periodMapper.selectById(8001L)).thenReturn(period(8001L, 1L, "OPEN"));
        when(categoryMapper.selectById(9001L)).thenReturn(category(9001L, 1L));
    }

    private static ExpenseBudgetPeriod period(long id, long companyId, String status) {
        ExpenseBudgetPeriod period = new ExpenseBudgetPeriod();
        period.setId(id);
        period.setCompanyId(companyId);
        period.setPeriodStatus(status);
        return period;
    }

    private static ExpenseCategory category(long id, long companyId) {
        ExpenseCategory category = new ExpenseCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        return category;
    }

    private static ExpenseBudgetUpsertRequest upsert() {
        ExpenseBudgetUpsertRequest request = new ExpenseBudgetUpsertRequest();
        request.setCompanyId(1L);
        request.setBudgetName("2026年行政办公预算");
        request.setBudgetPeriodId(8001L);
        request.setExpenseCategoryId(9001L);
        request.setDepartmentId(10L);
        request.setCostCenterCode("CC-01");
        request.setCurrencyCode("cny");
        request.setBudgetAmount(new BigDecimal("1000"));
        return request;
    }

    private static ExpenseBudget budget(String status, String controlMode, String budgetAmount,
                                        String adjusted, String consumed, String actual,
                                        String available) {
        ExpenseBudget budget = new ExpenseBudget();
        budget.setId(7001L);
        budget.setCompanyId(1L);
        budget.setBudgetNo("GAD-EBD000001");
        budget.setBudgetName("2026年行政办公预算");
        budget.setBudgetPeriodId(8001L);
        budget.setExpenseCategoryId(9001L);
        budget.setDepartmentId(10L);
        budget.setCurrencyCode("CNY");
        budget.setBudgetAmount(new BigDecimal(budgetAmount));
        budget.setAdjustedAmount(new BigDecimal(adjusted));
        budget.setConsumedAmount(new BigDecimal(consumed));
        budget.setActualAmount(new BigDecimal(actual));
        budget.setAvailableAmount(new BigDecimal(available));
        budget.setControlMode(controlMode);
        budget.setBudgetStatus(status);
        budget.setCreatedBy(9L);
        return budget;
    }

    private static ExpenseBudgetStatusRequest statusRequest(String status) {
        ExpenseBudgetStatusRequest request = new ExpenseBudgetStatusRequest();
        request.setCompanyId(1L);
        request.setStatus(status);
        request.setReason("状态调整");
        return request;
    }

    private static ExpenseBudgetActionRequest actionRequest() {
        ExpenseBudgetActionRequest request = new ExpenseBudgetActionRequest();
        request.setCompanyId(1L);
        request.setReason("重算");
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_generatesNumberDefaultsWarningModeAndZeroBalances() {
        String id = service.create(upsert(), "k");
        assertEquals("7001", id);
        ArgumentCaptor<ExpenseBudget> captor = ArgumentCaptor.forClass(ExpenseBudget.class);
        verify(budgetMapper).insert(captor.capture());
        ExpenseBudget saved = captor.getValue();
        assertEquals("GAD-EBD000001", saved.getBudgetNo());
        assertEquals("DRAFT", saved.getBudgetStatus());
        assertEquals("WARNING", saved.getControlMode());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(new BigDecimal("1000.000000"), saved.getBudgetAmount());
        assertEquals(new BigDecimal("0.000000"), saved.getAdjustedAmount());
        assertEquals(new BigDecimal("0.000000"), saved.getConsumedAmount());
        assertEquals(new BigDecimal("0.000000"), saved.getActualAmount());
        assertEquals(new BigDecimal("1000.000000"), saved.getAvailableAmount());
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"),
                eq(ExpenseBudgetConstants.ACTION_CREATE), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseBudgetConstants.BIZ_BUDGET), eq("k"),
                anyString(), eq(7001L), eq(1L), eq(2L));
    }

    @Test
    void create_blankControlModeDefaultsToWarning() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setControlMode("   ");
        service.create(request, "k");
        ArgumentCaptor<ExpenseBudget> captor = ArgumentCaptor.forClass(ExpenseBudget.class);
        verify(budgetMapper).insert(captor.capture());
        assertEquals("WARNING", captor.getValue().getControlMode());
    }

    @Test
    void create_rejectsManualBudgetNo() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setBudgetNo("MANUAL-001");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算编号由系统生成，不允许手工指定", ex.getMessage());
        verify(budgetMapper, never()).insert(any(ExpenseBudget.class));
    }

    @Test
    void create_rejectsBlankBudgetName() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setBudgetName("  ");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算名称不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsZeroBudgetAmount() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setBudgetAmount(BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算金额必须大于 0", ex.getMessage());
    }

    @Test
    void create_rejectsAmountWithTooManyDecimals() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setBudgetAmount(new BigDecimal("1.1234567"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算金额小数位超长，最多 6 位", ex.getMessage());
    }

    @Test
    void create_rejectsInvalidCurrency() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setCurrencyCode("US");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("币种必须为 3 位大写字母代码", ex.getMessage());
    }

    @Test
    void create_rejectsBlankCurrency() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setCurrencyCode(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("币种不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsInvalidControlMode() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setControlMode("STRICT");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算控制模式不正确：STRICT", ex.getMessage());
    }

    @Test
    void create_rejectsMissingPeriodId() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setBudgetPeriodId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算期间ID不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsPeriodOfOtherCompany() {
        when(periodMapper.selectById(8001L)).thenReturn(period(8001L, 2L, "OPEN"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("预算期间不存在或不属于当前公司", ex.getMessage());
    }

    @Test
    void create_rejectsClosedPeriod() {
        when(periodMapper.selectById(8001L)).thenReturn(period(8001L, 1L, "CLOSED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("预算期间已关闭，不允许维护预算", ex.getMessage());
    }

    @Test
    void create_rejectsCategoryOfOtherCompany() {
        when(categoryMapper.selectById(9001L)).thenReturn(category(9001L, 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("费用分类不存在或不属于当前公司", ex.getMessage());
    }

    @Test
    void create_rejectsNonPositiveDepartmentId() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setDepartmentId(0L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算部门ID格式不正确", ex.getMessage());
    }

    @Test
    void create_allowsOptionalCategoryAndDepartment() {
        ExpenseBudgetUpsertRequest request = upsert();
        request.setExpenseCategoryId(null);
        request.setDepartmentId(null);
        assertEquals("7001", service.create(request, "k"));
        ArgumentCaptor<ExpenseBudget> captor = ArgumentCaptor.forClass(ExpenseBudget.class);
        verify(budgetMapper).insert(captor.capture());
        assertEquals(null, captor.getValue().getExpenseCategoryId());
        assertEquals(null, captor.getValue().getDepartmentId());
    }

    @Test
    void create_idempotencyReplayReturnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7001L);
        assertEquals("7001", service.create(upsert(), "k"));
        verify(budgetMapper, never()).insert(any(ExpenseBudget.class));
    }

    @Test
    void create_translatesDuplicateKeyToConflict() {
        when(budgetMapper.insert(any(ExpenseBudget.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsert(), "k"));
        assertEquals("预算编号已存在", ex.getMessage());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNonDraftBudget() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(7001L, upsert(), "k"));
        assertEquals("仅草稿(DRAFT)状态的预算允许修改，当前状态：ACTIVE", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void update_recomputesAvailableAndWritesCasConditions() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "1000.000000", "100.000000", "300.000000", "50.000000", "800.000000"));
        ExpenseBudgetUpsertRequest request = upsert();
        request.setBudgetAmount(new BigDecimal("5000"));
        request.setControlMode("BLOCK");
        service.update(7001L, request, "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper wrapper = captor.getValue();
        assertTrue(wrapper.getParamNameValuePairs()
                .containsValue(new BigDecimal("5000.000000")));
        assertTrue(wrapper.getParamNameValuePairs()
                .containsValue(new BigDecimal("4800.000000")));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("BLOCK"));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(ExpenseBudgetConstants.ACTION_UPDATE), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseBudgetConstants.BIZ_BUDGET), eq("k"),
                anyString(), eq(7001L), eq(1L), eq(2L));
    }

    @Test
    void update_blockModeRejectsNegativeAvailable() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "BLOCK",
                "1000.000000", "0.000000", "1200.000000", "0.000000", "-200.000000"));
        ExpenseBudgetUpsertRequest request = upsert();
        request.setControlMode("BLOCK");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(7001L, request, "k"));
        assertEquals("BLOCK 控制模式下预算可用金额不能为负数：预算金额 1000.000000，已调整 0.000000，已占用 1200.000000",
                ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void update_warningModeRejectsTurningPositiveAvailableNegative() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "1000.000000", "0.000000", "100.000000", "0.000000", "900.000000"));
        ExpenseBudgetUpsertRequest request = upsert();
        request.setBudgetAmount(new BigDecimal("50"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(7001L, request, "k"));
        assertEquals("预算金额调整后可用金额不能为负数：预算金额 50.000000，已调整 0.000000，已占用 100.000000",
                ex.getMessage());
    }

    @Test
    void update_warningModeAllowsAlreadyNegativeBudgetToRemainNegative() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "1000.000000", "0.000000", "1200.000000", "0.000000", "-200.000000"));
        ExpenseBudgetUpsertRequest request = upsert();
        request.setBudgetAmount(new BigDecimal("1100"));
        service.update(7001L, request, "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("1100.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("-100.000000")));
    }

    @Test
    void update_idempotencyReplaySkipsWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7001L);
        service.update(7001L, upsert(), "k");
        verify(budgetMapper, never()).selectById(any());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsClosedPeriodReference() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        when(periodMapper.selectById(8001L)).thenReturn(period(8001L, 1L, "CLOSED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(7001L, upsert(), "k"));
        assertEquals("预算期间已关闭，不允许维护预算", ex.getMessage());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void changeStatus_draftToActiveAllowed() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        service.changeStatus(1L, 7001L, statusRequest("active"), "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("ACTIVE"));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("ACTIVE"),
                eq(ExpenseBudgetConstants.ACTION_STATUS_CHANGE), eq(operator), anyString());
    }

    @Test
    void changeStatus_draftToFrozenRejected() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 7001L, statusRequest("FROZEN"), "k"));
        assertEquals("预算状态不允许从 DRAFT 流转到 FROZEN", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatus_activeToFrozenAllowed() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        service.changeStatus(1L, 7001L, statusRequest("FROZEN"), "k");
        verify(budgetMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("FROZEN"),
                eq(ExpenseBudgetConstants.ACTION_STATUS_CHANGE), eq(operator), anyString());
    }

    @Test
    void changeStatus_activeToDraftRejected() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 7001L, statusRequest("DRAFT"), "k"));
        assertEquals("预算状态不允许从 ACTIVE 流转到 DRAFT", ex.getMessage());
    }

    @Test
    void changeStatus_frozenToActiveAllowed() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("FROZEN", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        service.changeStatus(1L, 7001L, statusRequest("ACTIVE"), "k");
        verify(budgetMapper).update(isNull(), any());
    }

    @Test
    void changeStatus_activeToClosedAllowed() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        service.changeStatus(1L, 7001L, statusRequest("CLOSED"), "k");
        verify(budgetMapper).update(isNull(), any());
    }

    @Test
    void changeStatus_frozenToClosedAllowed() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("FROZEN", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        service.changeStatus(1L, 7001L, statusRequest("CLOSED"), "k");
        verify(budgetMapper).update(isNull(), any());
    }

    @Test
    void changeStatus_closedTerminalRejected() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("CLOSED", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 7001L, statusRequest("ACTIVE"), "k"));
        assertEquals("已关闭(CLOSED)的预算不可再变更状态", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatus_sameStatusRejected() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 7001L, statusRequest("ACTIVE"), "k"));
        assertEquals("预算状态不允许从 ACTIVE 流转到 ACTIVE", ex.getMessage());
    }

    @Test
    void changeStatus_blockNegativeAvailableActivateRejected() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "BLOCK",
                "100.000000", "0.000000", "200.000000", "0.000000", "-100.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 7001L, statusRequest("ACTIVE"), "k"));
        assertEquals("BLOCK 控制模式下预算可用金额为负数（-100.000000），不允许启用",
                ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatus_warningNegativeAvailableActivateAllowed() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("DRAFT", "WARNING",
                "100.000000", "0.000000", "200.000000", "0.000000", "-100.000000"));
        service.changeStatus(1L, 7001L, statusRequest("ACTIVE"), "k");
        verify(budgetMapper).update(isNull(), any());
    }

    @Test
    void changeStatus_invalidStatusRejected() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 7001L, statusRequest("BAD"), "k"));
        assertEquals("预算状态不正确：BAD", ex.getMessage());
    }

    @Test
    void changeStatus_idempotencyReplaySkipsWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7001L);
        service.changeStatus(1L, 7001L, statusRequest("ACTIVE"), "k");
        verify(budgetMapper, never()).selectById(any());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 重算

    @Test
    void recalc_activeBudgetReturnsComputedAvailableWithoutActualDeduction() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "100.000000", "300.000000", "500.000000", "999.000000"));
        ExpenseBudgetVO vo = service.recalc(1L, 7001L, actionRequest(), "k");
        assertEquals("800.000000", vo.getAvailableAmount());
        assertEquals("500.000000", vo.getActualAmount());
        assertEquals("300.000000", vo.getConsumedAmount());
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("800.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(ExpenseBudgetConstants.ACTION_RECALC), eq(operator), anyString());
    }

    @Test
    void recalc_closedBudgetRejected() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("CLOSED", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.recalc(1L, 7001L, actionRequest(), "k"));
        assertEquals("已关闭(CLOSED)的预算不允许重算", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void recalc_blockModeNegativeResultRejected() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "BLOCK",
                "100.000000", "0.000000", "200.000000", "0.000000", "100.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.recalc(1L, 7001L, actionRequest(), "k"));
        assertEquals("BLOCK 控制模式下预算可用金额不能为负数：重算结果 -100.000000",
                ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void recalc_warningModeNegativeResultAllowed() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "100.000000", "0.000000", "200.000000", "0.000000", "100.000000"));
        ExpenseBudgetVO vo = service.recalc(1L, 7001L, actionRequest(), "k");
        assertEquals("-100.000000", vo.getAvailableAmount());
        verify(budgetMapper).update(isNull(), any());
    }

    @Test
    void recalc_idempotencyReplayReturnsCurrentVoWithoutWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7001L);
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "777.000000"));
        ExpenseBudgetVO vo = service.recalc(1L, 7001L, actionRequest(), "k");
        assertEquals("777.000000", vo.getAvailableAmount());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void recalc_casConflictThrowsConflictException() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget("ACTIVE", "WARNING",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        when(budgetMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.recalc(1L, 7001L, actionRequest(), "k"));
        assertEquals("行政费用预算已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(409, ex.getCode());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_companyIsolationRejected() {
        ExpenseBudget budget = budget("DRAFT", "WARNING", "1000.000000", "0.000000",
                "0.000000", "0.000000", "1000.000000");
        budget.setCompanyId(2L);
        when(budgetMapper.selectById(7001L)).thenReturn(budget);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 7001L));
        assertEquals("行政费用预算不存在", ex.getMessage());
    }

    @Test
    void page_nullMapperResultReturnsEmptyPage() {
        ExpenseBudgetQuery query = new ExpenseBudgetQuery();
        query.setCompanyId(1L);
        when(budgetMapper.selectPage(any(), any())).thenReturn(null);
        assertEquals(0, service.page(query).getTotal());
    }

    @Test
    void page_invalidStatusRejected() {
        ExpenseBudgetQuery query = new ExpenseBudgetQuery();
        query.setCompanyId(1L);
        query.setBudgetStatus("BAD");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("预算状态不正确：BAD", ex.getMessage());
    }
}
