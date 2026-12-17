package com.bory.gad.canteen.meal;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.domain.CanteenMealReversal;
import com.bory.gad.canteen.meal.dto.CanteenMealReversalCreateRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealReversalQuery;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealReversalMapper;
import com.bory.gad.canteen.meal.service.impl.CanteenMealReversalServiceImpl;
import com.bory.gad.canteen.meal.service.impl.CanteenMealReversalTxService;
import com.bory.gad.canteen.meal.vo.CanteenMealReversalVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 冲销守卫：仅 NORMAL 记录可冲销、金额（0，原始金额]、币种一致、确认人不得为申请人/原制单人、防重复冲销。 */
class CanteenMealReversalGuardTest extends CanteenMealGuardTestBase {

    private CanteenMealReversalTxService txService;
    private CanteenMealReversalMapper reversalMapper;
    private CanteenMealRecordMapper recordMapper;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private CanteenMealReversalServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenMealReversalTxService.class);
        reversalMapper = mock(CanteenMealReversalMapper.class);
        recordMapper = mock(CanteenMealRecordMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenMealReversalServiceImpl(txService, reversalMapper, recordMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(null);
        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "NORMAL"));
        when(txService.create(any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(900L);
    }

    private static CanteenMealRecord record(Long id, Long companyId, String status) {
        CanteenMealRecord record = new CanteenMealRecord();
        record.setId(id);
        record.setCompanyId(companyId);
        record.setMealRecordNo("GAD-CMR000001");
        record.setCanteenId(10L);
        record.setMealPeriodId(2L);
        record.setEmployeeId(100L);
        record.setEmployeeName("张三");
        record.setDinerType("EMPLOYEE");
        record.setMealMethod("DINE_IN");
        record.setMealAt(LocalDateTime.of(2026, 12, 17, 12, 0, 0));
        record.setQuantity(new BigDecimal("1"));
        record.setGrossAmount(new BigDecimal("20.00"));
        record.setSubsidyAmount(new BigDecimal("5.00"));
        record.setPayableAmount(new BigDecimal("15.00"));
        record.setCurrencyCode("CNY");
        record.setRecordSource("MANUAL");
        record.setRecordStatus(status);
        record.setRecordedBy(8L);
        record.setRecordedAt(LocalDateTime.of(2026, 12, 17, 12, 1, 0));
        return record;
    }

    private static CanteenMealReversalCreateRequest createRequest() {
        CanteenMealReversalCreateRequest request = new CanteenMealReversalCreateRequest();
        request.setCompanyId(1L);
        request.setMealRecordId(700L);
        request.setReversalAmount(new BigDecimal("20"));
        request.setCurrencyCode("cny");
        request.setReversalReason(" 重复记账 ");
        request.setConfirmedBy(3L);
        return request;
    }

    private static CanteenMealReversal reversal(Long id, Long companyId) {
        CanteenMealReversal reversal = new CanteenMealReversal();
        reversal.setId(id);
        reversal.setCompanyId(companyId);
        reversal.setReversalNo("GAD-CRV000001");
        reversal.setMealRecordId(700L);
        reversal.setReversalAmount(new BigDecimal("20.00"));
        reversal.setCurrencyCode("CNY");
        reversal.setReversalReason("重复记账");
        reversal.setReversalStatus("CONFIRMED");
        reversal.setConfirmedBy(3L);
        reversal.setConfirmedAt(LocalDateTime.of(2026, 12, 17, 12, 10, 0));
        reversal.setCreatedBy(2L);
        reversal.setCreatedAt(LocalDateTime.of(2026, 12, 17, 12, 9, 0));
        return reversal;
    }

    @Test
    void create_createsConfirmedReversalWithSnapshotsAndDelegates() {
        CanteenMealRecord record = record(700L, 1L, "NORMAL");
        when(recordMapper.selectById(700L)).thenReturn(record);
        CanteenMealReversalCreateRequest request = createRequest();

        String result = service.create(request, "k");

        assertEquals("900", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenMealReversal> reversalCaptor = ArgumentCaptor.forClass(CanteenMealReversal.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(reversalCaptor.capture(), same(record), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenMealConstants.DEFAULT_REVERSE_REASON), same(operator),
                eq("k"), any());
        CanteenMealReversal saved = reversalCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(700L, saved.getMealRecordId());
        assertEquals(new BigDecimal("20.00"), saved.getReversalAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("重复记账", saved.getReversalReason());
        assertEquals("CONFIRMED", saved.getReversalStatus());
        assertEquals(3L, saved.getConfirmedBy());
        assertEquals(2L, saved.getCreatedBy());
        assertNull(saved.getReversalNo());
        assertTrue(beforeCaptor.getValue().contains("\"recordStatus\":\"NORMAL\""));
        assertTrue(beforeCaptor.getValue().contains("\"id\":700"));
        assertTrue(afterCaptor.getValue().contains("\"recordStatus\":\"REVERSED\""));
        assertTrue(afterCaptor.getValue().contains("\"id\":700"));
        assertEquals("NORMAL", record.getRecordStatus());
    }

    @Test
    void create_defaultsCurrencyFromRecordAndAllowsPartialReversal() {
        CanteenMealReversalCreateRequest request = createRequest();
        request.setCurrencyCode(null);
        request.setReversalAmount(new BigDecimal("5.5"));
        request.setConfirmedBy(9L);
        setOperator(4L);

        String result = service.create(request, "k");

        assertEquals("900", result);
        verify(companyScopeResolver).assertWritable(4L, 1L);
        ArgumentCaptor<CanteenMealReversal> reversalCaptor = ArgumentCaptor.forClass(CanteenMealReversal.class);
        verify(txService).create(reversalCaptor.capture(), any(), any(), any(), any(), same(operator), eq("k"),
                any());
        CanteenMealReversal saved = reversalCaptor.getValue();
        assertEquals(new BigDecimal("5.50"), saved.getReversalAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(9L, saved.getConfirmedBy());
        assertEquals(4L, saved.getCreatedBy());
    }

    @Test
    void create_rejectsNullRequestMissingCompanyRecordIdAndInvalidAmount() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.create(null, "k")).getMessage());

        CanteenMealReversalCreateRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.create(noCompany, "k")).getMessage());

        CanteenMealReversalCreateRequest noRecord = createRequest();
        noRecord.setMealRecordId(null);
        assertEquals("就餐记录ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(noRecord, "k")).getMessage());

        CanteenMealReversalCreateRequest noAmount = createRequest();
        noAmount.setReversalAmount(null);
        assertEquals("冲销金额不能为空",
                assertThrows(ServiceException.class, () -> service.create(noAmount, "k")).getMessage());

        CanteenMealReversalCreateRequest negativeAmount = createRequest();
        negativeAmount.setReversalAmount(new BigDecimal("-1"));
        assertEquals("冲销金额不能为负数",
                assertThrows(ServiceException.class, () -> service.create(negativeAmount, "k")).getMessage());

        CanteenMealReversalCreateRequest zeroAmount = createRequest();
        zeroAmount.setReversalAmount(BigDecimal.ZERO);
        assertEquals("冲销金额必须大于 0",
                assertThrows(ServiceException.class, () -> service.create(zeroAmount, "k")).getMessage());

        CanteenMealReversalCreateRequest scaleAmount = createRequest();
        scaleAmount.setReversalAmount(new BigDecimal("1.234"));
        assertEquals("冲销金额最多保留 2 位小数",
                assertThrows(ServiceException.class, () -> service.create(scaleAmount, "k")).getMessage());

        CanteenMealReversalCreateRequest noReason = createRequest();
        noReason.setReversalReason("  ");
        assertEquals("冲销原因不能为空",
                assertThrows(ServiceException.class, () -> service.create(noReason, "k")).getMessage());

        verify(txService, never()).create(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsInvalidStatusAndConfirmedBy() {
        CanteenMealReversalCreateRequest pending = createRequest();
        pending.setReversalStatus("PENDING");
        assertEquals("冲销状态不正确：PENDING",
                assertThrows(ServiceException.class, () -> service.create(pending, "k")).getMessage());

        CanteenMealReversalCreateRequest draft = createRequest();
        draft.setReversalStatus("DRAFT");
        assertEquals("冲销记录新建状态仅支持 CONFIRMED",
                assertThrows(ServiceException.class, () -> service.create(draft, "k")).getMessage());

        CanteenMealReversalCreateRequest badStatus = createRequest();
        badStatus.setReversalStatus("BAD");
        assertEquals("冲销状态不正确：BAD",
                assertThrows(ServiceException.class, () -> service.create(badStatus, "k")).getMessage());

        CanteenMealReversalCreateRequest noConfirmer = createRequest();
        noConfirmer.setConfirmedBy(null);
        assertEquals("确认人ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(noConfirmer, "k")).getMessage());

        CanteenMealReversalCreateRequest zeroConfirmer = createRequest();
        zeroConfirmer.setConfirmedBy(0L);
        assertEquals("确认人ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(zeroConfirmer, "k")).getMessage());

        CanteenMealReversalCreateRequest selfConfirm = createRequest();
        selfConfirm.setConfirmedBy(2L);
        assertEquals("确认人不得为申请人本人",
                assertThrows(ServiceException.class, () -> service.create(selfConfirm, "k")).getMessage());
        verify(recordMapper, never()).selectById(any());

        setOperator(4L);
        CanteenMealReversalCreateRequest originalRecorder = createRequest();
        originalRecorder.setConfirmedBy(8L);
        assertEquals("确认人不得为原就餐记录制单人",
                assertThrows(ServiceException.class, () -> service.create(originalRecorder, "k")).getMessage());

        verify(txService, never()).create(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsInaccessibleRecordAndDisallowedStates() {
        CanteenMealReversalCreateRequest request = createRequest();

        when(recordMapper.selectById(700L)).thenReturn(null);
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 9L, "NORMAL"));
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "REVERSED"));
        assertEquals("就餐记录已冲销，不允许重复冲销",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "VOID"));
        assertEquals("已作废的就餐记录不允许冲销",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "LOCKED"));
        assertEquals("仅正常状态就餐记录允许冲销",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());

        verify(txService, never()).create(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsAmountOverGrossAndCurrencyMismatch() {
        CanteenMealReversalCreateRequest over = createRequest();
        over.setReversalAmount(new BigDecimal("20.01"));
        assertEquals("冲销金额不得超过原就餐记录原始金额",
                assertThrows(ServiceException.class, () -> service.create(over, "k")).getMessage());

        CanteenMealReversalCreateRequest usd = createRequest();
        usd.setCurrencyCode("USD");
        assertEquals("冲销币种必须与就餐记录一致",
                assertThrows(ServiceException.class, () -> service.create(usd, "k")).getMessage());

        verify(txService, never()).create(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(900L);

        assertEquals("900", service.create(createRequest(), "k"));

        verify(recordMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void pageAndDetail_guardFiltersAndConvert() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> service.page(null)).getMessage());

        CanteenMealReversalQuery noCompany = new CanteenMealReversalQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.page(noCompany)).getMessage());

        CanteenMealReversalQuery badStatus = new CanteenMealReversalQuery();
        badStatus.setCompanyId(1L);
        badStatus.setReversalStatus("BAD");
        assertEquals("冲销状态不正确：BAD",
                assertThrows(ServiceException.class, () -> service.page(badStatus)).getMessage());

        CanteenMealReversalQuery query = new CanteenMealReversalQuery();
        query.setCompanyId(1L);
        query.setMealRecordId(700L);
        query.setReversalStatus(" confirmed ");
        query.setKeyword(" 重复 ");
        Page<CanteenMealReversal> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(reversal(900L, 1L)));
        when(reversalMapper.selectPage(any(), any())).thenReturn(source);

        Page<?> result = (Page<?>) service.page(query);

        assertEquals(1L, result.getTotal());
        CanteenMealReversalVO vo = (CanteenMealReversalVO) result.getRecords().get(0);
        assertEquals("900", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-CRV000001", vo.getReversalNo());
        assertEquals("700", vo.getMealRecordId());
        assertEquals("20.00", vo.getReversalAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertEquals("重复记账", vo.getReversalReason());
        assertEquals("CONFIRMED", vo.getReversalStatus());
        assertEquals("3", vo.getConfirmedBy());
        assertEquals("2026-12-17 12:10:00", vo.getConfirmedAt());
        assertEquals("2", vo.getCreatedBy());
        assertEquals("2026-12-17 12:09:00", vo.getCreatedAt());

        when(reversalMapper.selectPage(any(), any())).thenReturn(null);
        Page<?> empty = (Page<?>) service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());

        when(reversalMapper.selectById(900L)).thenReturn(reversal(900L, 1L));
        CanteenMealReversalVO detail = service.detail(1L, 900L);
        assertEquals("900", detail.getId());
        assertEquals("20.00", detail.getReversalAmount());
        assertEquals("GAD-CRV000001", detail.getReversalNo());

        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.detail(null, 900L)).getMessage());
        assertEquals("冲销记录ID不能为空",
                assertThrows(ServiceException.class, () -> service.detail(1L, null)).getMessage());
        when(reversalMapper.selectById(900L)).thenReturn(null);
        assertEquals("冲销记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 900L)).getMessage());
        when(reversalMapper.selectById(900L)).thenReturn(reversal(900L, 9L));
        assertEquals("冲销记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 900L)).getMessage());
    }
}
