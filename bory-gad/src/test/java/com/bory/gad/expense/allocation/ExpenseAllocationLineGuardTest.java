package com.bory.gad.expense.allocation;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import com.bory.gad.expense.allocation.domain.ExpenseAllocation;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationLine;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineReplaceRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationLineRequest;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationLineMapper;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationMapper;
import com.bory.gad.expense.allocation.service.impl.ExpenseAllocationLineServiceImpl;
import com.bory.gad.expense.allocation.service.impl.ExpenseAllocationLineTxService;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationLineVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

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
 * 费用分摊明细守卫：(allocation_id, line_no) 唯一、目标公司必填且允许跨公司承担、
 * 比例 0~1 最多 8 位小数、金额 &gt; 0 且币种一致、仅 DRAFT 分摊单可维护、
 * 草稿明细合计不得超过分摊总额、增改删/整体替换联动 CAS 同步分摊单已分摊与未分摊金额、幂等回放与 CAS 冲突。
 */
class ExpenseAllocationLineGuardTest extends ExpenseAllocationGuardTestBase {

    private ExpenseAllocationLineMapper lineMapper;
    private ExpenseAllocationMapper allocationMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ExpenseAllocationLineServiceImpl service;

    @BeforeEach
    void setUp() {
        lineMapper = mock(ExpenseAllocationLineMapper.class);
        allocationMapper = mock(ExpenseAllocationMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ExpenseAllocationLineTxService realTx = new ExpenseAllocationLineTxService(lineMapper,
                allocationMapper, auditTrail, idempotencyGuard);
        service = new ExpenseAllocationLineServiceImpl(realTx, lineMapper, allocationMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(lineMapper.insert(any(ExpenseAllocationLine.class))).thenAnswer(invocation -> {
            ExpenseAllocationLine entity = invocation.getArgument(0);
            entity.setId(6101L);
            return 1;
        });
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.delete(any())).thenReturn(1);
        when(allocationMapper.update(isNull(), any())).thenReturn(1);
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(1L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(lineMapper.selectById(6101L)).thenReturn(line(6101L, 6001L, 1, "40.000000"));
    }

    private static ExpenseAllocation allocation(long companyId, String status) {
        ExpenseAllocation allocation = new ExpenseAllocation();
        allocation.setId(6001L);
        allocation.setCompanyId(companyId);
        allocation.setAllocationNo("GAD-EAL000001");
        allocation.setCurrencyCode("CNY");
        allocation.setTotalAmount(new BigDecimal("100.000000"));
        allocation.setAllocatedAmount(BigDecimal.ZERO);
        allocation.setRemainingAmount(new BigDecimal("100.000000"));
        allocation.setAllocationStatus(status);
        return allocation;
    }

    private static ExpenseAllocationLine line(long id, long allocationId, int lineNo, String amount) {
        ExpenseAllocationLine line = new ExpenseAllocationLine();
        line.setId(id);
        line.setAllocationId(allocationId);
        line.setLineNo(lineNo);
        line.setTargetCompanyId(2L);
        line.setAllocatedAmount(new BigDecimal(amount));
        line.setCurrencyCode("CNY");
        return line;
    }

    private static ExpenseAllocationLineRequest request() {
        ExpenseAllocationLineRequest request = new ExpenseAllocationLineRequest();
        request.setCompanyId(1L);
        request.setAllocationId(6001L);
        request.setTargetCompanyId(2L);
        request.setAllocatedAmount(new BigDecimal("40"));
        request.setCurrencyCode("cny");
        request.setLineRemark("明细说明");
        return request;
    }

    private static ExpenseAllocationLineReplaceRequest replaceRequest(
            List<ExpenseAllocationLineRequest> items) {
        ExpenseAllocationLineReplaceRequest request = new ExpenseAllocationLineReplaceRequest();
        request.setCompanyId(1L);
        request.setAllocationId(6001L);
        request.setItems(items);
        return request;
    }

    // ------------------------------------------------------------ 新增

    @Test
    void add_autoLineNumberCrossCompanyAllowedAndSyncAllocationAmounts() {
        String id = service.add(request(), "k");
        assertEquals("6101", id);
        ArgumentCaptor<ExpenseAllocationLine> lineCaptor =
                ArgumentCaptor.forClass(ExpenseAllocationLine.class);
        verify(lineMapper).insert(lineCaptor.capture());
        ExpenseAllocationLine saved = lineCaptor.getValue();
        assertEquals(6001L, saved.getAllocationId());
        assertEquals(1, saved.getLineNo());
        assertEquals(2L, saved.getTargetCompanyId());
        assertEquals("CNY", saved.getCurrencyCode());
        ArgumentCaptor<LambdaUpdateWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(allocationMapper).update(isNull(), wrapperCaptor.capture());
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("40")));
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("60.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_LINE),
                eq(6101L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(ExpenseAllocationConstants.ACTION_ADD), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseAllocationConstants.BIZ_ALLOCATION_LINE),
                eq("k"), anyString(), eq(6101L), eq(1L), eq(2L));
    }

    @Test
    void add_rejectsNonDraftAllocation() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(1L, "CONFIRMED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request(), "k"));
        assertEquals("仅草稿(DRAFT)状态的分摊单允许维护明细，当前状态：CONFIRMED", ex.getMessage());
        verify(lineMapper, never()).insert(any(ExpenseAllocationLine.class));
    }

    @Test
    void add_rejectsMissingTargetCompany() {
        ExpenseAllocationLineRequest request = request();
        request.setTargetCompanyId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("承担公司ID不能为空", ex.getMessage());
    }

    @Test
    void add_rejectsZeroAmount() {
        ExpenseAllocationLineRequest request = request();
        request.setAllocatedAmount(BigDecimal.ZERO);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("分摊金额必须大于 0", ex.getMessage());
    }

    @Test
    void add_rejectsRatioAboveOne() {
        ExpenseAllocationLineRequest request = request();
        request.setAllocationRatio(new BigDecimal("1.1"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("分摊比例必须在 0 到 1 之间", ex.getMessage());
    }

    @Test
    void add_rejectsRatioScaleOverEightDecimals() {
        ExpenseAllocationLineRequest request = request();
        request.setAllocationRatio(new BigDecimal("0.123456789"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("分摊比例小数位超长，最多 8 位", ex.getMessage());
    }

    @Test
    void add_rejectsNegativeBasisValue() {
        ExpenseAllocationLineRequest request = request();
        request.setAllocationBasisValue(new BigDecimal("-1"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("分摊依据数值不能为负数", ex.getMessage());
    }

    @Test
    void add_rejectsCurrencyMismatchWithAllocation() {
        ExpenseAllocationLineRequest request = request();
        request.setCurrencyCode("USD");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("分摊明细币种必须与分摊单币种一致", ex.getMessage());
    }

    @Test
    void add_rejectsDuplicateLineNumber() {
        when(lineMapper.selectList(any())).thenReturn(List.of(line(6109L, 6001L, 1, "10")));
        ExpenseAllocationLineRequest request = request();
        request.setLineNo(1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("分摊明细行号已存在：1", ex.getMessage());
    }

    @Test
    void add_rejectsNonPositiveLineNumber() {
        ExpenseAllocationLineRequest request = request();
        request.setLineNo(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("行号必须为正整数", ex.getMessage());
    }

    @Test
    void add_rejectsLinesSumExceedingAllocationTotal() {
        when(lineMapper.selectList(any())).thenReturn(List.of(line(6109L, 6001L, 1, "80.000000")));
        ExpenseAllocationLineRequest request = request();
        request.setAllocatedAmount(new BigDecimal("30"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request, "k"));
        assertEquals("明细分摊金额合计(110.000000)不得超过分摊总额(100.000000)", ex.getMessage());
        verify(lineMapper, never()).insert(any(ExpenseAllocationLine.class));
    }

    @Test
    void add_allowsLinesSumEqualToAllocationTotal() {
        when(lineMapper.selectList(any())).thenReturn(List.of(line(6109L, 6001L, 1, "60.000000")));
        assertEquals("6101", service.add(request(), "k"));
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(allocationMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("0.000000")));
    }

    @Test
    void add_rejectsAllocationOfOtherCompany() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(2L, "DRAFT"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request(), "k"));
        assertEquals("费用分摊单不存在或无权访问", ex.getMessage());
    }

    @Test
    void add_translatesDuplicateKeyException() {
        when(lineMapper.insert(any(ExpenseAllocationLine.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request(), "k"));
        assertEquals("分摊明细行号已存在", ex.getMessage());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void add_idempotencyReplayReturnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6101L);
        assertEquals("6101", service.add(request(), "k"));
        verify(lineMapper, never()).insert(any(ExpenseAllocationLine.class));
        verify(allocationMapper, never()).update(isNull(), any());
    }

    @Test
    void add_casConflictOnAllocationSyncThrows() {
        when(allocationMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.add(request(), "k"));
        assertEquals("费用分摊单已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(409, ex.getCode());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(),
                any(), any());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNonDraftAllocation() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(1L, "CONFIRMED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6101L, request(), "k"));
        assertEquals("仅草稿(DRAFT)状态的分摊单允许维护明细，当前状态：CONFIRMED", ex.getMessage());
    }

    @Test
    void update_rejectsAllocationChange() {
        ExpenseAllocationLineRequest request = request();
        request.setAllocationId(6002L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6101L, request, "k"));
        assertEquals("分摊明细所属分摊单不允许修改", ex.getMessage());
    }

    @Test
    void update_rejectsLineNumberChange() {
        ExpenseAllocationLineRequest request = request();
        request.setLineNo(2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6101L, request, "k"));
        assertEquals("分摊明细行号不允许修改", ex.getMessage());
    }

    @Test
    void update_rejectsLinesSumExceedingTotalExcludingSelf() {
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "40.000000"),
                line(6102L, 6001L, 2, "80.000000")));
        ExpenseAllocationLineRequest request = request();
        request.setAllocatedAmount(new BigDecimal("30"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(6101L, request, "k"));
        assertEquals("明细分摊金额合计(110.000000)不得超过分摊总额(100.000000)", ex.getMessage());
        verify(lineMapper, never()).update(isNull(), any());
    }

    @Test
    void update_recomputesSumExcludingSelfAndSyncsAllocation() {
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "40.000000"),
                line(6102L, 6001L, 2, "30.000000")));
        ExpenseAllocationLineRequest request = request();
        request.setAllocatedAmount(new BigDecimal("70"));
        request.setAllocationRatio(new BigDecimal("0.7"));
        service.update(6101L, request, "k");
        ArgumentCaptor<LambdaUpdateWrapper> lineCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(lineMapper).update(isNull(), lineCaptor.capture());
        assertTrue(lineCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("70")));
        assertTrue(lineCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("0.7")));
        ArgumentCaptor<LambdaUpdateWrapper> allocationCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(allocationMapper).update(isNull(), allocationCaptor.capture());
        assertTrue(allocationCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("100.000000")));
        assertTrue(allocationCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("0.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_LINE),
                eq(6101L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(ExpenseAllocationConstants.ACTION_UPDATE), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseAllocationConstants.BIZ_ALLOCATION_LINE),
                eq("k"), anyString(), eq(6101L), eq(1L), eq(2L));
    }

    @Test
    void update_idempotencyReplaySkipsWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6101L);
        service.update(6101L, request(), "k");
        verify(lineMapper, never()).selectById(any());
        verify(lineMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 删除

    @Test
    void delete_removesLineAndSyncsReducedAmounts() {
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6101L, 6001L, 1, "40.000000"),
                line(6102L, 6001L, 2, "20.000000")));
        service.delete(1L, 6101L, "k");
        verify(lineMapper).delete(any());
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(allocationMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("20.000000")));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("80.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_LINE),
                eq(6101L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(ExpenseAllocationConstants.ACTION_DELETE), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(ExpenseAllocationConstants.BIZ_ALLOCATION_LINE),
                eq("k"), anyString(), eq(6101L), eq(1L), eq(2L));
    }

    @Test
    void delete_rejectsNonDraftAllocation() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(1L, "CANCELLED"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.delete(1L, 6101L, "k"));
        assertEquals("仅草稿(DRAFT)状态的分摊单允许维护明细，当前状态：CANCELLED", ex.getMessage());
        verify(lineMapper, never()).delete(any());
    }

    @Test
    void delete_lineCasConflictThrows() {
        when(lineMapper.delete(any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.delete(1L, 6101L, "k"));
        assertEquals("费用分摊明细已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(allocationMapper, never()).update(isNull(), any());
    }

    @Test
    void delete_rejectsMissingLine() {
        when(lineMapper.selectById(6101L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.delete(1L, 6101L, "k"));
        assertEquals("费用分摊明细不存在或无权访问", ex.getMessage());
    }

    @Test
    void delete_idempotencyReplaySkipsWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6101L);
        service.delete(1L, 6101L, "k");
        verify(lineMapper, never()).delete(any());
    }

    // ------------------------------------------------------------ 整体替换

    @Test
    void replace_assignsSequentialLineNumbersAndSyncsAmounts() {
        AtomicInteger seq = new AtomicInteger(0);
        when(lineMapper.insert(any(ExpenseAllocationLine.class))).thenAnswer(invocation -> {
            ExpenseAllocationLine entity = invocation.getArgument(0);
            entity.setId(6110L + seq.incrementAndGet());
            return 1;
        });
        ExpenseAllocationLineRequest first = request();
        ExpenseAllocationLineRequest second = request();
        second.setTargetCompanyId(3L);
        second.setAllocatedAmount(new BigDecimal("60"));
        int count = service.replace(replaceRequest(List.of(first, second)), "k");
        assertEquals(2, count);
        verify(lineMapper).delete(any());
        ArgumentCaptor<ExpenseAllocationLine> captor =
                ArgumentCaptor.forClass(ExpenseAllocationLine.class);
        verify(lineMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        List<ExpenseAllocationLine> inserted = captor.getAllValues();
        assertEquals(1, inserted.get(0).getLineNo());
        assertEquals(2, inserted.get(1).getLineNo());
        assertEquals(3L, inserted.get(1).getTargetCompanyId());
        ArgumentCaptor<LambdaUpdateWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(allocationMapper).update(isNull(), wrapperCaptor.capture());
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("100")));
        assertTrue(wrapperCaptor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("0.000000")));
        verify(auditTrail).logStatus(eq(1L), eq(ExpenseAllocationConstants.BIZ_ALLOCATION_LINE),
                eq(6001L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("DRAFT"),
                eq(ExpenseAllocationConstants.ACTION_REPLACE), eq(operator), anyString());
    }

    @Test
    void replace_emptyItemsClearsLinesAndResetsAllocationAmounts() {
        int count = service.replace(replaceRequest(Collections.emptyList()), "k");
        assertEquals(0, count);
        verify(lineMapper).delete(any());
        verify(lineMapper, never()).insert(any(ExpenseAllocationLine.class));
        ArgumentCaptor<LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(allocationMapper).update(isNull(), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue(BigDecimal.ZERO));
        assertTrue(captor.getValue().getParamNameValuePairs()
                .containsValue(new BigDecimal("100.000000")));
    }

    @Test
    void replace_rejectsSumExceedingTotal() {
        ExpenseAllocationLineRequest first = request();
        first.setAllocatedAmount(new BigDecimal("101"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(List.of(first)), "k"));
        assertEquals("明细分摊金额合计(101)不得超过分摊总额(100.000000)", ex.getMessage());
        verify(lineMapper, never()).delete(any());
    }

    @Test
    void replace_rejectsNonDraftAllocation() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(1L, "CONFIRMED"));
        ExpenseAllocationLineRequest first = request();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(List.of(first)), "k"));
        assertEquals("仅草稿(DRAFT)状态的分摊单允许维护明细，当前状态：CONFIRMED", ex.getMessage());
        verify(lineMapper, never()).delete(any());
    }

    @Test
    void replace_rejectsNullItem() {
        List<ExpenseAllocationLineRequest> items = new ArrayList<>();
        items.add(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(items), "k"));
        assertEquals("分摊明细行不能为空", ex.getMessage());
    }

    @Test
    void replace_rejectsTooManyItems() {
        ExpenseAllocationLineRequest item = request();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replace(replaceRequest(Collections.nCopies(201, item)), "k"));
        assertEquals("分摊明细行过多，最多 200 行", ex.getMessage());
    }

    @Test
    void replace_idempotencyReplayReturnsItemCountWithoutWrite() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6001L);
        int count = service.replace(replaceRequest(List.of(request(), request())), "k");
        assertEquals(2, count);
        verify(lineMapper, never()).delete(any());
        verify(allocationMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsAllocationOfOtherCompany() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(2L, "DRAFT"));
        ExpenseAllocationLineQuery query = new ExpenseAllocationLineQuery();
        query.setCompanyId(1L);
        query.setAllocationId(6001L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("费用分摊单不存在或无权访问", ex.getMessage());
    }

    @Test
    void detail_companyIsolationRejected() {
        when(allocationMapper.selectById(6001L)).thenReturn(allocation(2L, "DRAFT"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 6101L));
        assertEquals("费用分摊单不存在或无权访问", ex.getMessage());
    }

    @Test
    void detail_returnsLineWhenAccessible() {
        ExpenseAllocationLineVO vo = service.detail(1L, 6101L);
        assertEquals("6101", vo.getId());
        assertEquals("6001", vo.getAllocationId());
        assertEquals("40.000000", vo.getAllocatedAmount());
    }
}
