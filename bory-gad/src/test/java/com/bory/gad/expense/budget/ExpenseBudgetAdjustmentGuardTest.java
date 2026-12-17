package com.bory.gad.expense.budget;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.domain.ExpenseBudgetAdjustment;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentActionRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentQuery;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentUpsertRequest;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetAdjustmentMapper;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import com.bory.gad.expense.budget.service.impl.ExpenseBudgetAdjustmentServiceImpl;
import com.bory.gad.expense.budget.service.impl.ExpenseBudgetAdjustmentTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 预算调整单守卫：系统发号 GAD-EBA 拒绝手工编号、INCREASE/DECREASE/TRANSFER 类型校验、金额 &gt; 0、
 * 币种与预算一致且 TRANSFER 调出/调入不能相同、调整原因必填、预算非 CLOSED、仅 DRAFT 可编辑、
 * CANCELLED 终态、复核人不得为创建人、确认同事务按预算 ID 升序加锁并 CAS 更新 adjusted/available、
 * 调减/调出可用金额不得为负、CAS 失败整体回滚、幂等回放与审计留痕。
 */
class ExpenseBudgetAdjustmentGuardTest extends ExpenseBudgetGuardTestBase {

    private ExpenseBudgetAdjustmentMapper adjustmentMapper;
    private ExpenseBudgetMapper budgetMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseBudgetAdjustmentServiceImpl service;

    @BeforeEach
    void setUp() {
        adjustmentMapper = mock(ExpenseBudgetAdjustmentMapper.class);
        budgetMapper = mock(ExpenseBudgetMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        ExpenseBudgetAdjustmentTxService realTx = new ExpenseBudgetAdjustmentTxService(
                adjustmentMapper, budgetMapper, auditTrail, idempotencyGuard, numberGenerator);
        service = new ExpenseBudgetAdjustmentServiceImpl(realTx, adjustmentMapper, budgetMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(ExpenseBudgetConstants.NUMBER_ADJUSTMENT, null))
                .thenReturn("GAD-EBA000001");
        when(adjustmentMapper.insert(any(ExpenseBudgetAdjustment.class))).thenAnswer(invocation -> {
            ExpenseBudgetAdjustment entity = invocation.getArgument(0);
            entity.setId(7501L);
            return 1;
        });
        when(adjustmentMapper.update(isNull(), any())).thenReturn(1);
        when(budgetMapper.update(isNull(), any())).thenReturn(1);
        ExpenseBudget budget7001 = budget(7001L, 1L, "ACTIVE", "CNY", "1000.000000",
                "0.000000", "200.000000", "100.000000", "800.000000");
        ExpenseBudget budget7002 = budget(7002L, 1L, "ACTIVE", "CNY", "500.000000",
                "0.000000", "0.000000", "0.000000", "500.000000");
        when(budgetMapper.selectById(7001L)).thenReturn(budget7001);
        when(budgetMapper.selectById(7002L)).thenReturn(budget7002);
        when(budgetMapper.lockById(7001L)).thenReturn(budget7001);
        when(budgetMapper.lockById(7002L)).thenReturn(budget7002);
    }

    private static ExpenseBudget budget(long id, long companyId, String status, String currency,
                                        String budgetAmount, String adjusted, String consumed,
                                        String actual, String available) {
        ExpenseBudget budget = new ExpenseBudget();
        budget.setId(id);
        budget.setCompanyId(companyId);
        budget.setBudgetNo("GAD-EBD00000" + id);
        budget.setCurrencyCode(currency);
        budget.setBudgetAmount(new BigDecimal(budgetAmount));
        budget.setAdjustedAmount(new BigDecimal(adjusted));
        budget.setConsumedAmount(new BigDecimal(consumed));
        budget.setActualAmount(new BigDecimal(actual));
        budget.setAvailableAmount(new BigDecimal(available));
        budget.setControlMode("WARNING");
        budget.setBudgetStatus(status);
        return budget;
    }

    private static ExpenseBudgetAdjustment adjustment(String status, String type, long budgetId,
                                                      String amount, String currency,
                                                      Long sourceBudgetId, Long targetBudgetId,
                                                      long createdBy) {
        ExpenseBudgetAdjustment adjustment = new ExpenseBudgetAdjustment();
        adjustment.setId(7501L);
        adjustment.setCompanyId(1L);
        adjustment.setAdjustmentNo("GAD-EBA000001");
        adjustment.setBudgetId(budgetId);
        adjustment.setAdjustmentType(type);
        adjustment.setAdjustmentAmount(new BigDecimal(amount));
        adjustment.setCurrencyCode(currency);
        adjustment.setSourceBudgetId(sourceBudgetId);
        adjustment.setTargetBudgetId(targetBudgetId);
        adjustment.setAdjustmentReason("业务调整");
        adjustment.setAdjustmentStatus(status);
        adjustment.setCreatedBy(createdBy);
        return adjustment;
    }

    private static ExpenseBudgetAdjustmentUpsertRequest increaseRequest() {
        ExpenseBudgetAdjustmentUpsertRequest request = new ExpenseBudgetAdjustmentUpsertRequest();
        request.setCompanyId(1L);
        request.setBudgetId(7001L);
        request.setAdjustmentType("INCREASE");
        request.setAdjustmentAmount(new BigDecimal("100"));
        request.setCurrencyCode("CNY");
        request.setAdjustmentReason("追加预算");
        return request;
    }

    private static ExpenseBudgetAdjustmentUpsertRequest transferRequest(long source, long target) {
        ExpenseBudgetAdjustmentUpsertRequest request = new ExpenseBudgetAdjustmentUpsertRequest();
        request.setCompanyId(1L);
        request.setBudgetId(7001L);
        request.setAdjustmentType("TRANSFER");
        request.setAdjustmentAmount(new BigDecimal("100"));
        request.setCurrencyCode("CNY");
        request.setSourceBudgetId(source);
        request.setTargetBudgetId(target);
        request.setAdjustmentReason("部门间预算调拨");
        return request;
    }

    private static ExpenseBudgetAdjustmentActionRequest actionRequest() {
        ExpenseBudgetAdjustmentActionRequest request = new ExpenseBudgetAdjustmentActionRequest();
        request.setCompanyId(1L);
        request.setReason("审批通过");
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_increaseGeneratesNumberDraftAndNullsTransferFields() {
        ExpenseBudgetAdjustmentUpsertRequest request = increaseRequest();
        request.setSourceBudgetId(7002L);
        request.setTargetBudgetId(7002L);
        String id = service.create(request, "k");
        assertEquals("7501", id);
        ArgumentCaptor<ExpenseBudgetAdjustment> captor =
                ArgumentCaptor.forClass(ExpenseBudgetAdjustment.class);
        verify(adjustmentMapper).insert(captor.capture());
        ExpenseBudgetAdjustment saved = captor.getValue();
        assertEquals("GAD-EBA000001", saved.getAdjustmentNo());
        assertEquals("DRAFT", saved.getAdjustmentStatus());
        assertEquals("INCREASE", saved.getAdjustmentType());
        assertEquals(7001L, saved.getBudgetId());
        assertEquals(0, new BigDecimal("100").compareTo(saved.getAdjustmentAmount()));
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(null, saved.getSourceBudgetId());
        assertEquals(null, saved.getTargetBudgetId());
        assertEquals("追加预算", saved.getAdjustmentReason());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(null, saved.getReviewedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq(7501L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"),
                eq(ExpenseBudgetConstants.ACTION_CREATE), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq("k"), anyString(), eq(7501L), eq(1L), eq(2L));
    }

    @Test
    void create_transferKeepsSourceAndTargetBudgets() {
        service.create(transferRequest(7001L, 7002L), "k");
        ArgumentCaptor<ExpenseBudgetAdjustment> captor =
                ArgumentCaptor.forClass(ExpenseBudgetAdjustment.class);
        verify(adjustmentMapper).insert(captor.capture());
        assertEquals(7001L, captor.getValue().getSourceBudgetId());
        assertEquals(7002L, captor.getValue().getTargetBudgetId());
    }

    @Test
    void create_rejectsManualAdjustmentNo() {
        ExpenseBudgetAdjustmentUpsertRequest request = increaseRequest();
        request.setAdjustmentNo("MANUAL-001");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算调整单号由系统生成，不允许手工指定", ex.getMessage());
        verify(adjustmentMapper, never()).insert(any(ExpenseBudgetAdjustment.class));
    }

    @Test
    void create_rejectsInvalidAdjustmentType() {
        ExpenseBudgetAdjustmentUpsertRequest request = increaseRequest();
        request.setAdjustmentType("BONUS");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("调整类型不正确：BONUS", ex.getMessage());
    }

    @Test
    void create_rejectsZeroAmount() {
        ExpenseBudgetAdjustmentUpsertRequest request = increaseRequest();
        request.setAdjustmentAmount(BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("调整金额必须大于 0", ex.getMessage());
    }

    @Test
    void create_rejectsInvalidCurrency() {
        ExpenseBudgetAdjustmentUpsertRequest request = increaseRequest();
        request.setCurrencyCode("US");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("币种必须为 3 位大写字母代码", ex.getMessage());
    }

    @Test
    void create_rejectsBlankAdjustmentReason() {
        ExpenseBudgetAdjustmentUpsertRequest request = increaseRequest();
        request.setAdjustmentReason("  ");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("调整原因不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsMissingBudgetId() {
        ExpenseBudgetAdjustmentUpsertRequest request = increaseRequest();
        request.setBudgetId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("预算ID不能为空", ex.getMessage());
    }

    @Test
    void create_rejectsBudgetOfOtherCompany() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget(7001L, 2L, "ACTIVE", "CNY",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(increaseRequest(), "k"));
        assertEquals("行政费用预算不存在或不属于当前公司", ex.getMessage());
    }

    @Test
    void create_rejectsClosedBudget() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget(7001L, 1L, "CLOSED", "CNY",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(increaseRequest(), "k"));
        assertEquals("行政费用预算已关闭(CLOSED)，不允许调整", ex.getMessage());
    }

    @Test
    void create_rejectsCurrencyMismatchWithBudget() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget(7001L, 1L, "ACTIVE", "USD",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(increaseRequest(), "k"));
        assertEquals("调整币种与预算币种不一致", ex.getMessage());
    }

    @Test
    void create_transferRejectsMissingSourceBudgetId() {
        ExpenseBudgetAdjustmentUpsertRequest request = transferRequest(7001L, 7002L);
        request.setSourceBudgetId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("调出预算ID不能为空", ex.getMessage());
    }

    @Test
    void create_transferRejectsMissingTargetBudgetId() {
        ExpenseBudgetAdjustmentUpsertRequest request = transferRequest(7001L, 7002L);
        request.setTargetBudgetId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("调入预算ID不能为空", ex.getMessage());
    }

    @Test
    void create_transferRejectsSameSourceAndTarget() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(transferRequest(7001L, 7001L), "k"));
        assertEquals("调出预算与调入预算不能相同", ex.getMessage());
    }

    @Test
    void create_transferRejectsSourceOfOtherCompany() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget(7001L, 2L, "ACTIVE", "CNY",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        // 主预算使用 7002（同公司有效），调出预算 7001 属于其他公司
        ExpenseBudgetAdjustmentUpsertRequest request = transferRequest(7001L, 7002L);
        request.setBudgetId(7002L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("调出预算不存在或不属于当前公司", ex.getMessage());
    }

    @Test
    void create_transferRejectsTargetOfOtherCompany() {
        when(budgetMapper.selectById(7002L)).thenReturn(budget(7002L, 2L, "ACTIVE", "CNY",
                "500.000000", "0.000000", "0.000000", "0.000000", "500.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(transferRequest(7001L, 7002L), "k"));
        assertEquals("调入预算不存在或不属于当前公司", ex.getMessage());
    }

    @Test
    void create_transferRejectsClosedSourceBudget() {
        when(budgetMapper.selectById(7001L)).thenReturn(budget(7001L, 1L, "CLOSED", "CNY",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ExpenseBudgetAdjustmentUpsertRequest request = transferRequest(7001L, 7002L);
        request.setBudgetId(7002L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("调出预算已关闭(CLOSED)，不允许调整", ex.getMessage());
    }

    @Test
    void create_transferRejectsSourceCurrencyMismatch() {
        ExpenseBudgetAdjustmentUpsertRequest request = transferRequest(7001L, 7002L);
        request.setBudgetId(7002L);
        request.setCurrencyCode("USD");
        ExpenseBudget budget7002 = budget(7002L, 1L, "ACTIVE", "USD", "500.000000",
                "0.000000", "0.000000", "0.000000", "500.000000");
        when(budgetMapper.selectById(7002L)).thenReturn(budget7002);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("调整币种与调出预算币种不一致", ex.getMessage());
    }

    @Test
    void create_transferRejectsTargetCurrencyMismatch() {
        when(budgetMapper.selectById(7002L)).thenReturn(budget(7002L, 1L, "ACTIVE", "USD",
                "500.000000", "0.000000", "0.000000", "0.000000", "500.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(transferRequest(7001L, 7002L), "k"));
        assertEquals("调整币种与调入预算币种不一致", ex.getMessage());
    }

    @Test
    void create_idempotencyReplayReturnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7501L);
        assertEquals("7501", service.create(increaseRequest(), "k"));
        verify(adjustmentMapper, never()).insert(any(ExpenseBudgetAdjustment.class));
    }

    @Test
    void create_translatesDuplicateKeyToConflict() {
        when(adjustmentMapper.insert(any(ExpenseBudgetAdjustment.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(increaseRequest(), "k"));
        assertEquals("预算调整单号已存在", ex.getMessage());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNonDraftAdjustment() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("CONFIRMED", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(7501L, increaseRequest(), "k"));
        assertEquals("仅草稿(DRAFT)状态的预算调整单允许修改，当前状态：CONFIRMED", ex.getMessage());
        verify(adjustmentMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsClosedBudget() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        when(budgetMapper.selectById(7001L)).thenReturn(budget(7001L, 1L, "CLOSED", "CNY",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(7501L, increaseRequest(), "k"));
        assertEquals("行政费用预算已关闭(CLOSED)，不允许调整", ex.getMessage());
    }

    @Test
    void update_draftAdjustmentWritesFieldsAndAudit() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        ExpenseBudgetAdjustmentUpsertRequest request = increaseRequest();
        request.setAdjustmentType("DECREASE");
        request.setAdjustmentAmount(new BigDecimal("200"));
        service.update(7501L, request, "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(adjustmentMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("DECREASE"));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("200.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq(7501L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(ExpenseBudgetConstants.ACTION_UPDATE), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq("k"), anyString(), eq(7501L), eq(1L), eq(2L));
    }

    @Test
    void update_rejectsAdjustmentOfOtherCompany() {
        ExpenseBudgetAdjustment other = adjustment("DRAFT", "INCREASE", 7001L, "100.000000",
                "CNY", null, null, 9L);
        other.setCompanyId(2L);
        when(adjustmentMapper.selectById(7501L)).thenReturn(other);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(7501L, increaseRequest(), "k"));
        assertEquals("预算调整单不存在", ex.getMessage());
    }

    @Test
    void update_idempotencyReplaySkipsWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7501L);
        service.update(7501L, increaseRequest(), "k");
        verify(adjustmentMapper, never()).selectById(any());
        verify(adjustmentMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 确认（服务守卫）

    @Test
    void confirm_rejectsCancelledAdjustment() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("CANCELLED", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("已取消(CANCELLED)的预算调整单不可确认", ex.getMessage());
    }

    @Test
    void confirm_rejectsAlreadyConfirmedAdjustment() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("CONFIRMED", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("预算调整单已确认，不可重复确认", ex.getMessage());
    }

    @Test
    void confirm_rejectsCreatorAsReviewer() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("复核人不能与创建人相同", ex.getMessage());
        verify(budgetMapper, never()).lockById(any());
    }

    @Test
    void confirm_idempotencyReplaySkipsWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7501L);
        service.confirm(1L, 7501L, actionRequest(), "k");
        verify(adjustmentMapper, never()).selectById(any());
        verify(adjustmentMapper, never()).update(isNull(), any());
        verify(budgetMapper, never()).lockById(any());
    }

    @Test
    void confirm_increaseAppliesAdjustedAndAvailableAtomically() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        service.confirm(1L, 7501L, actionRequest(), "k");
        ArgumentCaptor<LambdaUpdateWrapper> adjustmentCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(adjustmentMapper).update(isNull(), adjustmentCaptor.capture());
        assertTrue(adjustmentCaptor.getValue().getParamNameValuePairs()
                .containsValue("CONFIRMED"));
        assertTrue(adjustmentCaptor.getValue().getParamNameValuePairs().containsValue(2L));
        ArgumentCaptor<LambdaUpdateWrapper> budgetCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), budgetCaptor.capture());
        LambdaUpdateWrapper wrapper = budgetCaptor.getValue();
        assertTrue(wrapper.getParamNameValuePairs().containsValue(new BigDecimal("100.000000")));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(new BigDecimal("900.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq(7501L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CONFIRMED"),
                eq(ExpenseBudgetConstants.ACTION_CONFIRM), eq(operator), anyString());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(ExpenseBudgetConstants.ACTION_ADJUSTMENT_APPLY), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq("k"), anyString(), eq(7501L), eq(1L), eq(2L));
    }

    @Test
    void confirm_decreaseReducesAdjustedAndRecomputesAvailable() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "DECREASE",
                7001L, "300.000000", "CNY", null, null, 9L));
        when(budgetMapper.lockById(7001L)).thenReturn(budget(7001L, 1L, "ACTIVE", "CNY",
                "1000.000000", "500.000000", "200.000000", "100.000000", "1300.000000"));
        service.confirm(1L, 7501L, actionRequest(), "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("200.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("1000.000000")));
    }

    @Test
    void confirm_decreaseRejectsNegativeAvailableWithoutAnyWrite() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "DECREASE",
                7001L, "900.000000", "CNY", null, null, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调减后预算可用金额不能为负数：当前可用 800.000000，本次调减 900.000000",
                ex.getMessage());
        verify(adjustmentMapper, never()).update(isNull(), any());
        verify(budgetMapper, never()).update(isNull(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(),
                any(), any());
    }

    // ------------------------------------------------------------ 确认（事务守卫）

    @Test
    void confirm_txRejectsClosedBudget() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        when(budgetMapper.lockById(7001L)).thenReturn(budget(7001L, 1L, "CLOSED", "CNY",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("预算已关闭(CLOSED)，不允许调整", ex.getMessage());
        verify(adjustmentMapper, never()).update(isNull(), any());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void confirm_txRejectsCurrencyMismatch() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        when(budgetMapper.lockById(7001L)).thenReturn(budget(7001L, 1L, "ACTIVE", "USD",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调整币种与预算币种不一致", ex.getMessage());
        verify(adjustmentMapper, never()).update(isNull(), any());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void confirm_txRejectsMissingBudget() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        when(budgetMapper.lockById(7001L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("行政费用预算不存在", ex.getMessage());
    }

    @Test
    void confirm_txRejectsBudgetOfOtherCompany() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        when(budgetMapper.lockById(7001L)).thenReturn(budget(7001L, 2L, "ACTIVE", "CNY",
                "1000.000000", "0.000000", "0.000000", "0.000000", "1000.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("行政费用预算不存在", ex.getMessage());
    }

    @Test
    void confirm_txRejectsMissingBudgetId() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                0L, "100.000000", "CNY", null, null, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("预算ID不能为空", ex.getMessage());
    }

    @Test
    void confirm_txRejectsUnknownAdjustmentType() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "BONUS",
                7001L, "100.000000", "CNY", null, null, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("预算调整类型不正确：BONUS", ex.getMessage());
    }

    @Test
    void confirm_txRejectsZeroAmount() {
        ExpenseBudgetAdjustment current = adjustment("DRAFT", "INCREASE", 7001L, "0",
                "CNY", null, null, 9L);
        ExpenseBudgetAdjustmentTxService tx = new ExpenseBudgetAdjustmentTxService(
                adjustmentMapper, budgetMapper, auditTrail, idempotencyGuard, numberGenerator);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> tx.confirm(current, operator, "确认", "k", "fp"));
        assertEquals("调整金额必须大于 0", ex.getMessage());
        verify(budgetMapper, never()).lockById(any());
    }

    @Test
    void confirm_txRejectsTransferWithoutSource() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", null, 7002L, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调出预算ID不能为空", ex.getMessage());
    }

    @Test
    void confirm_txRejectsTransferWithoutTarget() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", 7001L, null, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调入预算ID不能为空", ex.getMessage());
    }

    @Test
    void confirm_txRejectsTransferSameBudget() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", 7001L, 7001L, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调出预算与调入预算不能相同", ex.getMessage());
        verify(budgetMapper, never()).lockById(any());
    }

    @Test
    void confirm_transferUpdatesBothBudgetsAtomicallyAndLocksAscending() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", 7001L, 7002L, 9L));
        service.confirm(1L, 7501L, actionRequest(), "k");
        InOrder order = inOrder(budgetMapper);
        order.verify(budgetMapper).lockById(7001L);
        order.verify(budgetMapper).lockById(7002L);
        verify(adjustmentMapper).update(isNull(), any());
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper, times(2)).update(isNull(), captor.capture());
        List<LambdaUpdateWrapper> wrappers = captor.getAllValues();
        assertTrue(wrappers.get(0).getParamNameValuePairs()
                .containsValue(new BigDecimal("-100.000000")));
        assertTrue(wrappers.get(0).getParamNameValuePairs()
                .containsValue(new BigDecimal("700.000000")));
        assertTrue(wrappers.get(1).getParamNameValuePairs()
                .containsValue(new BigDecimal("100.000000")));
        assertTrue(wrappers.get(1).getParamNameValuePairs()
                .containsValue(new BigDecimal("600.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq(7501L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CONFIRMED"),
                eq(ExpenseBudgetConstants.ACTION_CONFIRM), eq(operator), anyString());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7001L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(ExpenseBudgetConstants.ACTION_ADJUSTMENT_APPLY), eq(operator), anyString());
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET), eq(7002L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("ACTIVE"),
                eq(ExpenseBudgetConstants.ACTION_ADJUSTMENT_APPLY), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq("k"), anyString(), eq(7501L), eq(1L), eq(2L));
    }

    @Test
    void confirm_transferLocksAscendingWhenSourceIdIsHigher() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7002L, "100.000000", "CNY", 7002L, 7001L, 9L));
        service.confirm(1L, 7501L, actionRequest(), "k");
        InOrder order = inOrder(budgetMapper);
        order.verify(budgetMapper).lockById(7001L);
        order.verify(budgetMapper).lockById(7002L);
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(budgetMapper, times(2)).update(isNull(), captor.capture());
        List<LambdaUpdateWrapper> wrappers = captor.getAllValues();
        // 第一次更新调出预算 7002：adjusted -100，available 400
        assertTrue(wrappers.get(0).getParamNameValuePairs()
                .containsValue(new BigDecimal("400.000000")));
        // 第二次更新调入预算 7001：adjusted +100，available 900
        assertTrue(wrappers.get(1).getParamNameValuePairs()
                .containsValue(new BigDecimal("900.000000")));
    }

    @Test
    void confirm_transferRejectsInsufficientSourceAvailable() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "900.000000", "CNY", 7001L, 7002L, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调出预算可用金额不足：当前可用 800.000000，本次调出 900.000000",
                ex.getMessage());
        verify(adjustmentMapper, never()).update(isNull(), any());
        verify(budgetMapper, never()).update(isNull(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void confirm_transferRejectsClosedTargetBudget() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", 7001L, 7002L, 9L));
        when(budgetMapper.lockById(7002L)).thenReturn(budget(7002L, 1L, "CLOSED", "CNY",
                "500.000000", "0.000000", "0.000000", "0.000000", "500.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("预算已关闭(CLOSED)，不允许调整", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void confirm_transferRejectsTargetCurrencyMismatch() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", 7001L, 7002L, 9L));
        when(budgetMapper.lockById(7002L)).thenReturn(budget(7002L, 1L, "ACTIVE", "USD",
                "500.000000", "0.000000", "0.000000", "0.000000", "500.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调整币种与预算币种不一致", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void confirm_transferRejectsMissingTargetBudget() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", 7001L, 7002L, 9L));
        when(budgetMapper.lockById(7002L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调出或调入预算不存在", ex.getMessage());
        verify(budgetMapper, never()).update(isNull(), any());
    }

    @Test
    void confirm_transferRejectsTargetBudgetOfOtherCompany() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", 7001L, 7002L, 9L));
        when(budgetMapper.lockById(7002L)).thenReturn(budget(7002L, 2L, "ACTIVE", "CNY",
                "500.000000", "0.000000", "0.000000", "0.000000", "500.000000"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("调出或调入预算不存在", ex.getMessage());
    }

    @Test
    void confirm_markConfirmedCasConflictStopsBeforeBudgetUpdates() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        when(adjustmentMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("预算调整单已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(409, ex.getCode());
        verify(budgetMapper, never()).update(isNull(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(),
                any(), any());
    }

    @Test
    void confirm_transferSecondBudgetCasConflictThrowsForAtomicRollback() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "TRANSFER",
                7001L, "100.000000", "CNY", 7001L, 7002L, 9L));
        when(budgetMapper.update(isNull(), any())).thenReturn(1, 0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 7501L, actionRequest(), "k"));
        assertEquals("行政费用预算已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(adjustmentMapper).update(isNull(), any());
        verify(budgetMapper, times(2)).update(isNull(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(),
                any(), any());
    }

    // ------------------------------------------------------------ 取消

    @Test
    void cancel_draftAdjustmentAllowed() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("DRAFT", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        service.cancel(1L, 7501L, actionRequest(), "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(adjustmentMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("CANCELLED"));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq(7501L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CANCELLED"),
                eq(ExpenseBudgetConstants.ACTION_CANCEL), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq("k"), anyString(), eq(7501L), eq(1L), eq(2L));
    }

    @Test
    void cancel_confirmedAdjustmentAllowed() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("CONFIRMED", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        service.cancel(1L, 7501L, actionRequest(), "k");
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(adjustmentMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue("CANCELLED"));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT),
                eq(7501L), eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("CANCELLED"),
                eq(ExpenseBudgetConstants.ACTION_CANCEL), eq(operator), anyString());
    }

    @Test
    void cancel_cancelledTerminalRejected() {
        when(adjustmentMapper.selectById(7501L)).thenReturn(adjustment("CANCELLED", "INCREASE",
                7001L, "100.000000", "CNY", null, null, 9L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 7501L, actionRequest(), "k"));
        assertEquals("预算调整单已取消(CANCELLED)，不可重复取消", ex.getMessage());
        verify(adjustmentMapper, never()).update(isNull(), any());
    }

    @Test
    void cancel_idempotencyReplaySkipsWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7501L);
        service.cancel(1L, 7501L, actionRequest(), "k");
        verify(adjustmentMapper, never()).selectById(any());
        verify(adjustmentMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_companyIsolationRejected() {
        ExpenseBudgetAdjustment other = adjustment("DRAFT", "INCREASE", 7001L, "100.000000",
                "CNY", null, null, 9L);
        other.setCompanyId(2L);
        when(adjustmentMapper.selectById(7501L)).thenReturn(other);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 7501L));
        assertEquals("预算调整单不存在", ex.getMessage());
    }

    @Test
    void page_invalidAdjustmentTypeRejected() {
        ExpenseBudgetAdjustmentQuery query = new ExpenseBudgetAdjustmentQuery();
        query.setCompanyId(1L);
        query.setAdjustmentType("BAD");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("调整类型不正确：BAD", ex.getMessage());
    }

    @Test
    void page_nullMapperResultReturnsEmptyPage() {
        ExpenseBudgetAdjustmentQuery query = new ExpenseBudgetAdjustmentQuery();
        query.setCompanyId(1L);
        when(adjustmentMapper.selectPage(any(), any())).thenReturn(null);
        assertEquals(0, service.page(query).getTotal());
    }
}
