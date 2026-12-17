package com.bory.gad.canteen.finance;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.canteen.finance.dto.CanteenExpenseActionRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseQuery;
import com.bory.gad.canteen.finance.dto.CanteenExpenseUpsertRequest;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseMapper;
import com.bory.gad.canteen.finance.service.impl.CanteenExpenseServiceImpl;
import com.bory.gad.canteen.finance.service.impl.CanteenExpenseTxService;
import com.bory.gad.canteen.finance.vo.CanteenExpenseVO;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * GAD-07 7C 餐厅日常费用守卫：费用编号由发号规则 GAD_CANTEEN_EXPENSE 生成（GAD-CEX + 6 位序列）且拒绝手工指定、
 * 餐厅同公司校验、类型/日期/说明/金额(>0, 2 位小数)/币种校验、仅 DRAFT 可编辑（expense_no 不可变、确认后金额不可变）、
 * DRAFT→CONFIRMED（确认人≠创建人，登记 confirmed_by/at）、DRAFT/CONFIRMED→CANCELLED（已归集 SYNCED/已冲销 REVERSED
 * 禁止作废）、不做物理删除、CAS 冲突、业务历史（businessType=EXPENSE）+状态审计（GAD_CANTEEN_EXPENSE）+幂等重放。
 */
@SuppressWarnings({"rawtypes", "unchecked"})
class CanteenExpenseGuardTest extends CanteenFinanceGuardTestBase {

    private CanteenExpenseMapper expenseMapper;

    private CanteenMapper canteenMapper;

    private ICanteenBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private BusinessNumberGenerator numberGenerator;

    private CanteenExpenseServiceImpl service;

    @BeforeEach
    void setUp() {
        expenseMapper = mock(CanteenExpenseMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        businessHistoryService = mock(ICanteenBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);

        when(canteenMapper.selectById(3001L)).thenReturn(canteen(3001L, 1L));
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(CanteenFinanceConstants.NUMBER_EXPENSE), isNull()))
                .thenReturn("GAD-CEX000001");
        when(expenseMapper.insert(any(CanteenExpense.class))).thenAnswer(invocation -> {
            CanteenExpense entity = invocation.getArgument(0);
            entity.setId(1001L);
            return 1;
        });
        when(expenseMapper.update(isNull(), any())).thenReturn(1);

        CanteenExpenseTxService realTx = new CanteenExpenseTxService(expenseMapper,
                businessHistoryService, auditTrail, idempotencyGuard, numberGenerator);
        service = new CanteenExpenseServiceImpl(realTx, expenseMapper, canteenMapper,
                idempotencyGuard, companyScopeResolver);
    }

    private static Canteen canteen(long id, long companyId) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        canteen.setCanteenCode("CT001");
        canteen.setCanteenName("一号餐厅");
        canteen.setStatus("ACTIVE");
        return canteen;
    }

    private static CanteenExpense expense(long id, long companyId, String status, String collectStatus,
                                          Long confirmedBy) {
        CanteenExpense expense = new CanteenExpense();
        expense.setId(id);
        expense.setCompanyId(companyId);
        expense.setExpenseNo("GAD-CEX000001");
        expense.setCanteenId(3001L);
        expense.setExpenseType("UTILITY");
        expense.setExpenseDate(LocalDate.of(2026, 6, 15));
        expense.setExpenseDescription("6月电费");
        expense.setSupplierId(5001L);
        expense.setQuantity(new BigDecimal("2.0000"));
        expense.setUnitPrice(new BigDecimal("10.0000"));
        expense.setExpenseAmount(new BigDecimal("1200.00"));
        expense.setCurrencyCode("CNY");
        expense.setStatus(status);
        expense.setConfirmedBy(confirmedBy);
        expense.setConfirmedAt(confirmedBy == null ? null : LocalDateTime.of(2026, 6, 16, 10, 0));
        expense.setGad10CollectStatus(collectStatus);
        expense.setGad10ExpenseId("SYNCED".equals(collectStatus) ? 7001L : null);
        expense.setGad10SyncedAt("SYNCED".equals(collectStatus)
                ? LocalDateTime.of(2026, 6, 16, 11, 0) : null);
        expense.setRemark("备注");
        expense.setCreatedBy(7L);
        expense.setCreatedAt(LocalDateTime.of(2026, 6, 15, 9, 0));
        expense.setUpdatedAt(LocalDateTime.of(2026, 6, 16, 11, 0));
        return expense;
    }

    private static CanteenExpenseUpsertRequest createRequest() {
        CanteenExpenseUpsertRequest request = new CanteenExpenseUpsertRequest();
        request.setCompanyId(1L);
        request.setCanteenId(3001L);
        request.setExpenseType("utility");
        request.setExpenseDate(LocalDate.of(2026, 6, 15));
        request.setExpenseDescription(" 6月电费 ");
        request.setSupplierId(5001L);
        request.setQuantity(new BigDecimal("2.5"));
        request.setUnitPrice(new BigDecimal("10.12345"));
        request.setExpenseAmount(new BigDecimal("25.345"));
        request.setCurrencyCode("cny");
        request.setRemark(" 备注 ");
        return request;
    }

    private static CanteenExpenseActionRequest actionRequest(String reason) {
        CanteenExpenseActionRequest request = new CanteenExpenseActionRequest();
        request.setReason(reason);
        return request;
    }

    private static boolean hasParam(LambdaUpdateWrapper wrapper, Object value) {
        return wrapper.getParamNameValuePairs().containsValue(value);
    }

    private static boolean hasCollectionParam(LambdaUpdateWrapper wrapper, String element) {
        for (Object value : wrapper.getParamNameValuePairs().values()) {
            if (value instanceof java.util.Collection<?> collection && collection.contains(element)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasDecimalParam(LambdaUpdateWrapper wrapper, String expected) {
        for (Object value : wrapper.getParamNameValuePairs().values()) {
            if (value instanceof BigDecimal decimal && decimal.compareTo(new BigDecimal(expected)) == 0) {
                return true;
            }
        }
        return false;
    }

    @Test
    void create_generatesNumberWritesDefaultsHistoryAuditAndIdempotency() {
        CanteenExpenseUpsertRequest request = createRequest();

        String id = service.create(request, "k");
        assertEquals("1001", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next(CanteenFinanceConstants.NUMBER_EXPENSE, null);

        ArgumentCaptor<CanteenExpense> captor = ArgumentCaptor.forClass(CanteenExpense.class);
        verify(expenseMapper).insert(captor.capture());
        CanteenExpense saved = captor.getValue();
        assertEquals(1001L, saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-CEX000001", saved.getExpenseNo());
        assertEquals(3001L, saved.getCanteenId());
        assertEquals("UTILITY", saved.getExpenseType());
        assertEquals(LocalDate.of(2026, 6, 15), saved.getExpenseDate());
        assertEquals("6月电费", saved.getExpenseDescription());
        assertEquals(5001L, saved.getSupplierId());
        assertTrue(hasDecimalParamOf(saved.getQuantity(), "2.5000"));
        assertTrue(hasDecimalParamOf(saved.getUnitPrice(), "10.1235"));
        assertTrue(hasDecimalParamOf(saved.getExpenseAmount(), "25.35"));
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("备注", saved.getRemark());
        assertEquals("DRAFT", saved.getStatus());
        assertEquals("PENDING", saved.getGad10CollectStatus());
        assertNull(saved.getConfirmedBy());
        assertNull(saved.getConfirmedAt());
        assertNull(saved.getGad10ExpenseId());
        assertNull(saved.getGad10SyncedAt());
        assertEquals(2L, saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(1001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_CREATE), isNull(), afterCaptor.capture(),
                eq(CanteenFinanceConstants.DEFAULT_EXPENSE_CREATE_REASON), eq(2L));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"id\":\"1001\""));
        assertTrue(after.contains("\"expenseNo\":\"GAD-CEX000001\""));
        assertTrue(after.contains("\"expenseAmount\":\"25.35\""));
        assertTrue(after.contains("\"status\":\"DRAFT\""));
        assertTrue(after.contains("\"gad10CollectStatus\":\"PENDING\""));

        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"),
                eq(CanteenFinanceConstants.ACTION_CREATE), eq(operator),
                eq(CanteenFinanceConstants.DEFAULT_EXPENSE_CREATE_REASON));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));
    }

    private static boolean hasDecimalParamOf(BigDecimal actual, String expected) {
        return actual != null && actual.compareTo(new BigDecimal(expected)) == 0;
    }

    @Test
    void create_rejectsManualNumberAndValidatesFields() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        CanteenExpenseUpsertRequest missingCompany = createRequest();
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(missingCompany, "k")).getMessage());

        CanteenExpenseUpsertRequest manual = createRequest();
        manual.setExpenseNo("GAD-CEX999999");
        assertEquals("费用编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.create(manual, "k")).getMessage());

        CanteenExpenseUpsertRequest noType = createRequest();
        noType.setExpenseType("  ");
        assertEquals("费用类型不能为空", assertThrows(ServiceException.class,
                () -> service.create(noType, "k")).getMessage());

        CanteenExpenseUpsertRequest badType = createRequest();
        badType.setExpenseType("bad");
        assertEquals("费用类型不正确：BAD", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        CanteenExpenseUpsertRequest noDate = createRequest();
        noDate.setExpenseDate(null);
        assertEquals("费用发生日期不能为空", assertThrows(ServiceException.class,
                () -> service.create(noDate, "k")).getMessage());

        CanteenExpenseUpsertRequest blankDesc = createRequest();
        blankDesc.setExpenseDescription(" ");
        assertEquals("费用说明不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankDesc, "k")).getMessage());

        CanteenExpenseUpsertRequest longDesc = createRequest();
        longDesc.setExpenseDescription("x".repeat(1001));
        assertEquals("费用说明超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> service.create(longDesc, "k")).getMessage());

        CanteenExpenseUpsertRequest badSupplier = createRequest();
        badSupplier.setSupplierId(0L);
        assertEquals("供应商ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badSupplier, "k")).getMessage());

        CanteenExpenseUpsertRequest negativeQuantity = createRequest();
        negativeQuantity.setQuantity(new BigDecimal("-0.1"));
        assertEquals("数量不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeQuantity, "k")).getMessage());

        CanteenExpenseUpsertRequest negativeUnitPrice = createRequest();
        negativeUnitPrice.setUnitPrice(new BigDecimal("-0.01"));
        assertEquals("单价不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeUnitPrice, "k")).getMessage());

        CanteenExpenseUpsertRequest nullAmount = createRequest();
        nullAmount.setExpenseAmount(null);
        assertEquals("费用金额不能为空", assertThrows(ServiceException.class,
                () -> service.create(nullAmount, "k")).getMessage());

        CanteenExpenseUpsertRequest zeroAmount = createRequest();
        zeroAmount.setExpenseAmount(BigDecimal.ZERO);
        assertEquals("费用金额必须大于 0", assertThrows(ServiceException.class,
                () -> service.create(zeroAmount, "k")).getMessage());

        CanteenExpenseUpsertRequest negativeAmount = createRequest();
        negativeAmount.setExpenseAmount(new BigDecimal("-5"));
        assertEquals("费用金额必须大于 0", assertThrows(ServiceException.class,
                () -> service.create(negativeAmount, "k")).getMessage());

        CanteenExpenseUpsertRequest roundedZeroAmount = createRequest();
        roundedZeroAmount.setExpenseAmount(new BigDecimal("0.004"));
        assertEquals("费用金额必须大于 0", assertThrows(ServiceException.class,
                () -> service.create(roundedZeroAmount, "k")).getMessage());

        CanteenExpenseUpsertRequest noCurrency = createRequest();
        noCurrency.setCurrencyCode("  ");
        assertEquals("币种不能为空", assertThrows(ServiceException.class,
                () -> service.create(noCurrency, "k")).getMessage());

        CanteenExpenseUpsertRequest longCurrency = createRequest();
        longCurrency.setCurrencyCode("123456789");
        assertEquals("币种超长，最多 8 字符", assertThrows(ServiceException.class,
                () -> service.create(longCurrency, "k")).getMessage());

        CanteenExpenseUpsertRequest longRemark = createRequest();
        longRemark.setRemark("x".repeat(1001));
        assertEquals("备注超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> service.create(longRemark, "k")).getMessage());

        CanteenExpenseUpsertRequest longReason = createRequest();
        longReason.setReason("x".repeat(1001));
        assertEquals("原因超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> service.create(longReason, "k")).getMessage());

        verify(expenseMapper, never()).insert(any(CanteenExpense.class));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
    }

    @Test
    void create_guardsCompanyCanteenAndReplay() {
        CanteenExpenseUpsertRequest request = createRequest();

        when(canteenMapper.selectById(3001L)).thenReturn(null);
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(request, "k")).getMessage());
        when(canteenMapper.selectById(3001L)).thenReturn(canteen(3001L, 2L));
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(request, "k")).getMessage());
        when(canteenMapper.selectById(3001L)).thenReturn(canteen(3001L, 1L));
        verify(expenseMapper, never()).insert(any(CanteenExpense.class));

        clearInvocations(canteenMapper, expenseMapper, businessHistoryService, auditTrail,
                idempotencyGuard, numberGenerator);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        assertEquals("1001", service.create(request, "k2"));
        verify(canteenMapper, never()).selectById(any());
        verify(expenseMapper, never()).insert(any(CanteenExpense.class));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(expenseMapper.insert(any(CanteenExpense.class)))
                .thenThrow(new org.springframework.dao.DuplicateKeyException("dup"));
        assertEquals("费用编号已存在，请刷新后重试", assertThrows(ServiceException.class,
                () -> service.create(request, "k2")).getMessage());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void update_editsDraftOnlyAndKeepsExpenseNoImmutable() {
        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "PENDING", null));
        CanteenExpenseUpsertRequest request = createRequest();
        request.setExpenseType("cleaning");
        request.setExpenseDescription("更新说明");
        request.setExpenseAmount(new BigDecimal("88.88"));
        request.setCurrencyCode("usd");
        request.setReason(" 调整金额 ");

        service.update(1001L, request, "k");

        ArgumentCaptor<LambdaUpdateWrapper> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(expenseMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper wrapper = captor.getValue();
        String sqlSet = wrapper.getSqlSet();
        wrapper.getTargetSql();
        assertTrue(sqlSet.contains("canteen_id"));
        assertTrue(sqlSet.contains("expense_type"));
        assertTrue(sqlSet.contains("expense_date"));
        assertTrue(sqlSet.contains("expense_description"));
        assertTrue(sqlSet.contains("supplier_id"));
        assertTrue(sqlSet.contains("quantity"));
        assertTrue(sqlSet.contains("unit_price"));
        assertTrue(sqlSet.contains("expense_amount"));
        assertTrue(sqlSet.contains("currency_code"));
        assertTrue(sqlSet.contains("remark"));
        assertTrue(sqlSet.contains("updated_at"));
        assertFalse(sqlSet.contains("expense_no"));
        assertFalse(sqlSet.contains("status"));
        assertFalse(sqlSet.contains("confirmed_by"));
        assertFalse(sqlSet.contains("gad10_collect_status"));
        assertTrue(hasParam(wrapper, "CLEANING"));
        assertTrue(hasParam(wrapper, "更新说明"));
        assertTrue(hasDecimalParam(wrapper, "88.88"));
        assertTrue(hasParam(wrapper, "USD"));
        assertTrue(hasParam(wrapper, "DRAFT"));
        assertTrue(hasParam(wrapper, 1L));
        assertTrue(hasParam(wrapper, 1001L));

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(1001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_UPDATE), beforeCaptor.capture(), afterCaptor.capture(),
                eq("调整金额"), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"expenseAmount\":\"1200.00\""));
        assertTrue(beforeCaptor.getValue().contains("\"expenseType\":\"UTILITY\""));
        assertTrue(afterCaptor.getValue().contains("\"expenseAmount\":\"88.88\""));
        assertTrue(afterCaptor.getValue().contains("\"expenseType\":\"CLEANING\""));
        assertTrue(afterCaptor.getValue().contains("\"expenseNo\":\"GAD-CEX000001\""));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(CanteenFinanceConstants.ACTION_UPDATE), eq(operator), eq("调整金额"));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));
    }

    @Test
    void update_guardsStatusCanteenReplayAndCasConflict() {
        CanteenExpenseUpsertRequest request = createRequest();
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.update(1001L, null, "k")).getMessage());
        assertEquals("费用ID不能为空", assertThrows(ServiceException.class,
                () -> service.update(null, request, "k")).getMessage());

        CanteenExpenseUpsertRequest manual = createRequest();
        manual.setExpenseNo("GAD-CEX999999");
        assertEquals("费用编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.update(1001L, manual, "k")).getMessage());

        when(expenseMapper.selectById(1001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(1001L, request, "k")).getMessage());
        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 2L, "DRAFT", "PENDING", null));
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(1001L, request, "k")).getMessage());

        when(expenseMapper.selectById(1001L))
                .thenReturn(expense(1001L, 1L, "CONFIRMED", "PENDING", 7L));
        assertEquals("仅草稿(DRAFT)状态的费用可修改，当前状态：CONFIRMED",
                assertThrows(ServiceException.class, () -> service.update(1001L, request, "k")).getMessage());
        when(expenseMapper.selectById(1001L))
                .thenReturn(expense(1001L, 1L, "CANCELLED", "PENDING", null));
        assertEquals("仅草稿(DRAFT)状态的费用可修改，当前状态：CANCELLED",
                assertThrows(ServiceException.class, () -> service.update(1001L, request, "k")).getMessage());
        verify(expenseMapper, never()).update(any(), any());

        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "PENDING", null));
        when(canteenMapper.selectById(3001L)).thenReturn(canteen(3001L, 2L));
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(1001L, request, "k")).getMessage());
        when(canteenMapper.selectById(3001L)).thenReturn(canteen(3001L, 1L));

        clearInvocations(expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        service.update(1001L, request, "k2");
        verify(expenseMapper, never()).update(any(), any());
        verify(expenseMapper, never()).selectById(any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.update(1001L, request, "k2"));
        assertTrue(conflict.getMessage().contains("餐厅日常费用已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void confirm_transitsDraftToConfirmedWithSeparateConfirmer() {
        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "PENDING", null));

        service.confirm(1L, 1001L, null, "k");

        ArgumentCaptor<LambdaUpdateWrapper> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(expenseMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper wrapper = captor.getValue();
        String sqlSet = wrapper.getSqlSet();
        wrapper.getTargetSql();
        assertTrue(sqlSet.contains("status"));
        assertTrue(sqlSet.contains("confirmed_by"));
        assertTrue(sqlSet.contains("confirmed_at"));
        assertTrue(sqlSet.contains("updated_at"));
        assertTrue(hasParam(wrapper, "CONFIRMED"));
        assertTrue(hasParam(wrapper, 2L));
        assertTrue(hasParam(wrapper, "DRAFT"));
        assertTrue(hasParam(wrapper, 1001L));

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(1001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_CONFIRM), beforeCaptor.capture(), afterCaptor.capture(),
                eq(CanteenFinanceConstants.DEFAULT_EXPENSE_CONFIRM_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"status\":\"DRAFT\""));
        assertTrue(beforeCaptor.getValue().contains("\"confirmedBy\":null"));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"status\":\"CONFIRMED\""));
        assertTrue(after.contains("\"confirmedBy\":\"2\""));
        assertTrue(after.contains("\"confirmedAt\":\"20"));

        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CONFIRMED"),
                eq(CanteenFinanceConstants.ACTION_CONFIRM), eq(operator),
                eq(CanteenFinanceConstants.DEFAULT_EXPENSE_CONFIRM_REASON));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));
    }

    @Test
    void confirm_guardsCreatorSeparationStatusCompanyAndCasConflict() {
        CanteenExpenseActionRequest request = actionRequest("确认费用");

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.confirm(null, 1001L, null, "k")).getMessage());
        CanteenExpenseActionRequest otherCompany = actionRequest("确认费用");
        otherCompany.setCompanyId(2L);
        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, otherCompany, "k")).getMessage());
        assertEquals("费用ID不能为空", assertThrows(ServiceException.class,
                () -> service.confirm(1L, null, request, "k")).getMessage());
        assertEquals("原因超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, actionRequest("x".repeat(1001)), "k")).getMessage());

        when(expenseMapper.selectById(1001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, request, "k")).getMessage());
        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 2L, "DRAFT", "PENDING", null));
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, request, "k")).getMessage());

        when(expenseMapper.selectById(1001L))
                .thenReturn(expense(1001L, 1L, "CONFIRMED", "PENDING", 7L));
        assertEquals("仅草稿(DRAFT)状态的费用可确认，当前状态：CONFIRMED",
                assertThrows(ServiceException.class,
                        () -> service.confirm(1L, 1001L, request, "k")).getMessage());

        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "PENDING", null));
        CanteenExpense own = expense(1001L, 1L, "DRAFT", "PENDING", null);
        own.setCreatedBy(2L);
        when(expenseMapper.selectById(1001L)).thenReturn(own);
        assertEquals("确认人不能与费用创建人相同", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, request, "k")).getMessage());
        verify(expenseMapper, never()).update(any(), any());

        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "PENDING", null));
        clearInvocations(expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        service.confirm(1L, 1001L, request, "k2");
        verify(expenseMapper, never()).update(any(), any());
        verify(expenseMapper, never()).selectById(any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.confirm(1L, 1001L, request, "k2"));
        assertTrue(conflict.getMessage().contains("餐厅日常费用已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void cancel_cancelsDraftAndConfirmedAndKeepsCollectLink() {
        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "PENDING", null));
        service.cancel(1L, 1001L, actionRequest(" 重复登记 "), "k");

        ArgumentCaptor<LambdaUpdateWrapper> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(expenseMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper wrapper = captor.getValue();
        String sqlSet = wrapper.getSqlSet();
        wrapper.getTargetSql();
        assertTrue(sqlSet.contains("status"));
        assertTrue(sqlSet.contains("updated_at"));
        assertFalse(sqlSet.contains("expense_amount"));
        assertFalse(sqlSet.contains("gad10_expense_id"));
        assertFalse(sqlSet.contains("gad10_synced_at"));
        assertTrue(hasParam(wrapper, "CANCELLED"));
        assertTrue(hasParam(wrapper, "DRAFT"));
        assertTrue(hasParam(wrapper, "PENDING"));
        assertTrue(hasParam(wrapper, "FAILED"));

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(1001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_CANCEL), beforeCaptor.capture(), afterCaptor.capture(),
                eq("重复登记"), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"status\":\"DRAFT\""));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"CANCELLED\""));
        assertTrue(afterCaptor.getValue().contains("\"expenseAmount\":\"1200.00\""));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CANCELLED"),
                eq(CanteenFinanceConstants.ACTION_CANCEL), eq(operator), eq("重复登记"));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE), eq("k"), anyString(),
                eq(1001L), eq(1L), eq(2L));

        clearInvocations(expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(expenseMapper.selectById(1001L))
                .thenReturn(expense(1001L, 1L, "CONFIRMED", "FAILED", 7L));
        service.cancel(1L, 1001L, actionRequest("预算取消"), "k2");
        ArgumentCaptor<LambdaUpdateWrapper> confirmedCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(expenseMapper).update(isNull(), confirmedCaptor.capture());
        confirmedCaptor.getValue().getTargetSql();
        assertTrue(hasParam(confirmedCaptor.getValue(), "CONFIRMED"));
        assertTrue(hasParam(confirmedCaptor.getValue(), "FAILED"));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(1001L),
                eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("CANCELLED"),
                eq(CanteenFinanceConstants.ACTION_CANCEL), eq(operator), eq("预算取消"));
    }

    @Test
    void cancel_guardsCollectedReversedCancelledAndReason() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.cancel(null, 1001L, null, "k")).getMessage());
        CanteenExpenseActionRequest mismatch = actionRequest("取消");
        mismatch.setCompanyId(2L);
        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, mismatch, "k")).getMessage());
        assertEquals("费用ID不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, null, actionRequest("取消"), "k")).getMessage());
        assertEquals("作废原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, null, "k")).getMessage());
        assertEquals("作废原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, actionRequest("  "), "k")).getMessage());
        assertEquals("作废原因超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, actionRequest("x".repeat(1001)), "k")).getMessage());

        CanteenExpenseActionRequest request = actionRequest("取消");
        when(expenseMapper.selectById(1001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, request, "k")).getMessage());
        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 2L, "DRAFT", "PENDING", null));
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, request, "k")).getMessage());

        when(expenseMapper.selectById(1001L))
                .thenReturn(expense(1001L, 1L, "CANCELLED", "PENDING", null));
        assertEquals("费用已作废(CANCELLED)，不允许重复作废", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, request, "k")).getMessage());

        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "OTHER", "PENDING", null));
        assertEquals("当前费用状态不允许作废：OTHER", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, request, "k")).getMessage());

        when(expenseMapper.selectById(1001L))
                .thenReturn(expense(1001L, 1L, "CONFIRMED", "SYNCED", 7L));
        assertEquals("费用已归集(GAD-10 SYNCED)，请先冲销归集后再作废",
                assertThrows(ServiceException.class,
                        () -> service.cancel(1L, 1001L, request, "k")).getMessage());

        when(expenseMapper.selectById(1001L))
                .thenReturn(expense(1001L, 1L, "CONFIRMED", "REVERSED", 7L));
        assertEquals("费用归集已冲销(GAD-10 REVERSED)，不允许作废",
                assertThrows(ServiceException.class,
                        () -> service.cancel(1L, 1001L, request, "k")).getMessage());

        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "OTHER", null));
        assertEquals("当前费用归集状态不允许作废：OTHER", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, request, "k")).getMessage());

        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
    }

    @Test
    void cancel_guardsReplayAndCasConflict() {
        CanteenExpenseActionRequest request = actionRequest("取消");
        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "PENDING", null));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1001L);
        service.cancel(1L, 1001L, request, "k2");
        verify(expenseMapper, never()).update(any(), any());
        verify(expenseMapper, never()).selectById(any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 1001L, request, "k2"));
        assertTrue(conflict.getMessage().contains("餐厅日常费用已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void page_filtersAndMapsVoWithValidation() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenExpenseQuery())).getMessage());

        CanteenExpenseQuery badCanteen = new CanteenExpenseQuery();
        badCanteen.setCompanyId(1L);
        badCanteen.setCanteenId(0L);
        assertEquals("餐厅ID格式不正确", assertThrows(ServiceException.class,
                () -> service.page(badCanteen)).getMessage());

        CanteenExpenseQuery badType = new CanteenExpenseQuery();
        badType.setCompanyId(1L);
        badType.setExpenseType("BAD");
        assertEquals("费用类型不正确：BAD", assertThrows(ServiceException.class,
                () -> service.page(badType)).getMessage());

        CanteenExpenseQuery badStatus = new CanteenExpenseQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("BAD");
        assertEquals("费用状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.page(badStatus)).getMessage());

        CanteenExpenseQuery badCollect = new CanteenExpenseQuery();
        badCollect.setCompanyId(1L);
        badCollect.setGad10CollectStatus("BAD");
        assertEquals("归集状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.page(badCollect)).getMessage());

        CanteenExpenseQuery badRange = new CanteenExpenseQuery();
        badRange.setCompanyId(1L);
        badRange.setExpenseDateFrom(LocalDate.of(2026, 6, 30));
        badRange.setExpenseDateTo(LocalDate.of(2026, 6, 1));
        assertEquals("费用日期结束不能早于开始日期", assertThrows(ServiceException.class,
                () -> service.page(badRange)).getMessage());

        CanteenExpenseQuery query = new CanteenExpenseQuery();
        query.setCompanyId(1L);
        query.setCanteenId(3001L);
        query.setExpenseType("utility");
        query.setStatus("confirmed");
        query.setGad10CollectStatus("synced");
        query.setExpenseDateFrom(LocalDate.of(2026, 6, 1));
        query.setExpenseDateTo(LocalDate.of(2026, 6, 30));
        query.setKeyword(" 电费 ");
        query.setPageNum(0L);
        query.setPageSize(999L);
        Page<CanteenExpense> page = new Page<>(1, 200, 1);
        page.setRecords(List.of(expense(1001L, 1L, "CONFIRMED", "SYNCED", 7L)));
        when(expenseMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        CanteenExpenseVO vo = result.getRecords().get(0);
        assertEquals("1001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-CEX000001", vo.getExpenseNo());
        assertEquals("3001", vo.getCanteenId());
        assertEquals("UTILITY", vo.getExpenseType());
        assertEquals("2026-06-15", vo.getExpenseDate());
        assertEquals("6月电费", vo.getExpenseDescription());
        assertEquals("5001", vo.getSupplierId());
        assertEquals("2.0000", vo.getQuantity());
        assertEquals("10.0000", vo.getUnitPrice());
        assertEquals("1200.00", vo.getExpenseAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertEquals("CONFIRMED", vo.getStatus());
        assertEquals("7", vo.getConfirmedBy());
        assertEquals("2026-06-16 10:00:00", vo.getConfirmedAt());
        assertEquals("SYNCED", vo.getGad10CollectStatus());
        assertEquals("7001", vo.getGad10ExpenseId());
        assertEquals("2026-06-16 11:00:00", vo.getGad10SyncedAt());
        assertEquals("备注", vo.getRemark());
        assertEquals("7", vo.getCreatedBy());
        assertEquals("2026-06-15 09:00:00", vo.getCreatedAt());
        assertEquals("2026-06-16 11:00:00", vo.getUpdatedAt());
        verify(expenseMapper).selectPage(any(), any());

        when(expenseMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());
    }

    @Test
    void detail_enforcesCompanyAndFormatsVo() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 1001L)).getMessage());
        assertEquals("费用ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        when(expenseMapper.selectById(1001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 1001L)).getMessage());
        when(expenseMapper.selectById(1001L))
                .thenReturn(expense(1001L, 2L, "DRAFT", "PENDING", null));
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 1001L)).getMessage());

        when(expenseMapper.selectById(1001L)).thenReturn(expense(1001L, 1L, "DRAFT", "PENDING", null));
        CanteenExpenseVO vo = service.detail(1L, 1001L);
        assertEquals("1001", vo.getId());
        assertEquals("GAD-CEX000001", vo.getExpenseNo());
        assertEquals("1200.00", vo.getExpenseAmount());
        assertEquals("DRAFT", vo.getStatus());
        assertEquals("PENDING", vo.getGad10CollectStatus());
        assertNull(vo.getConfirmedBy());
        assertNull(vo.getConfirmedAt());
        assertNull(vo.getGad10ExpenseId());
        assertEquals("2026-06-15", vo.getExpenseDate());
        verify(expenseMapper, never()).insert(any(CanteenExpense.class));
        verify(expenseMapper, never()).update(any(), any());
        verify(expenseMapper, never()).delete(any());
    }
}
