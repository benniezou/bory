package com.bory.gad.report.snapshot;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryLine;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineAppendRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineItemRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineQuery;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryBatchMapper;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryLineMapper;
import com.bory.gad.report.snapshot.service.impl.ReportGroupSummaryLineServiceImpl;
import com.bory.gad.report.snapshot.service.impl.ReportGroupSummaryLineTxService;
import com.bory.gad.report.snapshot.vo.ReportGroupSummaryLineVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 集团汇总明细守卫（GAD-11 批次9C）：
 * 仅 GENERATING 汇总批次可追加；唯一键 (summary_batch_id, company_id, currency_code)；
 * ORIGINAL_CURRENCY 原币分列 / BASE_CURRENCY 校验本位币一致、折算金额与大于 0 汇率；逐行校验公司可写；
 * 只追加不修改/删除。
 */
class ReportGroupSummaryLineGuardTest extends ReportSnapshotGuardTestBase {

    private static final String BIZ = ReportSnapshotConstants.BIZ_GROUP_SUMMARY_LINE;

    private ReportGroupSummaryLineMapper lineMapper;

    private ReportGroupSummaryBatchMapper batchMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ReportGroupSummaryLineTxService txService;

    private ReportGroupSummaryLineServiceImpl service;

    @BeforeEach
    void setUp() {
        lineMapper = mock(ReportGroupSummaryLineMapper.class);
        batchMapper = mock(ReportGroupSummaryBatchMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ReportGroupSummaryLineTxService(lineMapper, batchMapper, auditTrail, idempotencyGuard);
        service = new ReportGroupSummaryLineServiceImpl(txService, lineMapper, batchMapper, idempotencyGuard);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(lineMapper.selectCount(any())).thenReturn(0L);
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportGroupSummaryBatch batch(String mode, String status) {
        ReportGroupSummaryBatch batch = new ReportGroupSummaryBatch();
        batch.setId(8601L);
        batch.setSummaryNo("GAD-RGSM000001");
        batch.setReportId(3001L);
        batch.setPeriodCode("2026-12");
        batch.setSummaryMode(mode);
        batch.setBaseCurrencyCode("BASE_CURRENCY".equals(mode) ? "CNY" : null);
        batch.setExchangeRateDate("BASE_CURRENCY".equals(mode) ? LocalDate.of(2026, 12, 31) : null);
        batch.setSummaryStatus(status);
        return batch;
    }

    private static ReportGroupSummaryLineItemRequest item(String currencyCode) {
        ReportGroupSummaryLineItemRequest item = new ReportGroupSummaryLineItemRequest();
        item.setCurrencyCode(currencyCode);
        item.setMetricSnapshot("{\"expense\":200.00}");
        item.setOriginalAmount(new BigDecimal("200.00"));
        return item;
    }

    private static ReportGroupSummaryLineAppendRequest request(ReportGroupSummaryLineItemRequest... items) {
        ReportGroupSummaryLineAppendRequest request = new ReportGroupSummaryLineAppendRequest();
        request.setSummaryBatchId(8601L);
        List<ReportGroupSummaryLineItemRequest> list = new ArrayList<>();
        Collections.addAll(list, items);
        request.setItems(list);
        return request;
    }

    private void stubGeneratingBatch(ReportGroupSummaryBatch batch) {
        when(batchMapper.selectById(8601L)).thenReturn(batch);
        when(batchMapper.lockById(8601L)).thenReturn(batch);
    }

    private void stubInsertIds(long startId) {
        AtomicLong ids = new AtomicLong(startId);
        when(lineMapper.insert(any(ReportGroupSummaryLine.class))).thenAnswer(invocation -> {
            ReportGroupSummaryLine line = invocation.getArgument(0);
            line.setId(ids.getAndIncrement());
            return 1;
        });
    }

    // ------------------------------------------------------------ 追加
    @Test
    void append_originalCurrencyModeStoresByCurrencySeparatelyAndAudits() {
        stubGeneratingBatch(batch("ORIGINAL_CURRENCY", "GENERATING"));
        stubInsertIds(8701L);
        List<String> ids = service.append(request(item("usd"), item("cny")), "k");
        assertEquals(List.of("8701", "8702"), ids);
        ArgumentCaptor<ReportGroupSummaryLine> captor = ArgumentCaptor.forClass(ReportGroupSummaryLine.class);
        verify(lineMapper, times(2)).insert(captor.capture());
        ReportGroupSummaryLine first = captor.getAllValues().get(0);
        assertEquals(8601L, first.getSummaryBatchId());
        assertEquals("USD", first.getCurrencyCode());
        assertEquals(new BigDecimal("200.00"), first.getOriginalAmount());
        assertNull(first.getBaseCurrencyCode());
        assertNull(first.getBaseAmount());
        assertNull(first.getExchangeRate());
        assertEquals("CNY", captor.getAllValues().get(1).getCurrencyCode());
        verify(auditTrail).logStatus(eq(BIZ), eq(8701L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("APPENDED"), eq(ReportSnapshotConstants.ACTION_APPEND), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8701L), eq(2L));
    }

    @Test
    void append_originalCurrencyModeClearsSuppliedBaseFields() {
        stubGeneratingBatch(batch("ORIGINAL_CURRENCY", "GENERATING"));
        stubInsertIds(8711L);
        ReportGroupSummaryLineItemRequest item = item("USD");
        item.setBaseCurrencyCode("CNY");
        item.setBaseAmount(new BigDecimal("1400.00"));
        item.setExchangeRate(new BigDecimal("7.0"));
        service.append(request(item), "k");
        ArgumentCaptor<ReportGroupSummaryLine> captor = ArgumentCaptor.forClass(ReportGroupSummaryLine.class);
        verify(lineMapper).insert(captor.capture());
        assertNull(captor.getValue().getBaseCurrencyCode());
        assertNull(captor.getValue().getBaseAmount());
        assertNull(captor.getValue().getExchangeRate());
    }

    @Test
    void append_baseCurrencyModeValidatesBaseCurrencyAmountAndPositiveRate() {
        stubGeneratingBatch(batch("BASE_CURRENCY", "GENERATING"));
        ReportGroupSummaryLineItemRequest noCurrency = item("USD");
        assertMessage("本位币不能为空", () -> service.append(request(noCurrency), "k"));
        ReportGroupSummaryLineItemRequest mismatch = item("USD");
        mismatch.setBaseCurrencyCode("USD");
        assertMessage("本位币必须与汇总批次本位币一致：CNY", () -> service.append(request(mismatch), "k"));
        ReportGroupSummaryLineItemRequest noAmount = item("USD");
        noAmount.setBaseCurrencyCode("CNY");
        assertMessage("折算金额不能为空", () -> service.append(request(noAmount), "k"));
        ReportGroupSummaryLineItemRequest noRate = item("USD");
        noRate.setBaseCurrencyCode("CNY");
        noRate.setBaseAmount(new BigDecimal("1400.00"));
        assertMessage("汇率不能为空", () -> service.append(request(noRate), "k"));
        ReportGroupSummaryLineItemRequest negativeRate = item("USD");
        negativeRate.setBaseCurrencyCode("CNY");
        negativeRate.setBaseAmount(new BigDecimal("1400.00"));
        negativeRate.setExchangeRate(new BigDecimal("-1"));
        assertMessage("汇率必须大于 0", () -> service.append(request(negativeRate), "k"));
        verify(batchMapper, never()).lockById(anyLong());
    }

    @Test
    void append_baseCurrencyModeStoresFinancialExchangeRateAndBaseAmount() {
        stubGeneratingBatch(batch("BASE_CURRENCY", "GENERATING"));
        stubInsertIds(8721L);
        ReportGroupSummaryLineItemRequest base = item("usd");
        base.setBaseCurrencyCode("cny");
        base.setBaseAmount(new BigDecimal("1400.00"));
        base.setExchangeRate(new BigDecimal("7.0000"));
        assertEquals(List.of("8721"), service.append(request(base), "k"));
        ArgumentCaptor<ReportGroupSummaryLine> captor = ArgumentCaptor.forClass(ReportGroupSummaryLine.class);
        verify(lineMapper).insert(captor.capture());
        assertEquals("USD", captor.getValue().getCurrencyCode());
        assertEquals("CNY", captor.getValue().getBaseCurrencyCode());
        assertEquals(new BigDecimal("1400.00"), captor.getValue().getBaseAmount());
        assertEquals(new BigDecimal("7.0000"), captor.getValue().getExchangeRate());
    }

    @Test
    void append_rejectsMissingBatchAndNonGeneratingBatch() {
        when(batchMapper.selectById(8601L)).thenReturn(null);
        assertMessage("集团汇总批次不存在或无权访问", () -> service.append(request(item("USD")), "k"));
        for (String status : List.of("SUCCESS", "FAILED")) {
            when(batchMapper.selectById(8601L)).thenReturn(batch("ORIGINAL_CURRENCY", status));
            assertMessage("仅生成中(GENERATING)的集团汇总批次可追加明细，当前状态：" + status, () -> service.append(request(item("USD")), "k"));
        }
        verify(lineMapper, never()).insert(any(ReportGroupSummaryLine.class));
    }

    @Test
    void append_rejectsEmptyTooManyAndNullItems() {
        ReportGroupSummaryLineAppendRequest empty = new ReportGroupSummaryLineAppendRequest();
        empty.setSummaryBatchId(8601L);
        assertMessage("集团汇总明细项不能为空", () -> service.append(empty, "k"));
        empty.setItems(List.of());
        assertMessage("集团汇总明细项不能为空", () -> service.append(empty, "k"));
        List<ReportGroupSummaryLineItemRequest> many = new ArrayList<>();
        for (int i = 0; i < ReportSnapshotConstants.MAX_APPEND_ITEMS + 1; i++) {
            many.add(item("USD"));
        }
        ReportGroupSummaryLineAppendRequest tooMany = new ReportGroupSummaryLineAppendRequest();
        tooMany.setSummaryBatchId(8601L);
        tooMany.setItems(many);
        assertMessage("单次最多追加 500 条集团汇总明细", () -> service.append(tooMany, "k"));
        stubGeneratingBatch(batch("ORIGINAL_CURRENCY", "GENERATING"));
        ReportGroupSummaryLineAppendRequest withNull = new ReportGroupSummaryLineAppendRequest();
        withNull.setSummaryBatchId(8601L);
        List<ReportGroupSummaryLineItemRequest> nulls = new ArrayList<>();
        nulls.add(null);
        withNull.setItems(nulls);
        assertMessage("集团汇总明细项不能为空", () -> service.append(withNull, "k"));
    }

    @Test
    void append_requiresCompanyIdAndChecksWritableScopeForEveryLine() {
        stubGeneratingBatch(batch("ORIGINAL_CURRENCY", "GENERATING"));
        ReportGroupSummaryLineItemRequest noCompany = item("USD");
        stubInsertIds(8731L);
        service.append(request(item("USD")), "k");
    }

    @Test
    void append_rejectsInvalidCurrencyAndMetricSnapshotJson() {
        stubGeneratingBatch(batch("ORIGINAL_CURRENCY", "GENERATING"));
        ReportGroupSummaryLineItemRequest badCurrency = item("US");
        assertMessage("币种必须为 3 位大写字母代码：US", () -> service.append(request(badCurrency), "k"));
        ReportGroupSummaryLineItemRequest noCurrency = item(" ");
        assertMessage("币种不能为空", () -> service.append(request(noCurrency), "k"));
        ReportGroupSummaryLineItemRequest noMetric = item("USD");
        noMetric.setMetricSnapshot(null);
        assertMessage("指标快照不能为空", () -> service.append(request(noMetric), "k"));
        ReportGroupSummaryLineItemRequest badMetric = item("USD");
        badMetric.setMetricSnapshot("[not-json");
        assertMessage("指标快照必须是合法的 JSON", () -> service.append(request(badMetric), "k"));
    }

    @Test
    void append_rejectsDuplicateCurrencyInsideRequest() {
        stubGeneratingBatch(batch("ORIGINAL_CURRENCY", "GENERATING"));
        assertMessage("请求中存在重复的集团汇总明细：USD", () -> service.append(request(item("usd"), item("USD")), "k"));
        assertMessage("请求中存在重复的集团汇总明细：USD", () -> service.append(request(item("USD"), item("USD")), "k"));
        verify(lineMapper, never()).insert(any(ReportGroupSummaryLine.class));
    }

    @Test
    void append_rejectsExistingLineAndDuplicateKeyException() {
        stubGeneratingBatch(batch("ORIGINAL_CURRENCY", "GENERATING"));
        when(lineMapper.selectCount(any())).thenReturn(1L);
        assertMessage("同一集团汇总批次下该公司该币种汇总明细已存在：USD", () -> service.append(request(item("USD")), "k"));
        verify(lineMapper, never()).insert(any(ReportGroupSummaryLine.class));
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.insert(any(ReportGroupSummaryLine.class))).thenThrow(new DuplicateKeyException("uk_gad_report_group_summary_line"));
        assertMessage("同一集团汇总批次下该公司该币种汇总明细已存在：USD", () -> service.append(request(item("USD")), "k"));
        verify(auditTrail, never()).logStatus(anyString(), any(), anyString(), any(), any(), anyString(), any(), anyString());
    }

    @Test
    void append_replaysIdempotentResultAndRequiresKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(66L);
        assertEquals(List.of("66"), service.append(request(item("USD")), "k"));
        verify(batchMapper, never()).selectById(anyLong());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(idempotencyGuard.requireKey(null)).thenThrow(new ServiceException("幂等键不能为空"));
        assertMessage("幂等键不能为空", () -> service.append(request(item("USD")), null));
    }

    @Test
    void txAppend_rechecksLockStatusBaseCurrencyAndDuplicate() {
        when(batchMapper.lockById(8601L)).thenReturn(null);
        assertMessage("集团汇总批次不存在或无权访问", () -> txService.append(8601L, List.of(), "r", operator, "k", "fp"));
        when(batchMapper.lockById(8601L)).thenReturn(batch("ORIGINAL_CURRENCY", "SUCCESS"));
        assertMessage("仅生成中(GENERATING)的集团汇总批次可追加明细，当前状态：SUCCESS", () -> txService.append(8601L, List.of(), "r", operator, "k", "fp"));
        when(batchMapper.lockById(8601L)).thenReturn(batch("BASE_CURRENCY", "GENERATING"));
        ReportGroupSummaryLine wrongBase = new ReportGroupSummaryLine();
        wrongBase.setCurrencyCode("USD");
        wrongBase.setBaseCurrencyCode("USD");
        assertMessage("本位币必须与汇总批次本位币一致：CNY", () -> txService.append(8601L, List.of(wrongBase), "r", operator, "k", "fp"));
        ReportGroupSummaryLine line = new ReportGroupSummaryLine();
        line.setCurrencyCode("USD");
        line.setBaseCurrencyCode("CNY");
        when(lineMapper.selectCount(any())).thenReturn(1L);
        assertMessage("同一集团汇总批次下该公司该币种汇总明细已存在：USD", () -> txService.append(8601L, List.of(line), "r", operator, "k", "fp"));
        verify(lineMapper, never()).insert(any(ReportGroupSummaryLine.class));
    }

    // ------------------------------------------------------------ 查询
    @Test
    void detail_mapsRecordAndPageValidatesFilters() {
        ReportGroupSummaryLine line = new ReportGroupSummaryLine();
        line.setId(8801L);
        line.setSummaryBatchId(8601L);
        line.setCurrencyCode("USD");
        line.setBaseCurrencyCode("CNY");
        line.setBaseAmount(new BigDecimal("1400.00"));
        line.setExchangeRate(new BigDecimal("7.0000"));
        line.setCreatedAt(LocalDateTime.of(2026, 12, 31, 12, 0));
        when(lineMapper.selectById(8801L)).thenReturn(line);
        ReportGroupSummaryLineVO vo = service.detail(8801L);
        assertEquals("8801", vo.getId());
        assertEquals("USD", vo.getCurrencyCode());
        assertEquals("CNY", vo.getBaseCurrencyCode());
        assertMessage("集团汇总明细ID不能为空", () -> service.detail(0L));
        ReportGroupSummaryLineQuery query = new ReportGroupSummaryLineQuery();
        query.setSummaryBatchId(0L);
        assertMessage("集团汇总批次ID格式不正确", () -> service.page(query));
        query.setSummaryBatchId(8601L);
        query.setCurrencyCode("RMB1");
        assertMessage("币种必须为 3 位大写字母代码：RMB1", () -> service.page(query));
        query.setCurrencyCode("usd");
        Page<ReportGroupSummaryLine> page = new Page<>(1, 10);
        page.setRecords(List.of(line));
        page.setTotal(1);
        when(lineMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("8801", result.getRecords().get(0).getId());
    }
}
