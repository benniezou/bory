package com.bory.gad.expense.bill;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.base.ExpenseGuardTestBase;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.bill.constants.ExpenseBillConstants;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.domain.ExpenseBillLine;
import com.bory.gad.expense.bill.dto.ExpenseBillActionRequest;
import com.bory.gad.expense.bill.dto.ExpenseBillQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillSourceQuery;
import com.bory.gad.expense.bill.dto.ExpenseBillUpsertRequest;
import com.bory.gad.expense.bill.mapper.ExpenseBillLineMapper;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.bill.service.impl.ExpenseBillServiceImpl;
import com.bory.gad.expense.bill.service.impl.ExpenseBillTxService;
import com.bory.gad.expense.bill.vo.ExpenseBillSourceCheckVO;
import com.bory.gad.expense.bill.vo.ExpenseBillVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * 行政费用单守卫：发号（GAD_EXPENSE）拒绝手工编号、分类快照与同公司/停用校验、金额平衡与币种、
 * 来源幂等（来源键 NULL 安全 + 来源事件）、状态机与审核人分离、驳回/退回意见必填、仅 DRAFT 可编辑、
 * version 乐观锁 CAS 与幂等回放。
 */
class ExpenseBillGuardTest extends ExpenseGuardTestBase {

    private ExpenseBillMapper billMapper;
    private ExpenseBillLineMapper lineMapper;
    private ExpenseCategoryMapper categoryMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseBillServiceImpl service;

    @BeforeEach
    void setUp() {
        billMapper = mock(ExpenseBillMapper.class);
        lineMapper = mock(ExpenseBillLineMapper.class);
        categoryMapper = mock(ExpenseCategoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        ExpenseBillTxService realTx = new ExpenseBillTxService(billMapper, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new ExpenseBillServiceImpl(realTx, billMapper, lineMapper, categoryMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next("GAD_EXPENSE", null)).thenReturn("GAD-EXP-000001");
        when(billMapper.insert(any(ExpenseBill.class))).thenAnswer(invocation -> {
            ExpenseBill entity = invocation.getArgument(0);
            entity.setId(4001L);
            return 1;
        });
        when(billMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L, "ACTIVE"));
    }

    private static ExpenseCategory category(long id, long companyId, String status) {
        ExpenseCategory category = new ExpenseCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryName("差旅费");
        category.setStatus(status);
        return category;
    }

    private static ExpenseBillUpsertRequest request() {
        ExpenseBillUpsertRequest request = new ExpenseBillUpsertRequest();
        request.setCompanyId(1L);
        request.setExpenseTitle(" 出差费用 ");
        request.setExpenseType("direct");
        request.setSourceDomain("gad");
        request.setSourceBusinessType("meal");
        request.setSourceBusinessId(88L);
        request.setSourceLineId(9L);
        request.setSourceEventId("EVT-1");
        request.setExpenseCategoryId(10L);
        request.setExpenseDate(LocalDate.of(2026, 1, 15));
        request.setCurrencyCode("cny");
        request.setExchangeRate(new BigDecimal("1"));
        request.setNetAmount(new BigDecimal("100"));
        request.setTaxAmount(new BigDecimal("6"));
        request.setGrossAmount(new BigDecimal("106"));
        return request;
    }

    private static ExpenseBill bill(long id, long companyId, String status, long createdBy) {
        ExpenseBill bill = new ExpenseBill();
        bill.setId(id);
        bill.setCompanyId(companyId);
        bill.setExpenseNo("GAD-EXP-000001");
        bill.setExpenseTitle("出差费用");
        bill.setExpenseType("DIRECT");
        bill.setSourceDomain("GAD");
        bill.setSourceBusinessType("MEAL");
        bill.setSourceBusinessId(88L);
        bill.setSourceLineId(9L);
        bill.setSourceEventId("EVT-1");
        bill.setExpenseCategoryId(10L);
        bill.setExpenseCategorySnapshot("差旅费");
        bill.setExpenseDate(LocalDate.of(2026, 1, 15));
        bill.setCurrencyCode("CNY");
        bill.setNetAmount(new BigDecimal("100"));
        bill.setTaxAmount(new BigDecimal("6"));
        bill.setGrossAmount(new BigDecimal("106"));
        bill.setExpenseStatus(status);
        bill.setFinanceStatus("NOT_SENT");
        bill.setVersion(0);
        bill.setCreatedBy(createdBy);
        return bill;
    }

    private static ExpenseBillLine line(long id, long expenseId, int lineNo, String net, String tax,
                                        String gross) {
        ExpenseBillLine line = new ExpenseBillLine();
        line.setId(id);
        line.setExpenseId(expenseId);
        line.setLineNo(lineNo);
        line.setLineDescription("明细行");
        line.setExpenseCategoryId(10L);
        line.setNetAmount(new BigDecimal(net));
        line.setTaxAmount(new BigDecimal(tax));
        line.setGrossAmount(new BigDecimal(gross));
        return line;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_generatesNumberAndSnapshotsCategory() {
        String id = service.create(request(), "k");
        assertEquals("4001", id);
        verify(numberGenerator).next("GAD_EXPENSE", null);
        ArgumentCaptor<ExpenseBill> captor = ArgumentCaptor.forClass(ExpenseBill.class);
        verify(billMapper).insert(captor.capture());
        ExpenseBill saved = captor.getValue();
        assertEquals("GAD-EXP-000001", saved.getExpenseNo());
        assertEquals("DIRECT", saved.getExpenseType());
        assertEquals("GAD", saved.getSourceDomain());
        assertEquals("MEAL", saved.getSourceBusinessType());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("DRAFT", saved.getExpenseStatus());
        assertEquals("NOT_SENT", saved.getFinanceStatus());
        assertEquals("差旅费", saved.getExpenseCategorySnapshot());
        assertEquals(0, saved.getVersion());
        assertEquals(0, new BigDecimal("100").compareTo(saved.getNetAmount()));
        assertEquals(0, new BigDecimal("106").compareTo(saved.getGrossAmount()));
        assertEquals(2L, saved.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("CREATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE"), eq("k"), anyString(), eq(4001L), eq(1L),
                eq(2L));
    }

    @Test
    void create_rejectsManualExpenseNo() {
        ExpenseBillUpsertRequest request = request();
        request.setExpenseNo("GAD-EXP-999999");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("费用单号由系统生成，不允许手工指定"));
        verifyNoInteractions(numberGenerator);
        verify(billMapper, never()).insert(any(ExpenseBill.class));
    }

    @Test
    void create_rejectsMissingOrCrossCompanyCategory() {
        when(categoryMapper.selectById(11L)).thenReturn(null);
        when(categoryMapper.selectById(12L)).thenReturn(category(12L, 2L, "ACTIVE"));
        ExpenseBillUpsertRequest missing = request();
        missing.setExpenseCategoryId(11L);
        ServiceException ex1 = assertThrows(ServiceException.class,
                () -> service.create(missing, "k"));
        assertTrue(ex1.getMessage().contains("费用分类不存在或无权访问"));
        ExpenseBillUpsertRequest cross = request();
        cross.setExpenseCategoryId(12L);
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.create(cross, "k"));
        assertTrue(ex2.getMessage().contains("费用分类不存在或无权访问"));
    }

    @Test
    void create_rejectsInactiveCategory() {
        when(categoryMapper.selectById(10L)).thenReturn(category(10L, 1L, "INACTIVE"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("费用分类已停用，不允许使用"));
    }

    @Test
    void create_rejectsUnbalancedAmounts() {
        ExpenseBillUpsertRequest request = request();
        request.setGrossAmount(new BigDecimal("107"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("费用单含税金额必须等于不含税金额与税额之和"));
        verifyNoInteractions(numberGenerator);
    }

    @Test
    void create_rejectsNegativeAmount() {
        ExpenseBillUpsertRequest request = request();
        request.setNetAmount(new BigDecimal("-1"));
        request.setGrossAmount(new BigDecimal("5"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("不含税金额不能为负数"));
    }

    @Test
    void create_rejectsAmountWithTooManyScaleDigits() {
        ExpenseBillUpsertRequest request = request();
        request.setNetAmount(new BigDecimal("1.1234567"));
        request.setGrossAmount(new BigDecimal("1.1234567"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("不含税金额小数位超长，最多 6 位"));
    }

    @Test
    void create_rejectsInvalidExchangeRate() {
        ExpenseBillUpsertRequest request = request();
        request.setExchangeRate(BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("汇率必须大于 0"));
    }

    @Test
    void create_rejectsInvalidCurrency() {
        ExpenseBillUpsertRequest request = request();
        request.setCurrencyCode("RMB1");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("币种必须为 3 位大写字母代码"));
    }

    @Test
    void create_rejectsInvalidExpenseType() {
        ExpenseBillUpsertRequest request = request();
        request.setExpenseType("BAD");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("费用类型不正确：BAD"));
    }

    @Test
    void create_rejectsMissingSourceDomainOrExpenseDate() {
        ExpenseBillUpsertRequest noDomain = request();
        noDomain.setSourceDomain(" ");
        ServiceException ex1 = assertThrows(ServiceException.class,
                () -> service.create(noDomain, "k"));
        assertTrue(ex1.getMessage().contains("来源域不能为空"));
        ExpenseBillUpsertRequest noDate = request();
        noDate.setExpenseDate(null);
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.create(noDate, "k"));
        assertTrue(ex2.getMessage().contains("费用日期不能为空"));
    }

    @Test
    void create_rejectsDuplicateSourceKey() {
        when(billMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("来源业务已登记费用单，禁止重复登记"));
        verify(billMapper, never()).insert(any(ExpenseBill.class));
    }

    @Test
    void create_rejectsDuplicateSourceEvent() {
        when(billMapper.selectCount(any())).thenReturn(0L, 1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("来源事件已登记费用单，禁止重复登记"));
        verify(billMapper, never()).insert(any(ExpenseBill.class));
    }

    @Test
    void create_translatesDuplicateKeyRace() {
        when(billMapper.insert(any(ExpenseBill.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("费用单号已存在"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(),
                any());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(4001L);
        assertEquals("4001", service.create(request(), "k"));
        verifyNoInteractions(numberGenerator);
        verify(billMapper, never()).insert(any(ExpenseBill.class));
    }

    @Test
    void createFromSource_requiresSourceBusinessId() {
        ExpenseBillUpsertRequest request = request();
        request.setSourceBusinessId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.createFromSource(request, "k"));
        assertTrue(ex.getMessage().contains("来源归集创建必须提供来源业务ID"));
    }

    @Test
    void createFromSource_okAndUsesSourceAction() {
        String id = service.createFromSource(request(), "k");
        assertEquals("4001", id);
        verify(numberGenerator).next("GAD_EXPENSE", null);
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("CREATE_SOURCE"),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE"), eq("k"), anyString(), eq(4001L), eq(1L),
                eq(2L));
    }

    @Test
    void createFromSource_nullSourceLineId_isNullSafe() {
        ExpenseBillUpsertRequest request = request();
        request.setSourceLineId(null);
        request.setSourceEventId(null);
        assertEquals("4001", service.createFromSource(request, "k"));
        verify(billMapper).selectCount(any());
        ArgumentCaptor<ExpenseBill> captor = ArgumentCaptor.forClass(ExpenseBill.class);
        verify(billMapper).insert(captor.capture());
        assertNull(captor.getValue().getSourceLineId());
    }

    @Test
    void createFromSource_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(4001L);
        assertEquals("4001", service.createFromSource(request(), "k"));
        verifyNoInteractions(numberGenerator);
    }

    // ------------------------------------------------------------ 来源幂等能力

    @Test
    void checkSource_detectsBothSourceKeyAndEventDuplicates() {
        when(billMapper.selectCount(any())).thenReturn(1L, 1L);
        ExpenseBillSourceQuery query = new ExpenseBillSourceQuery();
        query.setCompanyId(1L);
        query.setSourceDomain("gad");
        query.setSourceBusinessType("meal");
        query.setSourceBusinessId(88L);
        query.setSourceEventId("EVT-1");
        ExpenseBillSourceCheckVO vo = service.checkSource(query);
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD", vo.getSourceDomain());
        assertEquals("MEAL", vo.getSourceBusinessType());
        assertEquals("88", vo.getSourceBusinessId());
        assertTrue(vo.getSourceKeyDuplicate());
        assertTrue(vo.getSourceEventDuplicate());
        assertTrue(vo.getDuplicate());
    }

    @Test
    void checkSource_eventOnlyDuplicate() {
        when(billMapper.selectCount(any())).thenReturn(1L);
        ExpenseBillSourceQuery query = new ExpenseBillSourceQuery();
        query.setCompanyId(1L);
        query.setSourceEventId("EVT-1");
        ExpenseBillSourceCheckVO vo = service.checkSource(query);
        assertFalse(vo.getSourceKeyDuplicate());
        assertTrue(vo.getSourceEventDuplicate());
        assertTrue(vo.getDuplicate());
    }

    @Test
    void checkSource_noDuplicates() {
        ExpenseBillSourceQuery query = new ExpenseBillSourceQuery();
        query.setCompanyId(1L);
        query.setSourceDomain("gad");
        query.setSourceBusinessType("meal");
        query.setSourceBusinessId(88L);
        ExpenseBillSourceCheckVO vo = service.checkSource(query);
        assertFalse(vo.getSourceKeyDuplicate());
        assertFalse(vo.getSourceEventDuplicate());
        assertFalse(vo.getDuplicate());
    }

    @Test
    void checkSource_requiresDomainAndTypeOrEvent() {
        ExpenseBillSourceQuery query = new ExpenseBillSourceQuery();
        query.setCompanyId(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.checkSource(query));
        assertTrue(ex.getMessage().contains("来源校验条件不完整"));
    }

    @Test
    void findExpenseIdBySource_returnsFirstIdOrdered() {
        when(billMapper.selectList(any())).thenReturn(List.of(bill(4002L, 1L, "DRAFT", 7L),
                bill(4003L, 1L, "DRAFT", 7L)));
        assertEquals(4002L, service.findExpenseIdBySource(1L, "gad", "meal", null, null));
    }

    @Test
    void findExpenseIdBySourceEvent_returnsFirstIdOrNull() {
        when(billMapper.selectList(any())).thenReturn(List.of(bill(4004L, 1L, "SUBMITTED", 7L)));
        assertEquals(4004L, service.findExpenseIdBySourceEvent(1L, "EVT-1"));
        when(billMapper.selectList(any())).thenReturn(List.of());
        assertNull(service.findExpenseIdBySourceEvent(1L, "EVT-2"));
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNonDraftBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(4001L, request(), "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用单允许修改，当前状态：SUBMITTED"));
        verify(billMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsLineTotalsMismatch() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", 7L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(5001L, 4001L, 1, "50", "3", "53")));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(4001L, request(), "k"));
        assertTrue(ex.getMessage().contains("费用单金额与明细合计不一致，请先调整明细金额"));
        verify(billMapper, never()).update(isNull(), any());
    }

    @Test
    void update_draftBill_okAndRecordsAudit() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", 7L));
        ExpenseBillUpsertRequest request = request();
        request.setExpenseTitle("出差费用-改");
        service.update(4001L, request, "k");
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"), eq("UPDATE"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE"), eq("k"), anyString(), eq(4001L), eq(1L),
                eq(2L));
    }

    @Test
    void update_casConflictThrows() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", 7L));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(4001L, request(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    // ------------------------------------------------------------ 提交/审核/驳回/退回

    @Test
    void submit_rejectsNonDraftBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅草稿(DRAFT)状态的费用单允许提交，当前状态：CONFIRMED"));
    }

    @Test
    void submit_rejectsLineTotalsMismatch() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", 7L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(5001L, 4001L, 1, "50", "3", "53")));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("费用单金额与明细合计不一致，不允许提交"));
        verify(billMapper, never()).update(isNull(), any());
    }

    @Test
    void submit_draftWithMatchingLines_ok() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", 7L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(5001L, 4001L, 1, "100", "6", "106")));
        service.submit(1L, 4001L, new ExpenseBillActionRequest(), "k");
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("SUBMITTED"), eq("SUBMIT"),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE"), eq("k"), anyString(), eq(4001L), eq(1L),
                eq(2L));
    }

    @Test
    void submit_casConflictThrows() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", 7L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(5001L, 4001L, 1, "100", "6", "106")));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    @Test
    void approve_rejectsNonSubmittedBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅已提交(SUBMITTED)状态的费用单允许审核确认，当前状态：DRAFT"));
    }

    @Test
    void approve_rejectsCreatorSelfReview() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("审核确认人不得为费用单创建人本人"));
        verify(billMapper, never()).update(isNull(), any());
    }

    @Test
    void approve_submittedByOther_ok() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 7L));
        ExpenseBillActionRequest request = new ExpenseBillActionRequest();
        request.setReviewComment(" 同意 ");
        service.approve(1L, 4001L, request, "k");
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("CONFIRMED"), eq("APPROVE"),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE"), eq("k"), anyString(), eq(4001L), eq(1L),
                eq(2L));
    }

    @Test
    void approve_casConflictThrows() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 7L));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approve(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    @Test
    void reject_requiresReviewComment() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("驳回必须填写审核意见"));
    }

    @Test
    void reject_rejectsCreatorSelfReject() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 2L));
        ExpenseBillActionRequest request = new ExpenseBillActionRequest();
        request.setReviewComment("不行");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reject(1L, 4001L, request, "k"));
        assertTrue(ex.getMessage().contains("驳回人不得为费用单创建人本人"));
    }

    @Test
    void reject_withCommentByOther_ok() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 7L));
        ExpenseBillActionRequest request = new ExpenseBillActionRequest();
        request.setReviewComment("金额有误");
        service.reject(1L, 4001L, request, "k");
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("REJECTED"), eq("REJECT"),
                eq(operator), anyString());
    }

    @Test
    void returnForRevision_requiresComment() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnForRevision(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("退回必须填写审核意见"));
    }

    @Test
    void returnForRevision_rejectsCreatorSelfReturn() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 2L));
        ExpenseBillActionRequest request = new ExpenseBillActionRequest();
        request.setReason("补充票据");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.returnForRevision(1L, 4001L, request, "k"));
        assertTrue(ex.getMessage().contains("退回人不得为费用单创建人本人"));
    }

    @Test
    void returnForRevision_byOther_ok() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 7L));
        ExpenseBillActionRequest request = new ExpenseBillActionRequest();
        request.setReason("补充票据");
        service.returnForRevision(1L, 4001L, request, "k");
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("SUBMITTED"), eq("DRAFT"), eq("RETURN"),
                eq(operator), anyString());
    }

    // ------------------------------------------------------------ 作废/过账/关闭

    @Test
    void cancel_draft_ok() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "DRAFT", 7L));
        service.cancel(1L, 4001L, new ExpenseBillActionRequest(), "k");
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("CANCELLED"), eq("CANCEL"),
                eq(operator), anyString());
    }

    @Test
    void cancel_rejected_ok() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "REJECTED", 7L));
        service.cancel(1L, 4001L, new ExpenseBillActionRequest(), "k");
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("REJECTED"), eq("CANCELLED"), eq("CANCEL"),
                eq(operator), anyString());
    }

    @Test
    void cancel_rejectsPostedOrConfirmedBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "POSTED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("费用单当前状态不允许作废：POSTED"));
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED", 7L));
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex2.getMessage().contains("费用单当前状态不允许作废：CONFIRMED"));
    }

    @Test
    void post_rejectsNonConfirmedBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "SUBMITTED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.post(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅已确认(CONFIRMED)状态的费用单允许过账，当前状态：SUBMITTED"));
    }

    @Test
    void post_confirmed_okWithFinanceInfo() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED", 7L));
        ExpenseBillActionRequest request = new ExpenseBillActionRequest();
        request.setFinanceStatus("success");
        request.setFinanceDocumentNo("FIN-001");
        service.post(1L, 4001L, request, "k");
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("CONFIRMED"), eq("POSTED"), eq("POST"), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq("GAD_EXPENSE"), eq("k"), anyString(), eq(4001L), eq(1L),
                eq(2L));
    }

    @Test
    void post_defaultsFinanceStatusWhenOmitted() {
        ExpenseBill confirmed = bill(4001L, 1L, "CONFIRMED", 7L);
        confirmed.setFinanceStatus(null);
        when(billMapper.selectById(4001L)).thenReturn(confirmed);
        service.post(1L, 4001L, null, "k");
        verify(billMapper).update(isNull(), any());
    }

    @Test
    void post_casConflictThrows() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED", 7L));
        when(billMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.post(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("已被他人修改或删除"));
    }

    @Test
    void close_rejectsNonPostedBill() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "CONFIRMED", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.close(1L, 4001L, new ExpenseBillActionRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅已过账(POSTED)状态的费用单允许关闭，当前状态：CONFIRMED"));
    }

    @Test
    void close_posted_ok() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 1L, "POSTED", 7L));
        service.close(1L, 4001L, new ExpenseBillActionRequest(), "k");
        verify(billMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq("GAD_EXPENSE"), eq(4001L),
                eq(StatusLog.DIM_BUSINESS), eq("POSTED"), eq("CLOSED"), eq("CLOSE"), eq(operator),
                anyString());
    }

    // ------------------------------------------------------------ 通用动作守卫

    @Test
    void action_rejectsCompanyMismatchBetweenPathAndBody() {
        ExpenseBillActionRequest request = new ExpenseBillActionRequest();
        request.setCompanyId(2L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(1L, 4001L, request, "k"));
        assertTrue(ex.getMessage().contains("请求体公司ID与路径公司ID不一致"));
    }

    @Test
    void action_replaysIdempotentResultWithoutUpdate() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(4001L);
        service.submit(1L, 4001L, new ExpenseBillActionRequest(), "k");
        verify(billMapper, never()).update(isNull(), any());
        verify(billMapper, never()).selectById(any());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_rejectsCrossCompanyAccess() {
        when(billMapper.selectById(4001L)).thenReturn(bill(4001L, 2L, "DRAFT", 7L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 4001L));
        assertTrue(ex.getMessage().contains("费用单不存在或无权访问"));
    }

    @Test
    void page_rejectsInvalidDateRange() {
        ExpenseBillQuery query = new ExpenseBillQuery();
        query.setCompanyId(1L);
        query.setExpenseDateFrom(LocalDate.of(2026, 2, 1));
        query.setExpenseDateTo(LocalDate.of(2026, 1, 1));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertTrue(ex.getMessage().contains("费用日期起止范围不正确"));
    }

    @Test
    void page_mapsRecordsToVO() {
        Page<ExpenseBill> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(bill(4001L, 1L, "DRAFT", 7L)));
        when(billMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseBillQuery query = new ExpenseBillQuery();
        query.setCompanyId(1L);
        query.setExpenseStatus("draft");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        ExpenseBillVO vo = result.getRecords().get(0);
        assertEquals("4001", vo.getId());
        assertEquals("GAD-EXP-000001", vo.getExpenseNo());
        assertEquals("DRAFT", vo.getExpenseStatus());
        assertEquals("NOT_SENT", vo.getFinanceStatus());
        assertEquals("差旅费", vo.getExpenseCategorySnapshot());
        assertEquals(0, vo.getVersion());
        assertEquals("2026-01-15", vo.getExpenseDate());
    }
}
