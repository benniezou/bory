package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseLineMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseMapper;
import com.bory.gad.meeting.minutes.service.impl.MeetingExpenseTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 会议费用登记写事务守卫：新建 DRAFT + PENDING 归集状态 + 明细落库（行清零重挂 expense_id）+ 审计 + 幂等键同事务；
 * 唯一键冲突翻译；编辑/明细替换 CAS 形状（id + company_id + registration_status + gad10_collect_status IN (PENDING, FAILED)）
 * 与明细整单删除重插；提交/确认/驳回/取消 CAS、审计原因截断、0 行 → 409 不写审计/幂等。
 */
class MeetingExpenseTxGuardTest extends MinutesGuardTestBase {

    private static final String BIZ = MeetingMinutesConstants.BIZ_EXPENSE;

    private MeetingExpenseMapper expenseMapper;

    private MeetingExpenseLineMapper lineMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingExpenseTxService txService;

    @BeforeEach
    void setUp() {
        expenseMapper = mock(MeetingExpenseMapper.class);
        lineMapper = mock(MeetingExpenseLineMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingExpenseTxService(expenseMapper, lineMapper, auditTrail, idempotencyGuard);
        when(expenseMapper.insert(any(MeetingExpense.class))).thenAnswer(invocation -> {
            invocation.<MeetingExpense>getArgument(0).setId(100L);
            return 1;
        });
        when(lineMapper.insert(any(MeetingExpenseLine.class))).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.delete(any())).thenReturn(1);
    }

    private MeetingExpense newExpense(String description) {
        MeetingExpense entity = new MeetingExpense();
        entity.setCompanyId(1L);
        entity.setExpenseNo("GAD-ME000001");
        entity.setMeetingId(10L);
        entity.setExpenseType("VENUE");
        entity.setExpenseDate(LocalDate.of(2026, 12, 18));
        entity.setExpenseDescription(description);
        entity.setSupplierId(50L);
        entity.setQuantity(new BigDecimal("2"));
        entity.setUnitPrice(new BigDecimal("1000.50"));
        entity.setAmount(new BigDecimal("2001.00"));
        entity.setTaxAmount(new BigDecimal("120.06"));
        entity.setCurrencyCode("CNY");
        entity.setExchangeRate(new BigDecimal("1"));
        entity.setBaseCurrencyAmount(new BigDecimal("2001.00"));
        entity.setCostCenterId(60L);
        entity.setExpenseCategoryId(70L);
        entity.setRemark("含茶歇布置");
        entity.setRegisteredBy(2L);
        return entity;
    }

    private MeetingExpense current(String status, String collectStatus) {
        MeetingExpense entity = newExpense("场地租赁");
        entity.setId(100L);
        entity.setRegistrationStatus(status);
        entity.setGad10CollectStatus(collectStatus);
        entity.setRegisteredBy(5L);
        return entity;
    }

    private MeetingExpense patch() {
        MeetingExpense patch = newExpense("场地租赁（调整）");
        patch.setAmount(new BigDecimal("3000.00"));
        patch.setCurrencyCode("USD");
        return patch;
    }

    private MeetingExpenseLine line(int lineNo, Long id) {
        MeetingExpenseLine line = new MeetingExpenseLine();
        line.setId(id);
        line.setLineNo(lineNo);
        line.setExpenseItem("场地费");
        line.setAmount(new BigDecimal("2001.00"));
        line.setCurrencyCode("CNY");
        return line;
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingExpense> captureUpdate() {
        ArgumentCaptor<Wrapper<MeetingExpense>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(expenseMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingExpense>) captor.getValue();
    }

    private static boolean paramsContain(LambdaUpdateWrapper<MeetingExpense> wrapper, Object expected) {
        Collection<Object> values = wrapper.getParamNameValuePairs().values();
        return values.stream().anyMatch(value -> expected.equals(value));
    }

    private static boolean hasCollectInClause(LambdaUpdateWrapper<MeetingExpense> wrapper) {
        String targetSql = wrapper.getTargetSql();
        return targetSql.contains("gad10_collect_status IN");
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_persistsDraftPendingLinesAuditAndIdempotency() {
        MeetingExpense entity = newExpense("场地租赁");
        MeetingExpenseLine first = line(1, 99L);
        MeetingExpenseLine second = line(2, null);

        Long id = txService.create(entity, Arrays.asList(first, second), operator, "key", "fp");

        assertEquals(100L, id);
        assertEquals(MeetingMinutesConstants.EXPENSE_STATUS_DRAFT, entity.getRegistrationStatus());
        assertEquals(MeetingMinutesConstants.COLLECT_PENDING, entity.getGad10CollectStatus());
        assertNotNull(entity.getRegisteredAt());
        assertNotNull(entity.getCreatedAt());
        assertNotNull(entity.getUpdatedAt());
        assertNull(first.getId());
        assertEquals(100L, first.getExpenseId());
        assertNotNull(first.getCreatedAt());
        assertNull(second.getId());
        assertEquals(100L, second.getExpenseId());
        assertEquals("CNY", first.getCurrencyCode());
        verify(lineMapper, times(2)).insert(any(MeetingExpenseLine.class));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS, null,
                MeetingMinutesConstants.EXPENSE_STATUS_DRAFT, MeetingMinutesConstants.ACTION_CREATE,
                operator, "场地租赁");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void create_usesDefaultReasonWhenDescriptionBlankAndKeepsExplicitRegisteredAt() {
        MeetingExpense entity = newExpense("  ");
        LocalDateTime explicit = LocalDateTime.of(2026, 12, 1, 8, 30);
        entity.setRegisteredAt(explicit);

        txService.create(entity, null, operator, "key", "fp");

        assertEquals(explicit, entity.getRegisteredAt());
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS, null,
                MeetingMinutesConstants.EXPENSE_STATUS_DRAFT, MeetingMinutesConstants.ACTION_CREATE,
                operator, MeetingMinutesConstants.DEFAULT_EXPENSE_CREATE_REASON);
        verify(lineMapper, never()).insert(any(MeetingExpenseLine.class));
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void create_translatesDuplicateExpenseNumberIntoServiceException() {
        when(expenseMapper.insert(any(MeetingExpense.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(newExpense("场地租赁"), List.of(line(1, null)), operator, "key", "fp"));

        assertEquals("费用登记编号已存在", ex.getMessage());
        verify(lineMapper, never()).insert(any(MeetingExpenseLine.class));
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void create_translatesDuplicateExpenseLineNumberIntoServiceException() {
        when(lineMapper.insert(any(MeetingExpenseLine.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(newExpense("场地租赁"), List.of(line(2, null)), operator, "key", "fp"));

        assertEquals("会议费用明细行号重复：2", ex.getMessage());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ 编辑 / 明细替换

    @Test
    void update_writesFieldsWithCollectGuardCasDeletesReinsertsLinesAuditAndIdempotency() {
        MeetingExpense current = current(MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.COLLECT_PENDING);
        MeetingExpenseLine replacement = line(1, 77L);

        txService.update(current, patch(), List.of(replacement), operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpense> wrapper = captureUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("expense_type"));
        assertTrue(setSql.contains("expense_date"));
        assertTrue(setSql.contains("expense_description"));
        assertTrue(setSql.contains("supplier_id"));
        assertTrue(setSql.contains("quantity"));
        assertTrue(setSql.contains("unit_price"));
        assertTrue(setSql.contains("amount"));
        assertTrue(setSql.contains("tax_amount"));
        assertTrue(setSql.contains("currency_code"));
        assertTrue(setSql.contains("exchange_rate"));
        assertTrue(setSql.contains("base_currency_amount"));
        assertTrue(setSql.contains("cost_center_id"));
        assertTrue(setSql.contains("expense_category_id"));
        assertTrue(setSql.contains("remark"));
        assertTrue(setSql.contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("registration_status"));
        assertTrue(whereSql.contains("gad10_collect_status"));
        assertTrue(whereSql.contains("company_id"));
        assertTrue(hasCollectInClause(wrapper));
        assertTrue(paramsContain(wrapper, "DRAFT"));
        assertTrue(paramsContain(wrapper, "PENDING"));
        assertTrue(paramsContain(wrapper, "FAILED"));
        assertTrue(paramsContain(wrapper, "USD"));
        assertTrue(paramsContain(wrapper, new BigDecimal("3000.00")));

        verify(lineMapper).delete(any());
        assertNull(replacement.getId());
        assertEquals(100L, replacement.getExpenseId());
        assertNotNull(replacement.getCreatedAt());
        verify(lineMapper).insert(replacement);
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_DRAFT, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.ACTION_UPDATE, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_UPDATE_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void update_conflictThrows409WithoutTouchingLinesAuditOrIdempotency() {
        when(expenseMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current(MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                                MeetingMinutesConstants.COLLECT_PENDING),
                        patch(), List.of(line(1, null)), operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("GAD会议费用登记已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(MeetingExpenseLine.class));
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void replaceLines_casDeletesReinsertsAuditAndIdempotency() {
        MeetingExpense current = current(MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                MeetingMinutesConstants.COLLECT_FAILED);
        MeetingExpenseLine first = line(1, null);
        MeetingExpenseLine second = line(2, null);

        txService.replaceLines(current, List.of(first, second), operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpense> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("registration_status"));
        assertTrue(whereSql.contains("gad10_collect_status"));
        assertTrue(whereSql.contains("company_id"));
        assertTrue(hasCollectInClause(wrapper));
        assertTrue(paramsContain(wrapper, "REJECTED"));
        assertTrue(paramsContain(wrapper, "PENDING"));
        assertTrue(paramsContain(wrapper, "FAILED"));
        verify(lineMapper).delete(any());
        verify(lineMapper, times(2)).insert(any(MeetingExpenseLine.class));
        assertEquals(100L, first.getExpenseId());
        assertEquals(100L, second.getExpenseId());
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_REJECTED, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                MeetingMinutesConstants.ACTION_LINE, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_LINE_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void replaceLines_conflictThrows409WithoutTouchingLinesAuditOrIdempotency() {
        when(expenseMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.replaceLines(current(MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                                MeetingMinutesConstants.COLLECT_PENDING),
                        List.of(line(1, null)), operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(lineMapper, never()).delete(any());
        verify(lineMapper, never()).insert(any(MeetingExpenseLine.class));
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ 提交 / 确认 / 驳回 / 取消

    @Test
    void submit_writesSubmittedWithCollectGuardCasAuditAndIdempotency() {
        MeetingExpense current = current(MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                MeetingMinutesConstants.COLLECT_FAILED);

        txService.submit(current, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpense> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("registration_status"));
        assertTrue(wrapper.getSqlSet().contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("registration_status"));
        assertTrue(whereSql.contains("gad10_collect_status"));
        assertTrue(hasCollectInClause(wrapper));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.COLLECT_PENDING));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.COLLECT_FAILED));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_REJECTED, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.ACTION_SUBMIT, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_SUBMIT_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void submit_conflictThrows409WithoutAuditOrIdempotency() {
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current(MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                        MeetingMinutesConstants.COLLECT_PENDING), operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void confirm_writesConfirmedFieldsWithCasAuditAndIdempotency() {
        MeetingExpense current = current(MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.COLLECT_PENDING);

        txService.confirm(current, "核对无误", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpense> wrapper = captureUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("registration_status"));
        assertTrue(setSql.contains("confirmed_by"));
        assertTrue(setSql.contains("confirmed_at"));
        assertTrue(setSql.contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("registration_status"));
        assertTrue(whereSql.contains("gad10_collect_status"));
        assertTrue(hasCollectInClause(wrapper));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED));
        assertTrue(paramsContain(wrapper, 2L));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED,
                MeetingMinutesConstants.ACTION_CONFIRM, operator, "核对无误");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void confirm_usesDefaultReasonWhenBlankAndConflictThrows409() {
        txService.confirm(current(MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.COLLECT_PENDING), "  ", operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED,
                MeetingMinutesConstants.ACTION_CONFIRM, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_CONFIRM_REASON);

        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current(MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                        MeetingMinutesConstants.COLLECT_PENDING), null, operator, "key2", "fp2"));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
        verify(idempotencyGuard, never()).record(BIZ, "key2", "fp2", 100L, 1L, 2L);
    }

    @Test
    void reject_writesRejectedWithAuditReasonAndIdempotency() {
        MeetingExpense current = current(MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.COLLECT_FAILED);

        txService.reject(current, "票据不全", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpense> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("registration_status"));
        assertTrue(wrapper.getSqlSet().contains("updated_at"));
        assertTrue(hasCollectInClause(wrapper));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.COLLECT_FAILED));
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                MeetingMinutesConstants.ACTION_REJECT, operator, "票据不全");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }

    @Test
    void reject_and_cancel_conflictThrow409WithoutAuditOrIdempotency() {
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        ServiceException reject = assertThrows(ServiceException.class,
                () -> txService.reject(current(MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                        MeetingMinutesConstants.COLLECT_PENDING), "票据不全", operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, reject.getCode());
        ServiceException cancel = assertThrows(ServiceException.class,
                () -> txService.cancel(current(MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                        MeetingMinutesConstants.COLLECT_PENDING), "重复登记", operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, cancel.getCode());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void cancel_writesCancelledStatusAuditReasonAndTruncatesLongReason() {
        MeetingExpense current = current(MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                MeetingMinutesConstants.COLLECT_PENDING);
        String longReason = "R".repeat(600);

        txService.cancel(current, longReason, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpense> wrapper = captureUpdate();
        assertTrue(wrapper.getSqlSet().contains("registration_status"));
        assertTrue(hasCollectInClause(wrapper));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_CANCELLED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED));
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), reasonCaptor.capture());
        assertEquals(MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(auditTrail).logStatus(1L, BIZ, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.EXPENSE_STATUS_REJECTED, MeetingMinutesConstants.EXPENSE_STATUS_CANCELLED,
                MeetingMinutesConstants.ACTION_CANCEL, operator, reasonCaptor.getValue());
        verify(idempotencyGuard).record(BIZ, "key", "fp", 100L, 1L, 2L);
    }
}
