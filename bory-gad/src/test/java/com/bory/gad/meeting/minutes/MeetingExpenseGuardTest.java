package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestLineMapper;
import com.bory.gad.meeting.execution.mapper.MeetingServiceRequestMapper;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseLineRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseLinesRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseQuery;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseUpsertRequest;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseLineMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseMapper;
import com.bory.gad.meeting.minutes.service.impl.MeetingExpenseServiceImpl;
import com.bory.gad.meeting.minutes.service.impl.MeetingExpenseTxService;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseLineVO;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 会议费用登记编排守卫：编号防手工与自动发号、字段枚举/金额 BigDecimal（必填 >= 0，允许 0 元）/币种归一、
 * 明细行号自动补位与重复拦截、source_service_line_id 同公司只读校验（不改 5D）、
 * DRAFT→SUBMITTED→CONFIRMED/REJECTED 与 DRAFT/SUBMITTED/REJECTED→CANCELLED 状态机、
 * SYNCED/REVERSED 归集锁、确认人不得为登记人、驳回/取消必填原因与幂等重放。
 */
class MeetingExpenseGuardTest extends MinutesGuardTestBase {

    private MeetingExpenseTxService txService;

    private MeetingExpenseMapper expenseMapper;

    private MeetingExpenseLineMapper lineMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private MeetingServiceRequestLineMapper serviceLineMapper;

    private MeetingServiceRequestMapper serviceRequestMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingExpenseServiceImpl service;

    private final LocalDate expenseDate = LocalDate.of(2026, 12, 18);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingExpenseTxService.class);
        expenseMapper = mock(MeetingExpenseMapper.class);
        lineMapper = mock(MeetingExpenseLineMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        serviceLineMapper = mock(MeetingServiceRequestLineMapper.class);
        serviceRequestMapper = mock(MeetingServiceRequestMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingExpenseServiceImpl(txService, expenseMapper, lineMapper, meetingInfoMapper,
                serviceLineMapper, serviceRequestMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(MeetingMinutesConstants.NUMBER_EXPENSE, null)).thenReturn("GAD-ME000001");
    }

    private MeetingInfo meeting(long id, long companyId) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(id);
        meeting.setCompanyId(companyId);
        meeting.setStatus("PLANNED");
        return meeting;
    }

    private MeetingServiceRequest serviceRequest(long id, long companyId) {
        MeetingServiceRequest request = new MeetingServiceRequest();
        request.setId(id);
        request.setCompanyId(companyId);
        return request;
    }

    private MeetingServiceRequestLine serviceLine(long id, Long requestId) {
        MeetingServiceRequestLine line = new MeetingServiceRequestLine();
        line.setId(id);
        line.setRequestId(requestId);
        return line;
    }

    private MeetingExpense expenseEntity(long id, long companyId, String status, String collectStatus,
                                         Long registeredBy) {
        MeetingExpense entity = new MeetingExpense();
        entity.setId(id);
        entity.setCompanyId(companyId);
        entity.setExpenseNo("GAD-ME000001");
        entity.setMeetingId(10L);
        entity.setExpenseType("VENUE");
        entity.setExpenseDate(expenseDate);
        entity.setExpenseDescription("场地租赁");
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
        entity.setRegistrationStatus(status);
        entity.setGad10CollectStatus(collectStatus);
        entity.setRegisteredBy(registeredBy);
        entity.setRegisteredAt(LocalDateTime.of(2026, 12, 18, 10, 0));
        entity.setCreatedAt(LocalDateTime.of(2026, 12, 18, 10, 0));
        entity.setUpdatedAt(LocalDateTime.of(2026, 12, 18, 10, 0));
        return entity;
    }

    private MeetingExpenseLineRequest lineReq(Integer lineNo, String item, String amount) {
        MeetingExpenseLineRequest line = new MeetingExpenseLineRequest();
        line.setLineNo(lineNo);
        line.setExpenseItem(item);
        line.setExpenseDescription(" 明细说明 ");
        line.setQuantity(new BigDecimal("1"));
        line.setUnitCode("次");
        line.setUnitPrice(new BigDecimal(amount));
        line.setAmount(new BigDecimal(amount));
        line.setTaxAmount(new BigDecimal("0.00"));
        line.setCurrencyCode("cny");
        return line;
    }

    private MeetingExpenseUpsertRequest upsertReq(Long meetingId) {
        MeetingExpenseUpsertRequest request = new MeetingExpenseUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingId(meetingId);
        request.setExpenseType("venue");
        request.setExpenseDate(expenseDate);
        request.setExpenseDescription(" 场地租赁 ");
        request.setSupplierId(50L);
        request.setQuantity(new BigDecimal("2"));
        request.setUnitPrice(new BigDecimal("1000.50"));
        request.setAmount(new BigDecimal("2001.00"));
        request.setTaxAmount(new BigDecimal("120.06"));
        request.setCurrencyCode("cny");
        request.setExchangeRate(new BigDecimal("1"));
        request.setBaseCurrencyAmount(new BigDecimal("2001.00"));
        request.setCostCenterId(60L);
        request.setExpenseCategoryId(70L);
        request.setRemark(" 含茶歇布置 ");
        List<MeetingExpenseLineRequest> lines = new ArrayList<>();
        lines.add(lineReq(null, " 场地费 ", "2001.00"));
        request.setLines(lines);
        return request;
    }

    private MeetingExpenseActionRequest actionReq(String reason) {
        MeetingExpenseActionRequest request = new MeetingExpenseActionRequest();
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_normalizesFieldsAmountsAndLinesGeneratesNumberAndDelegates() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingExpense.class), anyList(), any(), anyString(), anyString()))
                .thenReturn(100L);

        String result = service.create(upsertReq(10L), "key");

        assertEquals("100", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingExpense> entityCaptor = ArgumentCaptor.forClass(MeetingExpense.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingExpenseLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(entityCaptor.capture(), linesCaptor.capture(), eq(operator), eq("key"),
                anyString());
        MeetingExpense saved = entityCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-ME000001", saved.getExpenseNo());
        assertEquals(10L, saved.getMeetingId());
        assertEquals("VENUE", saved.getExpenseType());
        assertEquals(expenseDate, saved.getExpenseDate());
        assertEquals("场地租赁", saved.getExpenseDescription());
        assertEquals(50L, saved.getSupplierId());
        assertEquals(new BigDecimal("2"), saved.getQuantity());
        assertEquals(new BigDecimal("1000.50"), saved.getUnitPrice());
        assertEquals(new BigDecimal("2001.00"), saved.getAmount());
        assertEquals(new BigDecimal("120.06"), saved.getTaxAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(new BigDecimal("1"), saved.getExchangeRate());
        assertEquals(new BigDecimal("2001.00"), saved.getBaseCurrencyAmount());
        assertEquals(60L, saved.getCostCenterId());
        assertEquals(70L, saved.getExpenseCategoryId());
        assertEquals("含茶歇布置", saved.getRemark());
        assertEquals(2L, saved.getRegisteredBy());
        assertNull(saved.getRegistrationStatus());
        assertNull(saved.getGad10CollectStatus());

        List<MeetingExpenseLine> lines = linesCaptor.getValue();
        assertEquals(1, lines.size());
        MeetingExpenseLine line = lines.get(0);
        assertEquals(1, line.getLineNo());
        assertEquals("场地费", line.getExpenseItem());
        assertEquals("明细说明", line.getExpenseDescription());
        assertEquals(new BigDecimal("1"), line.getQuantity());
        assertEquals("次", line.getUnitCode());
        assertEquals(new BigDecimal("2001.00"), line.getAmount());
        assertEquals("CNY", line.getCurrencyCode());
        assertNull(line.getSourceServiceLineId());
        verify(serviceLineMapper, never()).selectById(any());
    }

    @Test
    void create_allowsZeroAmountAndBlankLinesList() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingExpense.class), anyList(), any(), anyString(), anyString()))
                .thenReturn(100L);
        MeetingExpenseUpsertRequest request = upsertReq(10L);
        request.setAmount(BigDecimal.ZERO);
        request.setLines(null);

        service.create(request, "key");

        ArgumentCaptor<MeetingExpense> entityCaptor = ArgumentCaptor.forClass(MeetingExpense.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingExpenseLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(entityCaptor.capture(), linesCaptor.capture(), eq(operator), eq("key"),
                anyString());
        assertEquals(0, entityCaptor.getValue().getAmount().compareTo(BigDecimal.ZERO));
        assertTrue(linesCaptor.getValue().isEmpty());
    }

    @Test
    void create_rejectsManualNumberMissingFieldsBadEnumsAndInvalidAmounts() {
        MeetingExpenseUpsertRequest manualNo = upsertReq(10L);
        manualNo.setExpenseNo("GAD-ME999999");
        assertMessage("费用登记编号由系统自动生成，不允许手工指定", () -> service.create(manualNo, "key"));

        assertMessage("正式会议不能为空", () -> service.create(upsertReq(null), "key"));

        MeetingExpenseUpsertRequest badType = upsertReq(10L);
        badType.setExpenseType("hotel");
        assertMessage("费用类型不正确：HOTEL", () -> service.create(badType, "key"));

        MeetingExpenseUpsertRequest noDate = upsertReq(10L);
        noDate.setExpenseDate(null);
        assertMessage("费用发生日期不能为空", () -> service.create(noDate, "key"));

        MeetingExpenseUpsertRequest nullAmount = upsertReq(10L);
        nullAmount.setAmount(null);
        assertMessage("费用金额不能为空", () -> service.create(nullAmount, "key"));

        MeetingExpenseUpsertRequest negativeAmount = upsertReq(10L);
        negativeAmount.setAmount(new BigDecimal("-0.01"));
        assertMessage("费用金额不能为负数", () -> service.create(negativeAmount, "key"));

        MeetingExpenseUpsertRequest negativeTax = upsertReq(10L);
        negativeTax.setTaxAmount(new BigDecimal("-1"));
        assertMessage("税额不能为负数", () -> service.create(negativeTax, "key"));

        MeetingExpenseUpsertRequest negativeQuantity = upsertReq(10L);
        negativeQuantity.setQuantity(new BigDecimal("-1"));
        assertMessage("数量不能为负数", () -> service.create(negativeQuantity, "key"));

        MeetingExpenseUpsertRequest negativePrice = upsertReq(10L);
        negativePrice.setUnitPrice(new BigDecimal("-1"));
        assertMessage("单价不能为负数", () -> service.create(negativePrice, "key"));

        MeetingExpenseUpsertRequest negativeRate = upsertReq(10L);
        negativeRate.setExchangeRate(new BigDecimal("-1"));
        assertMessage("汇率不能为负数", () -> service.create(negativeRate, "key"));

        MeetingExpenseUpsertRequest negativeBase = upsertReq(10L);
        negativeBase.setBaseCurrencyAmount(new BigDecimal("-1"));
        assertMessage("本位币金额不能为负数", () -> service.create(negativeBase, "key"));

        MeetingExpenseUpsertRequest noCurrency = upsertReq(10L);
        noCurrency.setCurrencyCode("  ");
        assertMessage("币种不能为空", () -> service.create(noCurrency, "key"));

        MeetingExpenseUpsertRequest longCurrency = upsertReq(10L);
        longCurrency.setCurrencyCode("ABCDEFGHI");
        assertMessage("币种超长，最多 8 字符", () -> service.create(longCurrency, "key"));

        MeetingExpenseUpsertRequest badSupplier = upsertReq(10L);
        badSupplier.setSupplierId(0L);
        assertMessage("供应商ID格式不正确", () -> service.create(badSupplier, "key"));

        MeetingExpenseUpsertRequest longDesc = upsertReq(10L);
        longDesc.setExpenseDescription("D".repeat(1001));
        assertMessage("费用说明超长，最多 1000 字符", () -> service.create(longDesc, "key"));

        verifyNoInteractions(txService);
        verifyNoInteractions(numberGenerator);
    }

    @Test
    void create_validatesExpenseLinesLineNumbersItemsAndAmounts() {
        assertMessage("会议费用明细不能为空行",
                () -> service.create(upsertReqWithLines((MeetingExpenseLineRequest) null), "key"));

        MeetingExpenseLineRequest zeroLineNo = lineReq(0, "场地费", "10");
        assertMessage("会议费用明细行号必须大于 0", () -> service.create(upsertReqWithLines(zeroLineNo), "key"));

        MeetingExpenseLineRequest first = lineReq(1, "场地费", "10");
        MeetingExpenseLineRequest duplicate = lineReq(1, "茶歇费", "20");
        assertMessage("会议费用明细行号重复：1", () -> service.create(upsertReqWithLines(first, duplicate), "key"));

        MeetingExpenseLineRequest blankItem = lineReq(null, "  ", "10");
        assertMessage("费用项目不能为空", () -> service.create(upsertReqWithLines(blankItem), "key"));

        MeetingExpenseLineRequest nullAmount = lineReq(null, "场地费", "10");
        nullAmount.setAmount(null);
        assertMessage("明细金额不能为空", () -> service.create(upsertReqWithLines(nullAmount), "key"));

        MeetingExpenseLineRequest negativeAmount = lineReq(null, "场地费", "10");
        negativeAmount.setAmount(new BigDecimal("-1"));
        assertMessage("明细金额不能为负数", () -> service.create(upsertReqWithLines(negativeAmount), "key"));

        MeetingExpenseLineRequest noCurrency = lineReq(null, "场地费", "10");
        noCurrency.setCurrencyCode(null);
        assertMessage("币种不能为空", () -> service.create(upsertReqWithLines(noCurrency), "key"));

        MeetingExpenseLineRequest longItem = lineReq(null, "I".repeat(201), "10");
        assertMessage("费用项目超长，最多 200 字符", () -> service.create(upsertReqWithLines(longItem), "key"));

        verifyNoInteractions(txService);
    }

    @Test
    void create_autoAssignsLineNumbersWhenOmittedAndAvoidsCollisions() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(txService.create(any(MeetingExpense.class), anyList(), any(), anyString(), anyString()))
                .thenReturn(100L);
        MeetingExpenseUpsertRequest request = upsertReq(10L);
        request.setLines(List.of(
                lineReq(null, "场地费", "10"),
                lineReq(2, "设备费", "20"),
                lineReq(null, "茶歇费", "30")));

        service.create(request, "key");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingExpenseLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(any(MeetingExpense.class), linesCaptor.capture(), eq(operator), eq("key"),
                anyString());
        List<MeetingExpenseLine> lines = linesCaptor.getValue();
        assertEquals(3, lines.size());
        assertEquals(1, lines.get(0).getLineNo());
        assertEquals(2, lines.get(1).getLineNo());
        assertEquals(3, lines.get(2).getLineNo());
    }

    @Test
    void create_validatesSourceServiceLineReadOnlyWithinSameCompany() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(serviceLineMapper.selectById(500L)).thenReturn(null);
        assertMessage("会议服务申请明细不存在或无权访问",
                () -> service.create(upsertReqWithSourceLine(500L), "key"));
        verify(serviceLineMapper).selectById(500L);
        verifyNoInteractions(serviceRequestMapper);

        when(serviceLineMapper.selectById(501L)).thenReturn(serviceLine(501L, 600L));
        when(serviceRequestMapper.selectById(600L)).thenReturn(serviceRequest(600L, 2L));
        assertMessage("会议服务申请明细不存在或无权访问",
                () -> service.create(upsertReqWithSourceLine(501L), "key"));

        when(serviceLineMapper.selectById(502L)).thenReturn(serviceLine(502L, null));
        assertMessage("会议服务申请明细不存在或无权访问",
                () -> service.create(upsertReqWithSourceLine(502L), "key"));
        verifyNoInteractions(txService);

        when(serviceLineMapper.selectById(503L)).thenReturn(serviceLine(503L, 601L));
        when(serviceRequestMapper.selectById(601L)).thenReturn(serviceRequest(601L, 1L));
        when(txService.create(any(MeetingExpense.class), anyList(), any(), anyString(), anyString()))
                .thenReturn(100L);

        service.create(upsertReqWithSourceLine(503L), "key");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingExpenseLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(any(MeetingExpense.class), linesCaptor.capture(), eq(operator), eq("key"),
                anyString());
        assertEquals(503L, linesCaptor.getValue().get(0).getSourceServiceLineId());
    }

    @Test
    void create_rejectsCrossCompanyMeetingBlankNumberAndReplaysIdempotentResult() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 2L));
        assertMessage("正式会议不存在或无权访问", () -> service.create(upsertReq(10L), "key"));

        when(meetingInfoMapper.selectById(10L)).thenReturn(null);
        assertMessage("正式会议不存在或无权访问", () -> service.create(upsertReq(10L), "key"));

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L));
        when(numberGenerator.next(MeetingMinutesConstants.NUMBER_EXPENSE, null)).thenReturn(" ");
        assertMessage("费用登记编号生成失败", () -> service.create(upsertReq(10L), "key"));
        verifyNoInteractions(txService);

        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(66L);
        assertEquals("66", service.create(upsertReq(10L), "key"));
    }

    // ------------------------------------------------------------ 编辑 / 明细替换

    @Test
    void update_editableFromDraftAndRejectedDelegatesPatchAndLines() {
        MeetingExpense draft = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.COLLECT_PENDING, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(draft);
        MeetingExpenseUpsertRequest request = upsertReq(10L);
        request.setExpenseDescription(" 场地租赁（调整） ");
        request.setRemark(" 备注 ");

        service.update(100L, request, "key");

        ArgumentCaptor<MeetingExpense> patchCaptor = ArgumentCaptor.forClass(MeetingExpense.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingExpenseLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).update(eq(draft), patchCaptor.capture(), linesCaptor.capture(), eq(operator),
                eq("key"), anyString());
        MeetingExpense patch = patchCaptor.getValue();
        assertEquals("VENUE", patch.getExpenseType());
        assertEquals(expenseDate, patch.getExpenseDate());
        assertEquals("场地租赁（调整）", patch.getExpenseDescription());
        assertEquals(new BigDecimal("2001.00"), patch.getAmount());
        assertEquals("CNY", patch.getCurrencyCode());
        assertEquals("备注", patch.getRemark());
        assertEquals(1, linesCaptor.getValue().size());
        verifyNoInteractions(serviceLineMapper);

        MeetingExpense rejected = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                MeetingMinutesConstants.COLLECT_FAILED, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(rejected);

        service.update(100L, request, "key");

        verify(txService).update(eq(rejected), any(MeetingExpense.class), anyList(), eq(operator), eq("key"),
                anyString());
    }

    @Test
    void update_rejectsMeetingChangeStatusCollectLockCrossCompanyAndManualNumber() {
        MeetingExpense draft = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.COLLECT_PENDING, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(draft);
        assertMessage("会议费用不允许变更所属会议", () -> service.update(100L, upsertReq(11L), "key"));

        for (String status : List.of(MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED,
                MeetingMinutesConstants.EXPENSE_STATUS_CANCELLED)) {
            when(expenseMapper.selectById(100L)).thenReturn(
                    expenseEntity(100L, 1L, status, MeetingMinutesConstants.COLLECT_PENDING, 5L));
            assertMessage("GAD会议费用登记当前状态不允许编辑：" + status,
                    () -> service.update(100L, upsertReq(10L), "key"));
        }

        for (String collect : List.of(MeetingMinutesConstants.COLLECT_SYNCED,
                MeetingMinutesConstants.COLLECT_REVERSED)) {
            when(expenseMapper.selectById(100L)).thenReturn(
                    expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT, collect, 5L));
            assertMessage("会议费用已归集或已冲销，不允许编辑",
                    () -> service.update(100L, upsertReq(10L), "key"));
        }

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 2L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                        MeetingMinutesConstants.COLLECT_PENDING, 5L));
        assertMessage("会议费用不存在或无权访问", () -> service.update(100L, upsertReq(10L), "key"));

        MeetingExpenseUpsertRequest manualNo = upsertReq(10L);
        manualNo.setExpenseNo("GAD-ME000001");
        assertMessage("费用登记编号由系统自动生成，不允许手工指定", () -> service.update(100L, manualNo, "key"));
        assertMessage("会议费用ID不能为空", () -> service.update(0L, upsertReq(10L), "key"));
        verifyNoInteractions(txService);
    }

    @Test
    void update_blocksLockedCollectBeforeValidatingSourceLinesAndReplays() {
        MeetingExpense locked = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.COLLECT_SYNCED, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(locked);
        assertMessage("会议费用已归集或已冲销，不允许编辑",
                () -> service.update(100L, upsertReqWithSourceLine(500L), "key"));
        verifyNoInteractions(serviceLineMapper);

        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);
        service.update(100L, upsertReq(10L), "key");
        verifyNoInteractions(txService);
    }

    @Test
    void replaceLines_guardsStateCollectLockThenDelegates() {
        assertMessage("请求体不能为空", () -> service.replaceLines(100L, null, "key"));
        MeetingExpenseLinesRequest noCompany = new MeetingExpenseLinesRequest();
        noCompany.setLines(List.of(lineReq(1, "场地费", "10")));
        assertMessage("缺少公司ID", () -> service.replaceLines(100L, noCompany, "key"));

        MeetingExpense draft = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.COLLECT_PENDING, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(draft);
        MeetingExpenseLinesRequest request = new MeetingExpenseLinesRequest();
        request.setCompanyId(1L);
        request.setLines(List.of(lineReq(1, "场地费", "2001.00"), lineReq(2, "茶歇费", "300")));

        service.replaceLines(100L, request, "key");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MeetingExpenseLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).replaceLines(eq(draft), linesCaptor.capture(), eq(operator), eq("key"), anyString());
        assertEquals(2, linesCaptor.getValue().size());
        assertEquals(2, linesCaptor.getValue().get(1).getLineNo());
        assertEquals("茶歇费", linesCaptor.getValue().get(1).getExpenseItem());

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                        MeetingMinutesConstants.COLLECT_PENDING, 5L));
        assertMessage("GAD会议费用登记当前状态不允许维护明细：SUBMITTED",
                () -> service.replaceLines(100L, request, "key"));

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                        MeetingMinutesConstants.COLLECT_REVERSED, 5L));
        assertMessage("会议费用已归集或已冲销，不允许维护明细",
                () -> service.replaceLines(100L, request, "key"));

        verifyNoInteractions(serviceLineMapper);
    }

    @Test
    void replaceLines_replaysIdempotentResultAndValidatesSourceLines() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);
        MeetingExpenseLinesRequest request = new MeetingExpenseLinesRequest();
        request.setCompanyId(1L);
        MeetingExpenseLineRequest line = lineReq(1, "场地费", "10");
        line.setSourceServiceLineId(500L);
        request.setLines(List.of(line));

        service.replaceLines(100L, request, "key");
        verifyNoInteractions(expenseMapper);
        verifyNoInteractions(serviceLineMapper);
        verifyNoInteractions(txService);
    }

    @Test
    void replaceLines_validatesSourceServiceLineBeforeTx() {
        MeetingExpense draft = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.COLLECT_PENDING, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(draft);
        when(serviceLineMapper.selectById(500L)).thenReturn(serviceLine(500L, 601L));
        when(serviceRequestMapper.selectById(601L)).thenReturn(serviceRequest(601L, 1L));
        MeetingExpenseLinesRequest request = new MeetingExpenseLinesRequest();
        request.setCompanyId(1L);
        MeetingExpenseLineRequest line = lineReq(1, "场地费", "10");
        line.setSourceServiceLineId(500L);
        request.setLines(List.of(line));

        service.replaceLines(100L, request, "key");

        verify(txService).replaceLines(eq(draft), anyList(), eq(operator), eq("key"), anyString());
    }

    // ------------------------------------------------------------ 提交 / 确认 / 驳回 / 取消

    @Test
    void submit_allowsDraftAndRejectedAndRejectsOtherStatusesAndCollectLock() {
        MeetingExpense draft = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.COLLECT_PENDING, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(draft);
        service.submit(1L, 100L, "key");
        verify(txService).submit(eq(draft), eq(operator), eq("key"), anyString());

        MeetingExpense rejected = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                MeetingMinutesConstants.COLLECT_FAILED, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(rejected);
        service.submit(1L, 100L, "key");
        verify(txService).submit(eq(rejected), eq(operator), eq("key"), anyString());

        for (String status : List.of(MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED,
                MeetingMinutesConstants.EXPENSE_STATUS_CANCELLED)) {
            when(expenseMapper.selectById(100L)).thenReturn(
                    expenseEntity(100L, 1L, status, MeetingMinutesConstants.COLLECT_PENDING, 5L));
            assertMessage("GAD会议费用登记当前状态不允许提交：" + status, () -> service.submit(1L, 100L, "key"));
        }

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                        MeetingMinutesConstants.COLLECT_SYNCED, 5L));
        assertMessage("会议费用已归集或已冲销，不允许提交", () -> service.submit(1L, 100L, "key"));

        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(100L);
        service.submit(1L, 100L, "key");
        verify(txService, times(2)).submit(any(), any(), any(), anyString());
    }

    @Test
    void confirm_enforcesRegistrarSeparationSubmittedOnlyAndCollectLock() {
        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                        MeetingMinutesConstants.COLLECT_PENDING, 2L));
        assertMessage("确认人不得为登记人", () -> service.confirm(1L, 100L, actionReq("核对无误"), "key"));
        verifyNoInteractions(txService);

        setOperator(3L);
        MeetingExpense submitted = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.COLLECT_PENDING, 2L);
        when(expenseMapper.selectById(100L)).thenReturn(submitted);

        service.confirm(1L, 100L, actionReq(" 核对无误 "), "key");

        verify(companyScopeResolver).assertWritable(3L, 1L);
        verify(txService).confirm(eq(submitted), eq("核对无误"), eq(operator), eq("key"), anyString());

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                        MeetingMinutesConstants.COLLECT_PENDING, 2L));
        assertMessage("GAD会议费用登记当前状态不允许确认：DRAFT",
                () -> service.confirm(1L, 100L, null, "key"));

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                        MeetingMinutesConstants.COLLECT_SYNCED, 2L));
        assertMessage("会议费用已归集或已冲销，不允许确认",
                () -> service.confirm(1L, 100L, null, "key"));
    }

    @Test
    void reject_requiresReasonAllowsSubmittedOnlyAndHonorsCollectLock() {
        assertMessage("驳回原因不能为空", () -> service.reject(1L, 100L, null, "key"));
        assertMessage("驳回原因不能为空", () -> service.reject(1L, 100L, actionReq("  "), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                        MeetingMinutesConstants.COLLECT_PENDING, 5L));
        assertMessage("GAD会议费用登记当前状态不允许驳回：DRAFT",
                () -> service.reject(1L, 100L, actionReq("票据不全"), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                        MeetingMinutesConstants.COLLECT_SYNCED, 5L));
        assertMessage("会议费用已归集或已冲销，不允许驳回",
                () -> service.reject(1L, 100L, actionReq("票据不全"), "key"));
        verifyNoInteractions(txService);

        MeetingExpense submitted = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.COLLECT_PENDING, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(submitted);
        MeetingExpenseActionRequest viaAlias = new MeetingExpenseActionRequest();
        viaAlias.setChangeReason(" 票据不全 ");

        service.reject(1L, 100L, viaAlias, "key");

        verify(txService).reject(eq(submitted), eq("票据不全"), eq(operator), eq("key"), anyString());
    }

    @Test
    void cancel_requiresReasonAllowsEditableAndSubmittedStatusesAndHonorsCollectLock() {
        assertMessage("取消原因不能为空", () -> service.cancel(1L, 100L, null, "key"));
        assertMessage("取消原因不能为空", () -> service.cancel(1L, 100L, actionReq("   "), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED,
                        MeetingMinutesConstants.COLLECT_PENDING, 5L));
        assertMessage("GAD会议费用登记当前状态不允许取消：CONFIRMED",
                () -> service.cancel(1L, 100L, actionReq("重复登记"), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(
                expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_REJECTED,
                        MeetingMinutesConstants.COLLECT_REVERSED, 5L));
        assertMessage("会议费用已归集或已冲销，不允许取消",
                () -> service.cancel(1L, 100L, actionReq("重复登记"), "key"));
        verifyNoInteractions(txService);

        MeetingExpense submitted = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED,
                MeetingMinutesConstants.COLLECT_FAILED, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(submitted);

        service.cancel(1L, 100L, actionReq(" 重复登记 "), "key");

        verify(txService).cancel(eq(submitted), eq("重复登记"), eq(operator), eq("key"), anyString());

        MeetingExpense draft = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                MeetingMinutesConstants.COLLECT_PENDING, 5L);
        when(expenseMapper.selectById(100L)).thenReturn(draft);
        service.cancel(1L, 100L, actionReq("取消草稿"), "key");
        verify(txService).cancel(eq(draft), eq("取消草稿"), eq(operator), eq("key"), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_mapsVoWithLinesAndIsCompanyIsolated() {
        MeetingExpense current = expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED,
                MeetingMinutesConstants.COLLECT_FAILED, 5L);
        current.setConfirmedBy(3L);
        current.setConfirmedAt(LocalDateTime.of(2026, 12, 18, 11, 0));
        when(expenseMapper.selectById(100L)).thenReturn(current);
        MeetingExpenseLine line = new MeetingExpenseLine();
        line.setId(200L);
        line.setExpenseId(100L);
        line.setLineNo(1);
        line.setExpenseItem("场地费");
        line.setExpenseDescription("明细说明");
        line.setQuantity(new BigDecimal("2"));
        line.setUnitCode("次");
        line.setUnitPrice(new BigDecimal("1000.50"));
        line.setAmount(new BigDecimal("2001.00"));
        line.setTaxAmount(new BigDecimal("120.06"));
        line.setCurrencyCode("CNY");
        line.setSourceServiceLineId(503L);
        line.setCreatedAt(LocalDateTime.of(2026, 12, 18, 10, 0));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        MeetingExpenseVO vo = service.detail(1L, 100L);

        assertEquals("100", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-ME000001", vo.getExpenseNo());
        assertEquals("10", vo.getMeetingId());
        assertEquals("VENUE", vo.getExpenseType());
        assertEquals("2026-12-18", vo.getExpenseDate());
        assertEquals("场地租赁", vo.getExpenseDescription());
        assertEquals("50", vo.getSupplierId());
        assertEquals("2", vo.getQuantity());
        assertEquals("1000.50", vo.getUnitPrice());
        assertEquals("2001.00", vo.getAmount());
        assertEquals("120.06", vo.getTaxAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertEquals("1", vo.getExchangeRate());
        assertEquals("2001.00", vo.getBaseCurrencyAmount());
        assertEquals("60", vo.getCostCenterId());
        assertEquals("70", vo.getExpenseCategoryId());
        assertEquals("CONFIRMED", vo.getRegistrationStatus());
        assertEquals("5", vo.getRegisteredBy());
        assertEquals("2026-12-18 10:00:00", vo.getRegisteredAt());
        assertEquals("3", vo.getConfirmedBy());
        assertEquals("2026-12-18 11:00:00", vo.getConfirmedAt());
        assertEquals("FAILED", vo.getGad10CollectStatus());
        assertNull(vo.getGad10ExpenseId());
        assertNull(vo.getGad10SyncedAt());
        assertEquals("含茶歇布置", vo.getRemark());
        assertEquals("2026-12-18 10:00:00", vo.getCreatedAt());
        assertNotNull(vo.getLines());
        assertEquals(1, vo.getLines().size());
        MeetingExpenseLineVO lineVO = vo.getLines().get(0);
        assertEquals("200", lineVO.getId());
        assertEquals("100", lineVO.getExpenseId());
        assertEquals(1, lineVO.getLineNo());
        assertEquals("场地费", lineVO.getExpenseItem());
        assertEquals("2", lineVO.getQuantity());
        assertEquals("次", lineVO.getUnitCode());
        assertEquals("2001.00", lineVO.getAmount());
        assertEquals("CNY", lineVO.getCurrencyCode());
        assertEquals("503", lineVO.getSourceServiceLineId());
        assertEquals("2026-12-18 10:00:00", lineVO.getCreatedAt());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<MeetingExpenseLine>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(lineMapper).selectList(wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs().containsValue(100L));
        assertTrue(sqlSegment.contains("ORDER BY"));

        assertMessage("会议费用不存在或无权访问", () -> service.detail(2L, 100L));
        when(expenseMapper.selectById(101L)).thenReturn(null);
        assertMessage("会议费用不存在或无权访问", () -> service.detail(1L, 101L));

        when(expenseMapper.selectById(102L)).thenReturn(
                expenseEntity(102L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_DRAFT,
                        MeetingMinutesConstants.COLLECT_PENDING, 5L));
        when(lineMapper.selectList(any())).thenReturn(null);
        MeetingExpenseVO empty = service.detail(1L, 102L);
        assertNotNull(empty.getLines());
        assertTrue(empty.getLines().isEmpty());
    }

    @Test
    void page_isolatesCompanyValidatesFiltersAndMapsRecordsWithoutLines() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        assertMessage("缺少公司ID", () -> service.page(new MeetingExpenseQuery()));

        MeetingExpenseQuery badType = new MeetingExpenseQuery();
        badType.setCompanyId(1L);
        badType.setExpenseType("hotel");
        assertMessage("费用类型不正确：HOTEL", () -> service.page(badType));

        MeetingExpenseQuery badStatus = new MeetingExpenseQuery();
        badStatus.setCompanyId(1L);
        badStatus.setRegistrationStatus("done");
        assertMessage("登记状态不正确：DONE", () -> service.page(badStatus));

        MeetingExpenseQuery badCollect = new MeetingExpenseQuery();
        badCollect.setCompanyId(1L);
        badCollect.setGad10CollectStatus("done");
        assertMessage("归集状态不正确：DONE", () -> service.page(badCollect));

        MeetingExpenseQuery badMeeting = new MeetingExpenseQuery();
        badMeeting.setCompanyId(1L);
        badMeeting.setMeetingId(-1L);
        assertMessage("正式会议ID格式不正确", () -> service.page(badMeeting));

        MeetingExpenseQuery query = new MeetingExpenseQuery();
        query.setCompanyId(1L);
        query.setMeetingId(10L);
        query.setExpenseType("venue");
        query.setRegistrationStatus("confirmed");
        query.setGad10CollectStatus("failed");
        query.setKeyword(" 场地 ");
        Page<MeetingExpense> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(expenseEntity(100L, 1L, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED,
                MeetingMinutesConstants.COLLECT_FAILED, 5L)));
        when(expenseMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        MeetingExpenseVO vo = result.getRecords().get(0);
        assertEquals("100", vo.getId());
        assertEquals("GAD-ME000001", vo.getExpenseNo());
        assertEquals("2001.00", vo.getAmount());
        assertEquals("FAILED", vo.getGad10CollectStatus());
        assertNull(vo.getLines());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<MeetingExpense>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(expenseMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sqlSegment = wrapperCaptor.getValue().getSqlSegment();
        List<Object> params = Arrays.asList(wrapperCaptor.getValue().getParamNameValuePairs().values().toArray());
        assertTrue(params.contains(1L));
        assertTrue(params.contains(10L));
        assertTrue(params.contains("VENUE"));
        assertTrue(params.contains("CONFIRMED"));
        assertTrue(params.contains("FAILED"));
        assertTrue(sqlSegment.contains("LIKE"));
        verifyNoInteractions(lineMapper);

        when(expenseMapper.selectPage(any(Page.class), any())).thenReturn(null);
        MeetingExpenseQuery emptyQuery = new MeetingExpenseQuery();
        emptyQuery.setCompanyId(1L);
        var empty = service.page(emptyQuery);
        assertEquals(0, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
    }

    private MeetingExpenseUpsertRequest upsertReqWithLines(MeetingExpenseLineRequest... lines) {
        MeetingExpenseUpsertRequest request = upsertReq(10L);
        List<MeetingExpenseLineRequest> list = new ArrayList<>();
        for (MeetingExpenseLineRequest line : lines) {
            list.add(line);
        }
        request.setLines(list);
        return request;
    }

    private MeetingExpenseUpsertRequest upsertReqWithSourceLine(long sourceLineId) {
        MeetingExpenseUpsertRequest request = upsertReq(10L);
        MeetingExpenseLineRequest line = lineReq(1, "场地费", "2001.00");
        line.setSourceServiceLineId(sourceLineId);
        request.setLines(List.of(line));
        return request;
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable executable) {
        ServiceException ex = assertThrows(ServiceException.class, executable);
        assertEquals(expected, ex.getMessage());
    }
}
