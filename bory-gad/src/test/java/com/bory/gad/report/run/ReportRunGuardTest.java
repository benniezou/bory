package com.bory.gad.report.run;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.dto.ReportRunActionRequest;
import com.bory.gad.report.run.dto.ReportRunCreateRequest;
import com.bory.gad.report.run.dto.ReportRunQuery;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import com.bory.gad.report.run.service.impl.ReportRunServiceImpl;
import com.bory.gad.report.run.service.impl.ReportRunTxService;
import com.bory.gad.report.run.vo.ReportRunVO;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表运行记录守卫（GAD-11 批次9B）：
 * run_no 系统发号拒绝手工填写；报表须同公司且未归档；report_version/dataset_id/查询参数/数据权限范围/币种口径快照固化；
 * 币种视图 ORIGINAL/BASE/MIXED 必填规则；执行人为当前操作人；状态机 PENDING→RUNNING→SUCCESS/FAILED/CANCELLED、
 * PENDING→CANCELLED；公司隔离；行锁+CAS+审计+幂等；不物理删除。
 */
class ReportRunGuardTest extends ReportRunGuardTestBase {

    private static final String BIZ = ReportRunConstants.BIZ_RUN;

    private ReportRunMapper runMapper;
    private ReportDefinitionMapper definitionMapper;
    private BusinessNumberGenerator numberGenerator;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportRunServiceImpl service;

    @BeforeEach
    void setUp() {
        runMapper = mock(ReportRunMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportRunTxService tx = new ReportRunTxService(runMapper, numberGenerator, auditTrail,
                idempotencyGuard);
        service = new ReportRunServiceImpl(tx, runMapper, definitionMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(eq(ReportRunConstants.NUMBER_RUN), isNull()))
                .thenReturn("GAD-RRUN000001");
        when(runMapper.update(isNull(), any())).thenReturn(1);
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L, 3, 4001L, "ACTIVE"));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportDefinition definition(long companyId, int version, Long datasetId,
                                               String status) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(3001L);
        definition.setCompanyId(companyId);
        definition.setVersion(version);
        definition.setDatasetId(datasetId);
        definition.setReportStatus(status);
        return definition;
    }

    private static ReportRunCreateRequest createRequest() {
        ReportRunCreateRequest request = new ReportRunCreateRequest();
        request.setCompanyId(1L);
        request.setReportId(3001L);
        request.setExecutionType("manual");
        request.setQueryParameters("{\"month\":1}");
        request.setDataScopeSnapshot("{\"deptIds\":[10]}");
        return request;
    }

    private static ReportRun run(long id, long companyId, String status) {
        ReportRun run = new ReportRun();
        run.setId(id);
        run.setCompanyId(companyId);
        run.setRunNo("GAD-RRUN000001");
        run.setReportId(3001L);
        run.setReportVersion(3);
        run.setDatasetId(4001L);
        run.setExecutionType("MANUAL");
        run.setCurrencyView("ORIGINAL");
        run.setExecutionStatus(status);
        run.setExecutedBy(2L);
        run.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        return run;
    }

    private static ReportRunActionRequest actionRequest() {
        ReportRunActionRequest request = new ReportRunActionRequest();
        request.setCompanyId(1L);
        return request;
    }

    @Test
    void create_snapshotsVersionDatasetAndPendingStatusWithNumber() {
        when(runMapper.insert(any(ReportRun.class))).thenAnswer(invocation -> {
            ReportRun entity = invocation.getArgument(0);
            entity.setId(9101L);
            return 1;
        });
        String id = service.create(createRequest(), "k");
        assertEquals("9101", id);
        ArgumentCaptor<ReportRun> captor = ArgumentCaptor.forClass(ReportRun.class);
        verify(runMapper).insert(captor.capture());
        ReportRun saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RRUN000001", saved.getRunNo());
        assertEquals(3, saved.getReportVersion());
        assertEquals(4001L, saved.getDatasetId());
        assertEquals("MANUAL", saved.getExecutionType());
        assertEquals("{\"month\":1}", saved.getQueryParameters());
        assertEquals("{\"deptIds\":[10]}", saved.getDataScopeSnapshot());
        assertEquals("ORIGINAL", saved.getCurrencyView());
        assertNull(saved.getBaseCurrencyCode());
        assertNull(saved.getExchangeRateDate());
        assertEquals(2L, saved.getExecutedBy());
        assertEquals("PENDING", saved.getExecutionStatus());
        assertNotNull(saved.getCreatedAt());
        verify(numberGenerator).next(ReportRunConstants.NUMBER_RUN, null);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9101L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("PENDING"), eq(ReportRunConstants.ACTION_CREATE), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9101L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsManualRunNo() {
        ReportRunCreateRequest request = createRequest();
        request.setRunNo("GAD-RRUN999999");
        assertMessage("运行编号由系统生成，不允许手工填写", () -> service.create(request, "k"));
        verify(runMapper, never()).insert(any(ReportRun.class));
    }

    @Test
    void create_rejectsMissingForeignOrArchivedReport() {
        when(definitionMapper.selectById(3001L)).thenReturn(null);
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        when(definitionMapper.selectById(3001L)).thenReturn(definition(2L, 1, null, "ACTIVE"));
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L, 1, null, "ARCHIVED"));
        assertMessage("已归档(ARCHIVED)的报表不允许运行", () -> service.create(createRequest(), "k"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_rejectsVersionAndDatasetMismatch() {
        ReportRunCreateRequest badVersion = createRequest();
        badVersion.setReportVersion(2);
        assertMessage("报表版本与当前定义版本不一致，请刷新后重试",
                () -> service.create(badVersion, "k"));

        ReportRunCreateRequest badDataset = createRequest();
        badDataset.setDatasetId(4999L);
        assertMessage("数据集ID与报表定义不一致", () -> service.create(badDataset, "k"));

        ReportRunCreateRequest badDatasetId = createRequest();
        badDatasetId.setDatasetId(0L);
        assertMessage("数据集ID格式不正确", () -> service.create(badDatasetId, "k"));
        verify(runMapper, never()).insert(any(ReportRun.class));
    }

    @Test
    void create_originalViewForbidsBaseCurrencyAndRateDate() {
        ReportRunCreateRequest withCurrency = createRequest();
        withCurrency.setBaseCurrencyCode("CNY");
        assertMessage("原始币种视图(ORIGINAL)不允许填写本位币与汇率日期",
                () -> service.create(withCurrency, "k"));

        ReportRunCreateRequest withDate = createRequest();
        withDate.setCurrencyView("ORIGINAL");
        withDate.setExchangeRateDate(LocalDate.of(2026, 1, 31));
        assertMessage("原始币种视图(ORIGINAL)不允许填写本位币与汇率日期",
                () -> service.create(withDate, "k"));
        verify(runMapper, never()).insert(any(ReportRun.class));
    }

    @Test
    void create_baseViewRequiresThreeLetterCurrency() {
        ReportRunCreateRequest missing = createRequest();
        missing.setCurrencyView("BASE");
        assertMessage("基础币种不能为空", () -> service.create(missing, "k"));

        ReportRunCreateRequest invalid = createRequest();
        invalid.setCurrencyView("BASE");
        invalid.setBaseCurrencyCode("RMB1");
        assertMessage("基础币种必须为 3 位大写字母代码：RMB1",
                () -> service.create(invalid, "k"));

        when(runMapper.insert(any(ReportRun.class))).thenAnswer(invocation -> {
            ReportRun entity = invocation.getArgument(0);
            entity.setId(9102L);
            return 1;
        });
        ReportRunCreateRequest valid = createRequest();
        valid.setCurrencyView("base");
        valid.setBaseCurrencyCode("usd");
        service.create(valid, "k");
        ArgumentCaptor<ReportRun> captor = ArgumentCaptor.forClass(ReportRun.class);
        verify(runMapper).insert(captor.capture());
        assertEquals("BASE", captor.getValue().getCurrencyView());
        assertEquals("USD", captor.getValue().getBaseCurrencyCode());
        assertNull(captor.getValue().getExchangeRateDate());
    }

    @Test
    void create_mixedViewRequiresCurrencyAndExchangeRateDate() {
        ReportRunCreateRequest missingRateDate = createRequest();
        missingRateDate.setCurrencyView("MIXED");
        missingRateDate.setBaseCurrencyCode("USD");
        assertMessage("混合币种视图(MIXED)必须填写汇率日期",
                () -> service.create(missingRateDate, "k"));

        when(runMapper.insert(any(ReportRun.class))).thenAnswer(invocation -> {
            ReportRun entity = invocation.getArgument(0);
            entity.setId(9103L);
            return 1;
        });
        ReportRunCreateRequest valid = createRequest();
        valid.setCurrencyView("MIXED");
        valid.setBaseCurrencyCode("usd");
        valid.setExchangeRateDate(LocalDate.of(2026, 1, 31));
        service.create(valid, "k");
        ArgumentCaptor<ReportRun> captor = ArgumentCaptor.forClass(ReportRun.class);
        verify(runMapper).insert(captor.capture());
        assertEquals("MIXED", captor.getValue().getCurrencyView());
        assertEquals("USD", captor.getValue().getBaseCurrencyCode());
        assertEquals(LocalDate.of(2026, 1, 31), captor.getValue().getExchangeRateDate());
    }

    @Test
    void create_rejectsOtherExecutorInvalidTypeAndInvalidJson() {
        ReportRunCreateRequest otherExecutor = createRequest();
        otherExecutor.setExecutedBy(9L);
        assertMessage("执行人必须为当前操作人", () -> service.create(otherExecutor, "k"));

        ReportRunCreateRequest badType = createRequest();
        badType.setExecutionType("BAD");
        assertMessage("执行方式不正确：BAD", () -> service.create(badType, "k"));

        ReportRunCreateRequest badJson = createRequest();
        badJson.setQueryParameters("{bad");
        assertMessage("查询参数快照必须是合法的 JSON", () -> service.create(badJson, "k"));

        ReportRunCreateRequest badScope = createRequest();
        badScope.setDataScopeSnapshot("not-json");
        assertMessage("数据权限范围快照必须是合法的 JSON", () -> service.create(badScope, "k"));

        ReportRunCreateRequest badCurrencyView = createRequest();
        badCurrencyView.setCurrencyView("FREE");
        assertMessage("币种视图不正确：FREE", () -> service.create(badCurrencyView, "k"));
        verify(runMapper, never()).insert(any(ReportRun.class));
    }

    @Test
    void create_replaysAndTranslatesDuplicateKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(555L);
        assertEquals("555", service.create(createRequest(), "k"));
        verify(runMapper, never()).insert(any(ReportRun.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(runMapper.insert(any(ReportRun.class))).thenThrow(new DuplicateKeyException("dup"));
        assertMessage("报表运行编号已存在", () -> service.create(createRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void start_movesPendingToRunningWithAuditAndRecord() {
        ReportRun current = run(9101L, 1L, "PENDING");
        when(runMapper.selectById(9101L)).thenReturn(current);
        when(runMapper.lockById(9101L)).thenReturn(current);
        service.start(1L, 9101L, actionRequest(), "k");
        verify(runMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9101L), eq(StatusLog.DIM_BUSINESS),
                eq("PENDING"), eq("RUNNING"), eq(ReportRunConstants.ACTION_START), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9101L), eq(1L), eq(2L));
    }

    @Test
    void start_rejectsNonPendingAndCasConflict() {
        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 1L, "RUNNING"));
        assertMessage("仅待执行(PENDING)的报表运行可开始，当前状态：RUNNING",
                () -> service.start(1L, 9101L, actionRequest(), "k"));

        ReportRun current = run(9101L, 1L, "PENDING");
        when(runMapper.selectById(9101L)).thenReturn(current);
        when(runMapper.lockById(9101L)).thenReturn(current);
        when(runMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表运行记录已被他人修改或删除，请刷新后重试",
                () -> service.start(1L, 9101L, actionRequest(), "k"));
    }

    @Test
    void complete_recordsCountsDurationWithAudit() {
        ReportRun current = run(9101L, 1L, "RUNNING");
        when(runMapper.selectById(9101L)).thenReturn(current);
        when(runMapper.lockById(9101L)).thenReturn(current);
        ReportRunActionRequest request = actionRequest();
        request.setResultCount(128L);
        request.setExecutionDurationMs(3600L);
        service.complete(1L, 9101L, request, "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9101L), eq(StatusLog.DIM_BUSINESS),
                eq("RUNNING"), eq("SUCCESS"), eq(ReportRunConstants.ACTION_COMPLETE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9101L), eq(1L), eq(2L));
    }

    @Test
    void complete_rejectsNonRunningAndNegativeCounters() {
        ReportRunActionRequest negative = actionRequest();
        negative.setResultCount(-1L);
        assertMessage("结果行数不能为负数", () -> service.complete(1L, 9101L, negative, "k"));

        ReportRunActionRequest negativeDuration = actionRequest();
        negativeDuration.setExecutionDurationMs(-5L);
        assertMessage("执行耗时不能为负数",
                () -> service.complete(1L, 9101L, negativeDuration, "k"));

        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 1L, "PENDING"));
        assertMessage("仅执行中(RUNNING)的报表运行可完成，当前状态：PENDING",
                () -> service.complete(1L, 9101L, actionRequest(), "k"));
        verify(runMapper, never()).update(isNull(), any());
    }

    @Test
    void fail_requiresErrorMessageAndRunningState() {
        ReportRunActionRequest blank = actionRequest();
        blank.setErrorMessage("  ");
        assertMessage("失败原因不能为空", () -> service.fail(1L, 9101L, blank, "k"));

        when(runMapper.selectById(9101L)).thenReturn(run(9101L, 1L, "PENDING"));
        ReportRunActionRequest request = actionRequest();
        request.setErrorMessage("数据源超时");
        assertMessage("仅执行中(RUNNING)的报表运行可标记失败，当前状态：PENDING",
                () -> service.fail(1L, 9101L, request, "k"));

        ReportRun current = run(9101L, 1L, "RUNNING");
        when(runMapper.selectById(9101L)).thenReturn(current);
        when(runMapper.lockById(9101L)).thenReturn(current);
        service.fail(1L, 9101L, request, "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9101L), eq(StatusLog.DIM_BUSINESS),
                eq("RUNNING"), eq("FAILED"), eq(ReportRunConstants.ACTION_FAIL), eq(operator),
                anyString());
    }

    @Test
    void cancel_allowsPendingOrRunningAndRejectsTerminal() {
        ReportRun pending = run(9101L, 1L, "PENDING");
        when(runMapper.selectById(9101L)).thenReturn(pending);
        when(runMapper.lockById(9101L)).thenReturn(pending);
        service.cancel(1L, 9101L, actionRequest(), "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9101L), eq(StatusLog.DIM_BUSINESS),
                eq("PENDING"), eq("CANCELLED"), eq(ReportRunConstants.ACTION_CANCEL),
                eq(operator), anyString());

        ReportRun running = run(9102L, 1L, "RUNNING");
        when(runMapper.selectById(9102L)).thenReturn(running);
        when(runMapper.lockById(9102L)).thenReturn(running);
        service.cancel(1L, 9102L, actionRequest(), "k");

        when(runMapper.selectById(9103L)).thenReturn(run(9103L, 1L, "SUCCESS"));
        assertMessage("当前状态 SUCCESS 不允许取消报表运行",
                () -> service.cancel(1L, 9103L, actionRequest(), "k"));
        when(runMapper.selectById(9104L)).thenReturn(run(9104L, 1L, "FAILED"));
        assertMessage("当前状态 FAILED 不允许取消报表运行",
                () -> service.cancel(1L, 9104L, actionRequest(), "k"));
    }

    @Test
    void detail_enforcesCompanyIsolationAndMapsSnapshot() {
        ReportRun run = run(9101L, 1L, "SUCCESS");
        run.setResultCount(12L);
        run.setExecutionDurationMs(900L);
        run.setCurrencyView("MIXED");
        run.setBaseCurrencyCode("USD");
        run.setExchangeRateDate(LocalDate.of(2026, 1, 31));
        when(runMapper.selectById(9101L)).thenReturn(run);
        ReportRunVO vo = service.detail(1L, 9101L);
        assertEquals("9101", vo.getId());
        assertEquals("GAD-RRUN000001", vo.getRunNo());
        assertEquals(Integer.valueOf(3), vo.getReportVersion());
        assertEquals("4001", vo.getDatasetId());
        assertEquals("MIXED", vo.getCurrencyView());
        assertEquals("USD", vo.getBaseCurrencyCode());
        assertEquals("2026-01-31", vo.getExchangeRateDate());
        assertEquals(Long.valueOf(12L), vo.getResultCount());

        when(runMapper.selectById(9102L)).thenReturn(run(9102L, 2L, "SUCCESS"));
        assertMessage("报表运行记录不存在或无权访问", () -> service.detail(1L, 9102L));
        when(runMapper.selectById(9103L)).thenReturn(null);
        assertMessage("报表运行记录不存在或无权访问", () -> service.detail(1L, 9103L));
    }

    @Test
    void page_validatesFiltersAndMapsRecords() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        ReportRunQuery badType = new ReportRunQuery();
        badType.setCompanyId(1L);
        badType.setExecutionType("BAD");
        assertMessage("执行方式不正确：BAD", () -> service.page(badType));
        ReportRunQuery badStatus = new ReportRunQuery();
        badStatus.setCompanyId(1L);
        badStatus.setExecutionStatus("BAD");
        assertMessage("执行状态不正确：BAD", () -> service.page(badStatus));

        when(runMapper.selectPage(any(), any())).thenReturn(null);
        ReportRunQuery empty = new ReportRunQuery();
        empty.setCompanyId(1L);
        assertEquals(0L, service.page(empty).getTotal());

        Page<ReportRun> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(run(9101L, 1L, "PENDING")));
        when(runMapper.selectPage(any(), any())).thenReturn(page);
        ReportRunQuery query = new ReportRunQuery();
        query.setCompanyId(1L);
        query.setExecutionStatus("pending");
        query.setKeyword("GAD-RRUN");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9101", result.getRecords().get(0).getId());
    }

    @Test
    void actions_enforceCompanyResolutionAndWritableScope() {
        ReportRunActionRequest mismatch = new ReportRunActionRequest();
        mismatch.setCompanyId(2L);
        assertMessage("公司ID不一致", () -> service.start(1L, 9101L, mismatch, "k"));
        assertMessage("缺少公司ID", () -> service.start(null, 9101L, new ReportRunActionRequest(), "k"));

        ReportRun current = run(9101L, 1L, "PENDING");
        when(runMapper.selectById(9101L)).thenReturn(current);
        when(runMapper.lockById(9101L)).thenReturn(current);
        service.start(null, 9101L, actionRequest(), "k");
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }
}
