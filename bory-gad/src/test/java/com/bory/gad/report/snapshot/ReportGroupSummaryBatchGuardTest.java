package com.bory.gad.report.snapshot;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchActionRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchCreateRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchQuery;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryBatchMapper;
import com.bory.gad.report.snapshot.service.impl.ReportGroupSummaryBatchServiceImpl;
import com.bory.gad.report.snapshot.service.impl.ReportGroupSummaryBatchTxService;
import com.bory.gad.report.snapshot.vo.ReportGroupSummaryBatchVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 集团报表汇总批次守卫（GAD-11 批次9C）：
 * summary_no 系统发号；集团级表无 company_id；报表定义须存在且可写（审计用定义所属公司，集团公共定义跳过审计）；
 * ORIGINAL_CURRENCY 按原币分列与 BASE_CURRENCY 折算（保存本位币+汇率日期）分离；生成人必须是当前操作人；
 * GENERATING→SUCCESS/FAILED；行锁+CAS+审计+幂等；不物理删除。
 */
class ReportGroupSummaryBatchGuardTest extends ReportSnapshotGuardTestBase {

    private static final String BIZ = ReportSnapshotConstants.BIZ_GROUP_SUMMARY_BATCH;

    private ReportGroupSummaryBatchMapper batchMapper;
    private ReportDefinitionMapper definitionMapper;
    private BusinessNumberGenerator numberGenerator;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportGroupSummaryBatchServiceImpl service;

    @BeforeEach
    void setUp() {
        batchMapper = mock(ReportGroupSummaryBatchMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportGroupSummaryBatchTxService tx = new ReportGroupSummaryBatchTxService(batchMapper,
                numberGenerator, auditTrail, idempotencyGuard);
        service = new ReportGroupSummaryBatchServiceImpl(tx, batchMapper, definitionMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(eq(ReportSnapshotConstants.NUMBER_GROUP_SUMMARY), isNull()))
                .thenReturn("GAD-RGSM000001");
        when(batchMapper.selectCount(any())).thenReturn(0L);
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportDefinition definition(Long companyId) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(3001L);
        definition.setCompanyId(companyId);
        definition.setReportStatus("ACTIVE");
        return definition;
    }

    private static ReportGroupSummaryBatchCreateRequest createRequest() {
        ReportGroupSummaryBatchCreateRequest request = new ReportGroupSummaryBatchCreateRequest();
        request.setReportId(3001L);
        request.setPeriodCode("2026-12");
        request.setSummaryMode("original_currency");
        return request;
    }

    private static ReportGroupSummaryBatch batch(long id, String mode, String status) {
        ReportGroupSummaryBatch batch = new ReportGroupSummaryBatch();
        batch.setId(id);
        batch.setSummaryNo("GAD-RGSM000001");
        batch.setReportId(3001L);
        batch.setPeriodCode("2026-12");
        batch.setSummaryMode(mode);
        batch.setBaseCurrencyCode("BASE_CURRENCY".equals(mode) ? "CNY" : null);
        batch.setExchangeRateDate("BASE_CURRENCY".equals(mode)
                ? LocalDate.of(2026, 12, 31) : null);
        batch.setCompanyCount(0);
        batch.setSummaryStatus(status);
        batch.setCreatedAt(LocalDateTime.of(2026, 12, 31, 10, 0));
        return batch;
    }

    // ------------------------------------------------------------ 创建

    @Test
    void create_baseCurrencyModeGeneratesNumberKeepsRateAndAudits() {
        when(batchMapper.insert(any(ReportGroupSummaryBatch.class))).thenAnswer(invocation -> {
            ReportGroupSummaryBatch entity = invocation.getArgument(0);
            entity.setId(8301L);
            return 1;
        });
        ReportGroupSummaryBatchCreateRequest request = createRequest();
        request.setSummaryMode("base_currency");
        request.setBaseCurrencyCode("cny");
        request.setExchangeRateDate(LocalDate.of(2026, 12, 31));
        request.setCompanyCount(3);
        String id = service.create(request, "k");
        assertEquals("8301", id);
        ArgumentCaptor<ReportGroupSummaryBatch> captor =
                ArgumentCaptor.forClass(ReportGroupSummaryBatch.class);
        verify(batchMapper).insert(captor.capture());
        ReportGroupSummaryBatch saved = captor.getValue();
        assertEquals("GAD-RGSM000001", saved.getSummaryNo());
        assertEquals(3001L, saved.getReportId());
        assertEquals("2026-12", saved.getPeriodCode());
        assertEquals("BASE_CURRENCY", saved.getSummaryMode());
        assertEquals("CNY", saved.getBaseCurrencyCode());
        assertEquals(LocalDate.of(2026, 12, 31), saved.getExchangeRateDate());
        assertEquals(3, saved.getCompanyCount());
        assertEquals(2L, saved.getGeneratedBy());
        assertEquals("GENERATING", saved.getSummaryStatus());
        assertNull(saved.getGeneratedAt());
        assertNotNull(saved.getCreatedAt());
        verify(numberGenerator).next(ReportSnapshotConstants.NUMBER_GROUP_SUMMARY, null);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(8301L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("GENERATING"), eq(ReportSnapshotConstants.ACTION_CREATE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8301L), eq(1L), eq(2L));
    }

    @Test
    void create_originalCurrencyModeClearsBaseFieldsAndDefaultsCompanyCountZero() {
        when(batchMapper.insert(any(ReportGroupSummaryBatch.class))).thenAnswer(invocation -> {
            ReportGroupSummaryBatch entity = invocation.getArgument(0);
            entity.setId(8302L);
            return 1;
        });
        ReportGroupSummaryBatchCreateRequest request = createRequest();
        request.setBaseCurrencyCode("USD");
        request.setExchangeRateDate(LocalDate.of(2026, 12, 31));
        assertEquals("8302", service.create(request, "k"));
        ArgumentCaptor<ReportGroupSummaryBatch> captor =
                ArgumentCaptor.forClass(ReportGroupSummaryBatch.class);
        verify(batchMapper).insert(captor.capture());
        ReportGroupSummaryBatch saved = captor.getValue();
        assertEquals("ORIGINAL_CURRENCY", saved.getSummaryMode());
        assertNull(saved.getBaseCurrencyCode());
        assertNull(saved.getExchangeRateDate());
        assertEquals(0, saved.getCompanyCount());
    }

    @Test
    void create_baseCurrencyModeRequiresCurrencyAndRateDate() {
        ReportGroupSummaryBatchCreateRequest noCurrency = createRequest();
        noCurrency.setSummaryMode("BASE_CURRENCY");
        assertMessage("本位币不能为空", () -> service.create(noCurrency, "k"));

        ReportGroupSummaryBatchCreateRequest badCurrency = createRequest();
        badCurrency.setSummaryMode("BASE_CURRENCY");
        badCurrency.setBaseCurrencyCode("人民币");
        assertMessage("必须为 3 位大写字母代码", () -> service.create(badCurrency, "k"));

        ReportGroupSummaryBatchCreateRequest noDate = createRequest();
        noDate.setSummaryMode("BASE_CURRENCY");
        noDate.setBaseCurrencyCode("CNY");
        assertMessage("本位币汇总模式(BASE_CURRENCY)必须填写汇率日期",
                () -> service.create(noDate, "k"));
        verify(batchMapper, never()).insert(any(ReportGroupSummaryBatch.class));
    }

    @Test
    void create_rejectsMissingDefinitionAndNonWritableDefinitionCompany() {
        when(definitionMapper.selectById(3001L)).thenReturn(null);
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        verify(numberGenerator, never()).next(anyString(), any());

        when(definitionMapper.selectById(3001L)).thenReturn(definition(2L));
        when(batchMapper.insert(any(ReportGroupSummaryBatch.class))).thenReturn(1);
        service.create(createRequest(), "k");
        verify(companyScopeResolver).assertWritable(2L, 2L);
    }

    @Test
    void create_groupDefinitionSkipsWritableCheckAndAudit() {
        when(definitionMapper.selectById(3001L)).thenReturn(definition(null));
        when(batchMapper.insert(any(ReportGroupSummaryBatch.class))).thenAnswer(invocation -> {
            ReportGroupSummaryBatch entity = invocation.getArgument(0);
            entity.setId(8303L);
            return 1;
        });
        assertEquals("8303", service.create(createRequest(), "k"));
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8303L), isNull(),
                eq(2L));
    }

    @Test
    void create_rejectsInvalidReportPeriodAndMode() {
        ReportGroupSummaryBatchCreateRequest noReport = createRequest();
        noReport.setReportId(null);
        assertMessage("报表ID不能为空", () -> service.create(noReport, "k"));

        ReportGroupSummaryBatchCreateRequest noPeriod = createRequest();
        noPeriod.setPeriodCode(" ");
        assertMessage("统计期间不能为空", () -> service.create(noPeriod, "k"));

        ReportGroupSummaryBatchCreateRequest longPeriod = createRequest();
        longPeriod.setPeriodCode("P".repeat(33));
        assertMessage("统计期间超长，最多 32 字符", () -> service.create(longPeriod, "k"));

        ReportGroupSummaryBatchCreateRequest noMode = createRequest();
        noMode.setSummaryMode(null);
        assertMessage("汇总模式不能为空", () -> service.create(noMode, "k"));

        ReportGroupSummaryBatchCreateRequest badMode = createRequest();
        badMode.setSummaryMode("MIXED");
        assertMessage("汇总模式不正确：MIXED", () -> service.create(badMode, "k"));
    }

    @Test
    void create_rejectsNegativeCompanyCountAndForeignGeneratedBy() {
        ReportGroupSummaryBatchCreateRequest negative = createRequest();
        negative.setCompanyCount(-1);
        assertMessage("公司数量不能为负数", () -> service.create(negative, "k"));

        ReportGroupSummaryBatchCreateRequest foreign = createRequest();
        foreign.setGeneratedBy(99L);
        assertMessage("生成人必须为当前操作人", () -> service.create(foreign, "k"));

        ReportGroupSummaryBatchCreateRequest same = createRequest();
        same.setGeneratedBy(2L);
        when(batchMapper.insert(any(ReportGroupSummaryBatch.class))).thenReturn(1);
        service.create(same, "k");
    }

    @Test
    void create_rejectsDuplicateSummaryNoFromPrecheckAndUniqueKey() {
        when(batchMapper.selectCount(any())).thenReturn(1L);
        assertMessage("集团汇总批次编号已存在", () -> service.create(createRequest(), "k"));
        verify(batchMapper, never()).insert(any(ReportGroupSummaryBatch.class));

        when(batchMapper.selectCount(any())).thenReturn(0L);
        when(batchMapper.insert(any(ReportGroupSummaryBatch.class)))
                .thenThrow(new DuplicateKeyException("uk_gad_report_group_summary_no"));
        assertMessage("集团汇总批次编号已存在", () -> service.create(createRequest(), "k"));
    }

    @Test
    void create_replaysIdempotentResultAndRequiresKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(77L);
        assertEquals("77", service.create(createRequest(), "k"));
        verify(batchMapper, never()).insert(any(ReportGroupSummaryBatch.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(idempotencyGuard.requireKey(null)).thenThrow(new ServiceException("幂等键不能为空"));
        assertMessage("幂等键不能为空", () -> service.create(createRequest(), null));
    }

    // ------------------------------------------------------------ 完成 / 失败

    @Test
    void complete_marksSuccessUpdatesCompanyCountAndAuditsDefinitionCompany() {
        ReportGroupSummaryBatch current = batch(8401L, "ORIGINAL_CURRENCY", "GENERATING");
        when(batchMapper.selectById(8401L)).thenReturn(current);
        when(batchMapper.lockById(8401L)).thenReturn(current);
        ReportGroupSummaryBatchActionRequest request = new ReportGroupSummaryBatchActionRequest();
        request.setCompanyCount(5);
        service.complete(8401L, request, "k");
        verify(batchMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(8401L), eq(StatusLog.DIM_BUSINESS),
                eq("GENERATING"), eq("SUCCESS"), eq(ReportSnapshotConstants.ACTION_COMPLETE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8401L), eq(1L), eq(2L));
    }

    @Test
    void complete_groupDefinitionSkipsAudit() {
        when(definitionMapper.selectById(3001L)).thenReturn(definition(null));
        ReportGroupSummaryBatch current = batch(8402L, "ORIGINAL_CURRENCY", "GENERATING");
        when(batchMapper.selectById(8402L)).thenReturn(current);
        when(batchMapper.lockById(8402L)).thenReturn(current);
        service.complete(8402L, new ReportGroupSummaryBatchActionRequest(), "k");
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8402L), isNull(),
                eq(2L));
    }

    @Test
    void complete_rejectsNonGeneratingStatusAndNegativeCompanyCount() {
        ReportGroupSummaryBatchActionRequest negative = new ReportGroupSummaryBatchActionRequest();
        negative.setCompanyCount(-2);
        assertMessage("公司数量不能为负数", () -> service.complete(8401L, negative, "k"));

        for (String status : List.of("SUCCESS", "FAILED")) {
            ReportGroupSummaryBatch current = batch(8403L, "ORIGINAL_CURRENCY", status);
            when(batchMapper.selectById(8403L)).thenReturn(current);
            assertMessage("仅生成中(GENERATING)的集团汇总批次可完成，当前状态：" + status,
                    () -> service.complete(8403L, null, "k"));
        }
        verify(batchMapper, never()).lockById(anyLong());
    }

    @Test
    void complete_rejectsMissingBatchAndThrowsConflictWhenCasMissed() {
        when(batchMapper.selectById(8404L)).thenReturn(null);
        assertMessage("集团汇总批次不存在或无权访问",
                () -> service.complete(8404L, null, "k"));

        ReportGroupSummaryBatch current = batch(8405L, "ORIGINAL_CURRENCY", "GENERATING");
        when(batchMapper.selectById(8405L)).thenReturn(current);
        when(batchMapper.lockById(8405L)).thenReturn(current);
        when(batchMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("集团汇总批次已被他人修改或删除，请刷新后重试",
                () -> service.complete(8405L, null, "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void complete_replaysIdempotentResultWithoutStateChange() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(8401L);
        service.complete(8401L, null, "k");
        verify(batchMapper, never()).selectById(anyLong());
        verify(batchMapper, never()).update(any(), any());
    }

    @Test
    void fail_marksFailedWithAuditAndRejectsNonGenerating() {
        ReportGroupSummaryBatch current = batch(8501L, "ORIGINAL_CURRENCY", "GENERATING");
        when(batchMapper.selectById(8501L)).thenReturn(current);
        when(batchMapper.lockById(8501L)).thenReturn(current);
        service.fail(8501L, null, "k");
        verify(batchMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(8501L), eq(StatusLog.DIM_BUSINESS),
                eq("GENERATING"), eq("FAILED"), eq(ReportSnapshotConstants.ACTION_FAIL),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(8501L), eq(1L), eq(2L));

        ReportGroupSummaryBatch success = batch(8502L, "ORIGINAL_CURRENCY", "SUCCESS");
        when(batchMapper.selectById(8502L)).thenReturn(success);
        assertMessage("仅生成中(GENERATING)的集团汇总批次可标记失败，当前状态：SUCCESS",
                () -> service.fail(8502L, null, "k"));
    }

    @Test
    void fail_throwsConflictWhenCasMissedAndReplaysIdempotency() {
        ReportGroupSummaryBatch current = batch(8503L, "ORIGINAL_CURRENCY", "GENERATING");
        when(batchMapper.selectById(8503L)).thenReturn(current);
        when(batchMapper.lockById(8503L)).thenReturn(current);
        when(batchMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("集团汇总批次已被他人修改或删除，请刷新后重试",
                () -> service.fail(8503L, null, "k"));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(8504L);
        service.fail(8504L, null, "k");
        verify(batchMapper, never()).selectById(8504L);
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_and_page_validateAndMap() {
        assertMessage("集团汇总批次ID不能为空", () -> service.detail(0L));
        when(batchMapper.selectById(8499L)).thenReturn(null);
        assertMessage("集团汇总批次不存在或无权访问", () -> service.detail(8499L));
        when(batchMapper.selectById(8401L)).thenReturn(batch(8401L, "BASE_CURRENCY", "SUCCESS"));
        ReportGroupSummaryBatchVO vo = service.detail(8401L);
        assertEquals("8401", vo.getId());
        assertEquals("CNY", vo.getBaseCurrencyCode());
        assertEquals("2026-12-31", vo.getExchangeRateDate());

        ReportGroupSummaryBatchQuery bad = new ReportGroupSummaryBatchQuery();
        bad.setReportId(0L);
        assertMessage("报表ID格式不正确", () -> service.page(bad));
        ReportGroupSummaryBatchQuery badMode = new ReportGroupSummaryBatchQuery();
        badMode.setSummaryMode("MIXED");
        assertMessage("汇总模式不正确：MIXED", () -> service.page(badMode));
        ReportGroupSummaryBatchQuery longPeriod = new ReportGroupSummaryBatchQuery();
        longPeriod.setPeriodCode("P".repeat(33));
        assertMessage("统计期间超长，最多 32 字符", () -> service.page(longPeriod));

        ReportGroupSummaryBatchQuery query = new ReportGroupSummaryBatchQuery();
        query.setSummaryMode("base_currency");
        query.setSummaryStatus("success");
        query.setKeyword("RGSM");
        Page<ReportGroupSummaryBatch> page = new Page<>(1, 10);
        page.setRecords(List.of(batch(8401L, "BASE_CURRENCY", "SUCCESS")));
        page.setTotal(1);
        when(batchMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("GAD-RGSM000001", result.getRecords().get(0).getSummaryNo());
    }
}
