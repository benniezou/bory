package com.bory.gad.report.snapshot;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportSnapshotBatch;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchActionRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchCreateRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchQuery;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotBatchMapper;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotDataMapper;
import com.bory.gad.report.snapshot.service.impl.ReportSnapshotBatchServiceImpl;
import com.bory.gad.report.snapshot.service.impl.ReportSnapshotBatchTxService;
import com.bory.gad.report.snapshot.vo.ReportSnapshotBatchVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 统计快照批次守卫（GAD-11 批次9C）：
 * 发号拒绝手工填写；口径明确标记（快照类型/币种视图/本位币+汇率日期）；GENERATING→SUCCESS/FAILED；
 * 完成后同范围历史 SUCCESS 批次标记 SUPERSEDED（追加式版本不覆盖）；公司隔离；行锁+CAS+审计+幂等；不物理删除。
 */
class ReportSnapshotBatchGuardTest extends ReportSnapshotGuardTestBase {

    private static final String BIZ = ReportSnapshotConstants.BIZ_SNAPSHOT_BATCH;

    private ReportSnapshotBatchMapper batchMapper;
    private ReportSnapshotDataMapper dataMapper;
    private BusinessNumberGenerator numberGenerator;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportSnapshotBatchServiceImpl service;

    @BeforeEach
    void setUp() {
        batchMapper = mock(ReportSnapshotBatchMapper.class);
        dataMapper = mock(ReportSnapshotDataMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportSnapshotBatchTxService tx = new ReportSnapshotBatchTxService(batchMapper, dataMapper,
                numberGenerator, auditTrail, idempotencyGuard);
        service = new ReportSnapshotBatchServiceImpl(tx, batchMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next(eq(ReportSnapshotConstants.NUMBER_SNAPSHOT), isNull()))
                .thenReturn("GAD-RSNP000001");
        when(batchMapper.selectCount(any())).thenReturn(0L);
        when(dataMapper.selectCount(any())).thenReturn(0L);
        when(batchMapper.selectList(any())).thenReturn(List.of());
        when(batchMapper.update(isNull(), any())).thenReturn(1);
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportSnapshotBatchCreateRequest createRequest() {
        ReportSnapshotBatchCreateRequest request = new ReportSnapshotBatchCreateRequest();
        request.setCompanyId(1L);
        request.setSnapshotDomain("GAD");
        request.setSnapshotType("monthly");
        request.setPeriodCode("2026-12");
        request.setDataCutoffAt(LocalDateTime.of(2026, 12, 31, 23, 59));
        return request;
    }

    private static ReportSnapshotBatchActionRequest actionRequest() {
        ReportSnapshotBatchActionRequest request = new ReportSnapshotBatchActionRequest();
        request.setCompanyId(1L);
        return request;
    }

    private static ReportSnapshotBatch batch(long id, Long companyId, String status) {
        ReportSnapshotBatch batch = new ReportSnapshotBatch();
        batch.setId(id);
        batch.setCompanyId(companyId);
        batch.setSnapshotNo("GAD-RSNP000001");
        batch.setSnapshotDomain("GAD");
        batch.setSnapshotType("MONTHLY");
        batch.setPeriodCode("2026-12");
        batch.setDataCutoffAt(LocalDateTime.of(2026, 12, 31, 23, 59));
        batch.setCurrencyView("ORIGINAL");
        batch.setSnapshotStatus(status);
        batch.setRecordCount(0L);
        batch.setCreatedAt(LocalDateTime.of(2026, 12, 31, 10, 0));
        return batch;
    }

    // ------------------------------------------------------------ 创建

    @Test
    void create_defaultsOriginalViewGeneratesNumberAndAudits() {
        when(batchMapper.insert(any(ReportSnapshotBatch.class))).thenAnswer(invocation -> {
            ReportSnapshotBatch entity = invocation.getArgument(0);
            entity.setId(7101L);
            return 1;
        });
        String id = service.create(createRequest(), "k");
        assertEquals("7101", id);
        ArgumentCaptor<ReportSnapshotBatch> captor =
                ArgumentCaptor.forClass(ReportSnapshotBatch.class);
        verify(batchMapper).insert(captor.capture());
        ReportSnapshotBatch saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RSNP000001", saved.getSnapshotNo());
        assertEquals("GAD", saved.getSnapshotDomain());
        assertEquals("MONTHLY", saved.getSnapshotType());
        assertEquals("2026-12", saved.getPeriodCode());
        assertEquals(LocalDateTime.of(2026, 12, 31, 23, 59), saved.getDataCutoffAt());
        assertEquals("ORIGINAL", saved.getCurrencyView());
        assertNull(saved.getBaseCurrencyCode());
        assertNull(saved.getExchangeRateDate());
        assertEquals("GENERATING", saved.getSnapshotStatus());
        assertEquals(0L, saved.getRecordCount());
        assertNull(saved.getErrorMessage());
        assertNotNull(saved.getCreatedAt());
        verify(numberGenerator).next(ReportSnapshotConstants.NUMBER_SNAPSHOT, null);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(7101L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("GENERATING"), eq(ReportSnapshotConstants.ACTION_CREATE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(7101L), eq(1L), eq(2L));
    }

    @Test
    void create_baseViewKeepsFinancialBaseCurrencyAndRateDate() {
        when(batchMapper.insert(any(ReportSnapshotBatch.class))).thenAnswer(invocation -> {
            ReportSnapshotBatch entity = invocation.getArgument(0);
            entity.setId(7102L);
            return 1;
        });
        ReportSnapshotBatchCreateRequest request = createRequest();
        request.setCurrencyView("base");
        request.setBaseCurrencyCode("cny");
        request.setExchangeRateDate(LocalDate.of(2026, 12, 31));
        assertEquals("7102", service.create(request, "k"));
        ArgumentCaptor<ReportSnapshotBatch> captor =
                ArgumentCaptor.forClass(ReportSnapshotBatch.class);
        verify(batchMapper).insert(captor.capture());
        assertEquals("BASE", captor.getValue().getCurrencyView());
        assertEquals("CNY", captor.getValue().getBaseCurrencyCode());
        assertEquals(LocalDate.of(2026, 12, 31), captor.getValue().getExchangeRateDate());
    }

    @Test
    void create_rejectsBaseViewWithoutCurrencyOrRateDate() {
        ReportSnapshotBatchCreateRequest missingCurrency = createRequest();
        missingCurrency.setCurrencyView("BASE");
        assertMessage("本位币不能为空", () -> service.create(missingCurrency, "k"));

        ReportSnapshotBatchCreateRequest badCurrency = createRequest();
        badCurrency.setCurrencyView("BASE");
        badCurrency.setBaseCurrencyCode("RMB1");
        assertMessage("必须为 3 位大写字母代码", () -> service.create(badCurrency, "k"));

        ReportSnapshotBatchCreateRequest missingDate = createRequest();
        missingDate.setCurrencyView("BASE");
        missingDate.setBaseCurrencyCode("CNY");
        assertMessage("折算视图(BASE)必须填写汇率日期", () -> service.create(missingDate, "k"));
        verify(batchMapper, never()).insert(any(ReportSnapshotBatch.class));
    }

    @Test
    void create_rejectsMissingRequiredFieldsAndInvalidEnums() {
        ReportSnapshotBatchCreateRequest noDomain = createRequest();
        noDomain.setSnapshotDomain(" ");
        assertMessage("快照域不能为空", () -> service.create(noDomain, "k"));

        ReportSnapshotBatchCreateRequest noType = createRequest();
        noType.setSnapshotType(null);
        assertMessage("快照类型不能为空", () -> service.create(noType, "k"));

        ReportSnapshotBatchCreateRequest badType = createRequest();
        badType.setSnapshotType("REALTIME");
        assertMessage("快照类型不正确：REALTIME", () -> service.create(badType, "k"));

        ReportSnapshotBatchCreateRequest noPeriod = createRequest();
        noPeriod.setPeriodCode(null);
        assertMessage("统计期间不能为空", () -> service.create(noPeriod, "k"));

        ReportSnapshotBatchCreateRequest noCutoff = createRequest();
        noCutoff.setDataCutoffAt(null);
        assertMessage("数据截止时间不能为空", () -> service.create(noCutoff, "k"));

        ReportSnapshotBatchCreateRequest badView = createRequest();
        badView.setCurrencyView("MIXED");
        assertMessage("币种视图不正确：MIXED", () -> service.create(badView, "k"));
    }

    @Test
    void create_rejectsOverlongDomainAndPeriod() {
        ReportSnapshotBatchCreateRequest longDomain = createRequest();
        longDomain.setSnapshotDomain("D".repeat(33));
        assertMessage("快照域超长，最多 32 字符", () -> service.create(longDomain, "k"));

        ReportSnapshotBatchCreateRequest longPeriod = createRequest();
        longPeriod.setPeriodCode("P".repeat(33));
        assertMessage("统计期间超长，最多 32 字符", () -> service.create(longPeriod, "k"));
    }

    @Test
    void create_rejectsInvalidCompanyIdAndChecksWritableScope() {
        ReportSnapshotBatchCreateRequest badCompany = createRequest();
        badCompany.setCompanyId(0L);
        assertMessage("公司ID格式不正确", () -> service.create(badCompany, "k"));
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
    }

    @Test
    void create_groupLevelSkipsCompanyAuditAndWritableCheck() {
        when(batchMapper.insert(any(ReportSnapshotBatch.class))).thenAnswer(invocation -> {
            ReportSnapshotBatch entity = invocation.getArgument(0);
            entity.setId(7103L);
            return 1;
        });
        ReportSnapshotBatchCreateRequest request = createRequest();
        request.setCompanyId(null);
        assertEquals("7103", service.create(request, "k"));
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(7103L), isNull(),
                eq(2L));
    }

    @Test
    void create_rejectsDuplicateSnapshotNoFromPrecheckAndUniqueKey() {
        when(batchMapper.selectCount(any())).thenReturn(1L);
        assertMessage("快照批次编号已存在", () -> service.create(createRequest(), "k"));
        verify(batchMapper, never()).insert(any(ReportSnapshotBatch.class));

        when(batchMapper.selectCount(any())).thenReturn(0L);
        when(batchMapper.insert(any(ReportSnapshotBatch.class)))
                .thenThrow(new DuplicateKeyException("uk_gad_report_snapshot_no"));
        assertMessage("快照批次编号已存在", () -> service.create(createRequest(), "k"));
    }

    @Test
    void create_replaysIdempotentResultWithoutInserting() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(88L);
        assertEquals("88", service.create(createRequest(), "k"));
        verify(batchMapper, never()).insert(any(ReportSnapshotBatch.class));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_requiresIdempotencyKey() {
        when(idempotencyGuard.requireKey(null)).thenThrow(new ServiceException("幂等键不能为空"));
        assertMessage("幂等键不能为空", () -> service.create(createRequest(), null));
        verify(batchMapper, never()).insert(any(ReportSnapshotBatch.class));
    }

    @Test
    void create_acceptsManualSnapshotTypeForRealtimeAndMonthlyMarking() {
        when(batchMapper.insert(any(ReportSnapshotBatch.class))).thenAnswer(invocation -> {
            ReportSnapshotBatch entity = invocation.getArgument(0);
            entity.setId(7104L);
            return 1;
        });
        ReportSnapshotBatchCreateRequest manual = createRequest();
        manual.setSnapshotType("manual");
        service.create(manual, "k");
        ArgumentCaptor<ReportSnapshotBatch> captor =
                ArgumentCaptor.forClass(ReportSnapshotBatch.class);
        verify(batchMapper).insert(captor.capture());
        assertEquals("MANUAL", captor.getValue().getSnapshotType());
    }

    // ------------------------------------------------------------ 完成 / 重算追加生效

    @Test
    void complete_marksSuccessAndSupersedesPriorHistoricalSnapshots() {
        ReportSnapshotBatch current = batch(7201L, 1L, "GENERATING");
        ReportSnapshotBatch prior = batch(6001L, 1L, "SUCCESS");
        when(batchMapper.selectById(7201L)).thenReturn(current);
        when(batchMapper.lockById(7201L)).thenReturn(current);
        when(batchMapper.selectList(any())).thenReturn(List.of(prior));
        ReportSnapshotBatchActionRequest request = actionRequest();
        request.setRecordCount(12L);
        service.complete(1L, 7201L, request, "k");

        // 新批次转为 SUCCESS + 历史批次 CAS 更新为 SUPERSEDED
        verify(batchMapper, org.mockito.Mockito.times(2)).update(isNull(), any());
        verify(dataMapper, never()).selectCount(any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(6001L), eq(StatusLog.DIM_BUSINESS),
                eq("SUCCESS"), eq("SUPERSEDED"), eq(ReportSnapshotConstants.ACTION_SUPERSEDE),
                eq(operator), anyString());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(7201L), eq(StatusLog.DIM_BUSINESS),
                eq("GENERATING"), eq("SUCCESS"), eq(ReportSnapshotConstants.ACTION_COMPLETE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(7201L), eq(1L), eq(2L));
    }

    @Test
    void complete_usesDetailCountWhenRecordCountOmitted() {
        ReportSnapshotBatch current = batch(7202L, 1L, "GENERATING");
        when(batchMapper.selectById(7202L)).thenReturn(current);
        when(batchMapper.lockById(7202L)).thenReturn(current);
        when(dataMapper.selectCount(any())).thenReturn(5L);
        service.complete(1L, 7202L, actionRequest(), "k");
        verify(dataMapper).selectCount(any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(7202L), eq(StatusLog.DIM_BUSINESS),
                eq("GENERATING"), eq("SUCCESS"), eq(ReportSnapshotConstants.ACTION_COMPLETE),
                eq(operator), anyString());
    }

    @Test
    void complete_rejectsNegativeRecordCount() {
        ReportSnapshotBatchActionRequest request = actionRequest();
        request.setRecordCount(-1L);
        assertMessage("快照记录数不能为负数", () -> service.complete(1L, 7201L, request, "k"));
        verify(batchMapper, never()).lockById(anyLong());
    }

    @Test
    void complete_rejectsNonGeneratingStatusForEveryClosedState() {
        for (String status : List.of("SUCCESS", "FAILED", "SUPERSEDED")) {
            ReportSnapshotBatch current = batch(7203L, 1L, status);
            when(batchMapper.selectById(7203L)).thenReturn(current);
            assertMessage("仅生成中(GENERATING)的快照批次可标记成功，当前状态：" + status,
                    () -> service.complete(1L, 7203L, actionRequest(), "k"));
        }
        verify(batchMapper, never()).lockById(anyLong());
        verify(batchMapper, never()).update(any(), any());
    }

    @Test
    void complete_rejectsCrossCompanyBatchAndPathBodyConflict() {
        when(batchMapper.selectById(7204L)).thenReturn(batch(7204L, 2L, "GENERATING"));
        assertMessage("快照批次不存在或无权访问",
                () -> service.complete(1L, 7204L, actionRequest(), "k"));

        ReportSnapshotBatchActionRequest conflicting = new ReportSnapshotBatchActionRequest();
        conflicting.setCompanyId(2L);
        assertMessage("公司ID不一致", () -> service.complete(1L, 7204L, conflicting, "k"));

        ReportSnapshotBatchActionRequest invalid = new ReportSnapshotBatchActionRequest();
        invalid.setCompanyId(0L);
        assertMessage("公司ID格式不正确", () -> service.complete(1L, 7204L, invalid, "k"));
    }

    @Test
    void complete_throwsConflictWhenCasUpdatesZeroRows() {
        ReportSnapshotBatch current = batch(7205L, 1L, "GENERATING");
        when(batchMapper.selectById(7205L)).thenReturn(current);
        when(batchMapper.lockById(7205L)).thenReturn(current);
        when(batchMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("统计快照批次已被他人修改或删除，请刷新后重试",
                () -> service.complete(1L, 7205L, actionRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void complete_replaysIdempotentResultWithoutStateChange() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7201L);
        service.complete(1L, 7201L, actionRequest(), "k");
        verify(batchMapper, never()).selectById(anyLong());
        verify(batchMapper, never()).update(any(), any());
    }

    @Test
    void complete_groupLevelBatchSkipsAuditAndWritableCheck() {
        ReportSnapshotBatch current = batch(7206L, null, "GENERATING");
        when(batchMapper.selectById(7206L)).thenReturn(current);
        when(batchMapper.lockById(7206L)).thenReturn(current);
        service.complete(null, 7206L, new ReportSnapshotBatchActionRequest(), "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(7206L), isNull(),
                eq(2L));
    }

    // ------------------------------------------------------------ 失败

    @Test
    void fail_marksGeneratingBatchFailedWithErrorMessageAndAudit() {
        ReportSnapshotBatch current = batch(7301L, 1L, "GENERATING");
        when(batchMapper.selectById(7301L)).thenReturn(current);
        when(batchMapper.lockById(7301L)).thenReturn(current);
        ReportSnapshotBatchActionRequest request = actionRequest();
        request.setErrorMessage("数据源超时");
        service.fail(1L, 7301L, request, "k");
        verify(batchMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(7301L), eq(StatusLog.DIM_BUSINESS),
                eq("GENERATING"), eq("FAILED"), eq(ReportSnapshotConstants.ACTION_FAIL),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(7301L), eq(1L), eq(2L));
    }

    @Test
    void fail_requiresErrorMessageWithinLimit() {
        ReportSnapshotBatchActionRequest missing = actionRequest();
        assertMessage("失败原因不能为空", () -> service.fail(1L, 7301L, missing, "k"));

        ReportSnapshotBatchActionRequest tooLong = actionRequest();
        tooLong.setErrorMessage("E".repeat(2001));
        assertMessage("失败原因超长，最多 2000 字符",
                () -> service.fail(1L, 7301L, tooLong, "k"));
        verify(batchMapper, never()).selectById(anyLong());
    }

    @Test
    void fail_rejectsNonGeneratingStatus() {
        ReportSnapshotBatch current = batch(7302L, 1L, "FAILED");
        when(batchMapper.selectById(7302L)).thenReturn(current);
        ReportSnapshotBatchActionRequest request = actionRequest();
        request.setErrorMessage("超时");
        assertMessage("仅生成中(GENERATING)的快照批次可标记失败，当前状态：FAILED",
                () -> service.fail(1L, 7302L, request, "k"));
        verify(batchMapper, never()).lockById(anyLong());
    }

    @Test
    void fail_throwsConflictWhenCasUpdatesZeroRows() {
        ReportSnapshotBatch current = batch(7303L, 1L, "GENERATING");
        when(batchMapper.selectById(7303L)).thenReturn(current);
        when(batchMapper.lockById(7303L)).thenReturn(current);
        when(batchMapper.update(isNull(), any())).thenReturn(0);
        ReportSnapshotBatchActionRequest request = actionRequest();
        request.setErrorMessage("超时");
        assertMessage("统计快照批次已被他人修改或删除，请刷新后重试",
                () -> service.fail(1L, 7303L, request, "k"));
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_enforcesCompanyIsolationAndAllowsGroupLevelRecords() {
        when(batchMapper.selectById(7401L)).thenReturn(batch(7401L, 1L, "SUCCESS"));
        ReportSnapshotBatchVO own = service.detail(1L, 7401L);
        assertEquals("7401", own.getId());
        assertEquals("GAD-RSNP000001", own.getSnapshotNo());
        assertMessage("快照批次不存在或无权访问", () -> service.detail(2L, 7401L));

        when(batchMapper.selectById(7402L)).thenReturn(batch(7402L, null, "SUCCESS"));
        assertEquals("7402", service.detail(2L, 7402L).getId());
        assertMessage("缺少公司ID", () -> service.detail(null, 7402L));
        assertMessage("快照批次ID不能为空", () -> service.detail(1L, 0L));
    }

    @Test
    void page_requiresCompanyAndMapsRecords() {
        ReportSnapshotBatchQuery query = new ReportSnapshotBatchQuery();
        assertMessage("缺少公司ID", () -> service.page(query));
        query.setCompanyId(1L);
        query.setSnapshotType("monthly");
        query.setSnapshotStatus("success");
        query.setCurrencyView("base");
        query.setKeyword("RSNP");
        Page<ReportSnapshotBatch> page = new Page<>(1, 10);
        page.setRecords(List.of(batch(7403L, 1L, "SUCCESS")));
        page.setTotal(1);
        when(batchMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("GAD-RSNP000001", result.getRecords().get(0).getSnapshotNo());
    }

    @Test
    void page_rejectsInvalidFilters() {
        ReportSnapshotBatchQuery badType = new ReportSnapshotBatchQuery();
        badType.setCompanyId(1L);
        badType.setSnapshotType("HOURLY");
        assertMessage("快照类型不正确：HOURLY", () -> service.page(badType));

        ReportSnapshotBatchQuery badStatus = new ReportSnapshotBatchQuery();
        badStatus.setCompanyId(1L);
        badStatus.setSnapshotStatus("DONE");
        assertMessage("快照状态不正确：DONE", () -> service.page(badStatus));

        ReportSnapshotBatchQuery badView = new ReportSnapshotBatchQuery();
        badView.setCompanyId(1L);
        badView.setCurrencyView("USD");
        assertMessage("币种视图不正确：USD", () -> service.page(badView));

        ReportSnapshotBatchQuery longDomain = new ReportSnapshotBatchQuery();
        longDomain.setCompanyId(1L);
        longDomain.setSnapshotDomain("D".repeat(33));
        assertMessage("快照域超长，最多 32 字符", () -> service.page(longDomain));
    }

    @Test
    void stateMachine_onlyAllowsGeneratingToSuccessOrFailedAndSuccessToSuperseded() {
        assertTrue(ReportSnapshotConstants.canSnapshotTransit("GENERATING", "SUCCESS"));
        assertTrue(ReportSnapshotConstants.canSnapshotTransit("GENERATING", "FAILED"));
        assertTrue(ReportSnapshotConstants.canSnapshotTransit("SUCCESS", "SUPERSEDED"));
        assertFalse(ReportSnapshotConstants.canSnapshotTransit("SUCCESS", "GENERATING"));
        assertFalse(ReportSnapshotConstants.canSnapshotTransit("FAILED", "SUCCESS"));
        assertFalse(ReportSnapshotConstants.canSnapshotTransit("SUPERSEDED", "SUCCESS"));
        assertFalse(ReportSnapshotConstants.canSnapshotTransit("GENERATING", "SUPERSEDED"));
        assertTrue(ReportSnapshotConstants.canSummaryTransit("GENERATING", "SUCCESS"));
        assertFalse(ReportSnapshotConstants.canSummaryTransit("SUCCESS", "SUPERSEDED"));
    }
}
