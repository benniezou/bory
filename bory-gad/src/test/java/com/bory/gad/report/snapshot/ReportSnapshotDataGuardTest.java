package com.bory.gad.report.snapshot;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportSnapshotBatch;
import com.bory.gad.report.snapshot.domain.ReportSnapshotData;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataAppendRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataItemRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataQuery;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotBatchMapper;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotDataMapper;
import com.bory.gad.report.snapshot.service.impl.ReportSnapshotDataServiceImpl;
import com.bory.gad.report.snapshot.service.impl.ReportSnapshotDataTxService;
import com.bory.gad.report.snapshot.vo.ReportSnapshotDataVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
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
 * 统计快照明细守卫（GAD-11 批次9C）：
 * 仅 GENERATING 批次可追加；唯一键 (snapshot_batch_id, company_id, dimension_key)；
 * BASE 视图校验本位币一致/折算金额/大于 0 汇率；GROUP 批次逐行校验公司可写；明细只追加不修改/删除。
 */
class ReportSnapshotDataGuardTest extends ReportSnapshotGuardTestBase {

    private static final String BIZ = ReportSnapshotConstants.BIZ_SNAPSHOT_DATA;

    private ReportSnapshotDataMapper dataMapper;
    private ReportSnapshotBatchMapper batchMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportSnapshotDataTxService txService;
    private ReportSnapshotDataServiceImpl service;

    @BeforeEach
    void setUp() {
        dataMapper = mock(ReportSnapshotDataMapper.class);
        batchMapper = mock(ReportSnapshotBatchMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        txService = new ReportSnapshotDataTxService(dataMapper, batchMapper, auditTrail,
                idempotencyGuard);
        service = new ReportSnapshotDataServiceImpl(txService, dataMapper, batchMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(dataMapper.selectCount(any())).thenReturn(0L);
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportSnapshotBatch batch(Long companyId, String currencyView, String status) {
        ReportSnapshotBatch batch = new ReportSnapshotBatch();
        batch.setId(8001L);
        batch.setCompanyId(companyId);
        batch.setSnapshotNo("GAD-RSNP000001");
        batch.setSnapshotDomain("GAD");
        batch.setSnapshotType("MONTHLY");
        batch.setPeriodCode("2026-12");
        batch.setDataCutoffAt(LocalDateTime.of(2026, 12, 31, 23, 59));
        batch.setCurrencyView(currencyView);
        batch.setBaseCurrencyCode("BASE".equals(currencyView) ? "CNY" : null);
        batch.setSnapshotStatus(status);
        return batch;
    }

    private static ReportSnapshotDataItemRequest item(Long companyId, String dimensionKey) {
        ReportSnapshotDataItemRequest item = new ReportSnapshotDataItemRequest();
        item.setCompanyId(companyId);
        item.setDimensionKey(dimensionKey);
        item.setDimensionSnapshot("{\"dept\":\"行政部\"}");
        item.setMetricSnapshot("{\"amount\":100.50}");
        item.setCurrencyCode("usd");
        item.setOriginalAmount(new BigDecimal("100.50"));
        return item;
    }

    private static ReportSnapshotDataAppendRequest request(ReportSnapshotDataItemRequest... items) {
        ReportSnapshotDataAppendRequest request = new ReportSnapshotDataAppendRequest();
        request.setSnapshotBatchId(8001L);
        List<ReportSnapshotDataItemRequest> list = new ArrayList<>();
        Collections.addAll(list, items);
        request.setItems(list);
        return request;
    }

    private void stubGeneratingBatch(ReportSnapshotBatch batch) {
        when(batchMapper.selectById(8001L)).thenReturn(batch);
        when(batchMapper.lockById(8001L)).thenReturn(batch);
    }

    private void stubInsertIds(long startId) {
        AtomicLong ids = new AtomicLong(startId);
        when(dataMapper.insert(any(ReportSnapshotData.class))).thenAnswer(invocation -> {
            ReportSnapshotData row = invocation.getArgument(0);
            row.setId(ids.getAndIncrement());
            return 1;
        });
    }

    // ------------------------------------------------------------ 追加

    @Test
    void append_originalViewInsertsRowsWithBatchCompanyAndAudits() {
        stubGeneratingBatch(batch(1L, "ORIGINAL", "GENERATING"));
        stubInsertIds(8101L);
        List<String> ids = service.append(request(item(1L, "dept-01"), item(null, "dept-02")), "k");
        assertEquals(List.of("8101", "8102"), ids);
        ArgumentCaptor<ReportSnapshotData> captor =
                ArgumentCaptor.forClass(ReportSnapshotData.class);
        verify(dataMapper, times(2)).insert(captor.capture());
        ReportSnapshotData first = captor.getAllValues().get(0);
        assertEquals(8001L, first.getSnapshotBatchId());
        assertEquals(1L, first.getCompanyId());
        assertEquals("dept-01", first.getDimensionKey());
        assertEquals("USD", first.getCurrencyCode());
        assertEquals(new BigDecimal("100.50"), first.getOriginalAmount());
        assertNull(first.getBaseCurrencyCode());
        assertNull(first.getBaseAmount());
        assertNull(first.getExchangeRate());
        assertEquals(1L, captor.getAllValues().get(1).getCompanyId());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(8101L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("APPENDED"), eq(ReportSnapshotConstants.ACTION_APPEND),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8101L), eq(1L), eq(2L));
    }

    @Test
    void append_groupBatchRequiresItemCompanyAndValidatesWritableScope() {
        stubGeneratingBatch(batch(null, "ORIGINAL", "GENERATING"));
        ReportSnapshotDataItemRequest missingCompany = item(null, "dept-01");
        assertMessage("公司ID不能为空",
                () -> service.append(request(missingCompany), "k"));

        stubInsertIds(8111L);
        List<String> ids = service.append(request(item(2L, "dept-01")), "k");
        assertEquals(List.of("8111"), ids);
        verify(companyScopeResolver).assertWritable(2L, 2L);
        verify(auditTrail).logStatus(eq(2L), eq(BIZ), eq(8111L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("APPENDED"), eq(ReportSnapshotConstants.ACTION_APPEND),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8111L), isNull(),
                eq(2L));
    }

    @Test
    void append_baseViewValidatesBaseCurrencyAmountAndPositiveRate() {
        stubGeneratingBatch(batch(1L, "BASE", "GENERATING"));

        ReportSnapshotDataItemRequest noCurrency = item(1L, "d1");
        assertMessage("本位币不能为空", () -> service.append(request(noCurrency), "k"));

        ReportSnapshotDataItemRequest mismatch = item(1L, "d1");
        mismatch.setBaseCurrencyCode("USD");
        assertMessage("本位币必须与快照批次本位币一致：CNY",
                () -> service.append(request(mismatch), "k"));

        ReportSnapshotDataItemRequest noAmount = item(1L, "d1");
        noAmount.setBaseCurrencyCode("CNY");
        assertMessage("折算金额不能为空", () -> service.append(request(noAmount), "k"));

        ReportSnapshotDataItemRequest noRate = item(1L, "d1");
        noRate.setBaseCurrencyCode("CNY");
        noRate.setBaseAmount(new BigDecimal("700.00"));
        assertMessage("汇率不能为空", () -> service.append(request(noRate), "k"));

        ReportSnapshotDataItemRequest zeroRate = item(1L, "d1");
        zeroRate.setBaseCurrencyCode("CNY");
        zeroRate.setBaseAmount(new BigDecimal("700.00"));
        zeroRate.setExchangeRate(BigDecimal.ZERO);
        assertMessage("汇率必须大于 0", () -> service.append(request(zeroRate), "k"));
        verify(batchMapper, never()).lockById(anyLong());
    }

    @Test
    void append_baseViewStoresFinancialExchangeRateAndBaseAmount() {
        stubGeneratingBatch(batch(1L, "BASE", "GENERATING"));
        stubInsertIds(8121L);
        ReportSnapshotDataItemRequest base = item(1L, "d1");
        base.setBaseCurrencyCode("cny");
        base.setBaseAmount(new BigDecimal("700.00"));
        base.setExchangeRate(new BigDecimal("6.9652"));
        assertEquals(List.of("8121"), service.append(request(base), "k"));
        ArgumentCaptor<ReportSnapshotData> captor =
                ArgumentCaptor.forClass(ReportSnapshotData.class);
        verify(dataMapper).insert(captor.capture());
        assertEquals("CNY", captor.getValue().getBaseCurrencyCode());
        assertEquals(new BigDecimal("700.00"), captor.getValue().getBaseAmount());
        assertEquals(new BigDecimal("6.9652"), captor.getValue().getExchangeRate());
    }

    @Test
    void append_rejectsMissingBatchAndNonGeneratingBatch() {
        when(batchMapper.selectById(8001L)).thenReturn(null);
        assertMessage("快照批次不存在或无权访问",
                () -> service.append(request(item(1L, "d1")), "k"));

        for (String status : List.of("SUCCESS", "FAILED", "SUPERSEDED")) {
            when(batchMapper.selectById(8001L)).thenReturn(batch(1L, "ORIGINAL", status));
            assertMessage("仅生成中(GENERATING)的快照批次可追加明细，当前状态：" + status,
                    () -> service.append(request(item(1L, "d1")), "k"));
        }
        verify(dataMapper, never()).insert(any(ReportSnapshotData.class));
    }

    @Test
    void append_rejectsEmptyAndTooManyItems() {
        ReportSnapshotDataAppendRequest empty = new ReportSnapshotDataAppendRequest();
        empty.setSnapshotBatchId(8001L);
        assertMessage("快照明细项不能为空", () -> service.append(empty, "k"));
        empty.setItems(List.of());
        assertMessage("快照明细项不能为空", () -> service.append(empty, "k"));

        List<ReportSnapshotDataItemRequest> many = new ArrayList<>();
        for (int i = 0; i < ReportSnapshotConstants.MAX_APPEND_ITEMS + 1; i++) {
            many.add(item(1L, "d" + i));
        }
        ReportSnapshotDataAppendRequest tooMany = new ReportSnapshotDataAppendRequest();
        tooMany.setSnapshotBatchId(8001L);
        tooMany.setItems(many);
        assertMessage("单次最多追加 500 条快照明细", () -> service.append(tooMany, "k"));
        verify(batchMapper, never()).selectById(anyLong());
    }

    @Test
    void append_rejectsInvalidDimensionJsonCurrencyAndNullItem() {
        stubGeneratingBatch(batch(1L, "ORIGINAL", "GENERATING"));

        ReportSnapshotDataItemRequest noKey = item(1L, " ");
        assertMessage("维度键不能为空", () -> service.append(request(noKey), "k"));

        ReportSnapshotDataItemRequest badDimensionJson = item(1L, "d1");
        badDimensionJson.setDimensionSnapshot("{bad");
        assertMessage("维度快照必须是合法的 JSON",
                () -> service.append(request(badDimensionJson), "k"));

        ReportSnapshotDataItemRequest noMetric = item(1L, "d1");
        noMetric.setMetricSnapshot(null);
        assertMessage("指标快照不能为空", () -> service.append(request(noMetric), "k"));

        ReportSnapshotDataItemRequest badCurrency = item(1L, "d1");
        badCurrency.setCurrencyCode("US");
        assertMessage("币种必须为 3 位大写字母代码：US",
                () -> service.append(request(badCurrency), "k"));

        ReportSnapshotDataAppendRequest withNull = new ReportSnapshotDataAppendRequest();
        withNull.setSnapshotBatchId(8001L);
        List<ReportSnapshotDataItemRequest> list = new ArrayList<>();
        list.add(null);
        withNull.setItems(list);
        assertMessage("快照明细项不能为空", () -> service.append(withNull, "k"));
    }

    @Test
    void append_rejectsItemCompanyMismatchWithBatchCompany() {
        stubGeneratingBatch(batch(1L, "ORIGINAL", "GENERATING"));
        assertMessage("快照明细公司ID与批次公司不一致",
                () -> service.append(request(item(2L, "d1")), "k"));
        verify(dataMapper, never()).insert(any(ReportSnapshotData.class));
    }

    @Test
    void append_rejectsDuplicateDimensionKeyInsideRequest() {
        stubGeneratingBatch(batch(1L, "ORIGINAL", "GENERATING"));
        assertMessage("请求中存在重复的快照明细：d1",
                () -> service.append(request(item(1L, "d1"), item(null, "d1")), "k"));
        verify(dataMapper, never()).selectCount(any());
    }

    @Test
    void append_rejectsExistingDimensionAndUniqueKeyConflict() {
        stubGeneratingBatch(batch(1L, "ORIGINAL", "GENERATING"));
        when(dataMapper.selectCount(any())).thenReturn(1L);
        assertMessage("同一快照批次下该维度明细已存在：d1",
                () -> service.append(request(item(1L, "d1")), "k"));
        verify(dataMapper, never()).insert(any(ReportSnapshotData.class));

        when(dataMapper.selectCount(any())).thenReturn(0L);
        when(dataMapper.insert(any(ReportSnapshotData.class)))
                .thenThrow(new DuplicateKeyException("uk_gad_report_snapshot_data"));
        assertMessage("同一快照批次下该维度明细已存在：d1",
                () -> service.append(request(item(1L, "d1")), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void append_replaysIdempotentResultAndRequiresKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(55L);
        assertEquals(List.of("55"), service.append(request(item(1L, "d1")), "k"));
        verify(batchMapper, never()).selectById(anyLong());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(idempotencyGuard.requireKey(null)).thenThrow(new ServiceException("幂等键不能为空"));
        assertMessage("幂等键不能为空", () -> service.append(request(item(1L, "d1")), null));
    }

    @Test
    void txAppend_enforcesLockStatusBatchExistenceAndRowCompany() {
        when(batchMapper.lockById(8001L)).thenReturn(null);
        assertMessage("快照批次不存在或无权访问", () -> txService.append(8001L,
                List.of(), "r", operator, "k", "fp"));

        when(batchMapper.lockById(8001L)).thenReturn(batch(1L, "ORIGINAL", "SUCCESS"));
        assertMessage("仅生成中(GENERATING)的快照批次可追加明细，当前状态：SUCCESS",
                () -> txService.append(8001L, List.of(), "r", operator, "k", "fp"));

        when(batchMapper.lockById(8001L)).thenReturn(batch(1L, "ORIGINAL", "GENERATING"));
        ReportSnapshotData row = new ReportSnapshotData();
        row.setCompanyId(2L);
        row.setDimensionKey("d1");
        assertMessage("快照明细公司ID与批次公司不一致",
                () -> txService.append(8001L, List.of(row), "r", operator, "k", "fp"));
        verify(dataMapper, never()).insert(any(ReportSnapshotData.class));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_enforcesCompanyIsolationAndRejectsMissingCompany() {
        ReportSnapshotData data = new ReportSnapshotData();
        data.setId(8201L);
        data.setSnapshotBatchId(8001L);
        data.setCompanyId(1L);
        data.setDimensionKey("dept-01");
        data.setCurrencyCode("USD");
        data.setCreatedAt(LocalDateTime.of(2026, 12, 31, 11, 0));
        when(dataMapper.selectById(8201L)).thenReturn(data);

        ReportSnapshotDataVO vo = service.detail(1L, 8201L);
        assertEquals("8201", vo.getId());
        assertEquals("8001", vo.getSnapshotBatchId());
        assertEquals("dept-01", vo.getDimensionKey());
        assertMessage("快照明细不存在或无权访问", () -> service.detail(2L, 8201L));
        assertMessage("缺少公司ID", () -> service.detail(null, 8201L));
        assertMessage("快照明细ID不能为空", () -> service.detail(1L, 0L));

        data.setCompanyId(null);
        assertMessage("快照明细不存在或无权访问", () -> service.detail(1L, 8201L));
        when(dataMapper.selectById(8299L)).thenReturn(null);
        assertMessage("快照明细不存在或无权访问", () -> service.detail(1L, 8299L));
    }

    @Test
    void page_requiresCompanyAndValidatesFilters() {
        ReportSnapshotDataQuery query = new ReportSnapshotDataQuery();
        assertMessage("缺少公司ID", () -> service.page(query));
        query.setCompanyId(1L);
        query.setSnapshotBatchId(0L);
        assertMessage("快照批次ID格式不正确", () -> service.page(query));
        query.setSnapshotBatchId(8001L);
        query.setCurrencyCode("RMB1");
        assertMessage("币种必须为 3 位大写字母代码：RMB1", () -> service.page(query));

        query.setCurrencyCode("usd");
        Page<ReportSnapshotData> page = new Page<>(1, 10);
        ReportSnapshotData data = new ReportSnapshotData();
        data.setId(8211L);
        data.setSnapshotBatchId(8001L);
        data.setCompanyId(1L);
        data.setDimensionKey("dept-01");
        page.setRecords(List.of(data));
        page.setTotal(1);
        when(dataMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("8211", result.getRecords().get(0).getId());
    }
}
