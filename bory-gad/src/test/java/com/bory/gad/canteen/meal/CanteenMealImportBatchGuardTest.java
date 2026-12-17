package com.bory.gad.canteen.meal;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealImportBatch;
import com.bory.gad.canteen.meal.domain.CanteenMealImportLine;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.dto.CanteenMealImportBatchCreateRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealImportBatchQuery;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportBatchMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportLineMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.canteen.meal.service.impl.CanteenMealImportBatchServiceImpl;
import com.bory.gad.canteen.meal.service.impl.CanteenMealImportBatchTxService;
import com.bory.gad.canteen.meal.service.impl.CanteenMealSubsidyCalculator;
import com.bory.gad.canteen.meal.vo.CanteenMealImportBatchVO;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 就餐导入批次守卫：GAD_CANTEEN_MEAL_IMPORT 发号、UPLOADED→PRECHECKED→CONFIRMED→PROCESSING→COMPLETED/FAILED
 * 状态流转、取消仅非终态、确认人≠上传人、预检/执行计数与外部流水防重复消费。
 */
class CanteenMealImportBatchGuardTest extends CanteenMealGuardTestBase {

    private static final String BIZ_BATCH = CanteenMealConstants.BIZ_MEAL_IMPORT_BATCH;

    private static final String BIZ_RECORD = CanteenMealConstants.BIZ_MEAL_RECORD;

    private static final String VALID_SOURCE_SNAPSHOT = "{\"mealPeriodId\":2,"
            + "\"mealAt\":\"2026-12-17 12:00:00\",\"quantity\":1,\"grossAmount\":\"20.00\","
            + "\"employeeId\":100,\"employeeName\":\"张三\",\"departmentId\":5}";

    private CanteenMealImportBatchTxService txService;
    private CanteenMealImportBatchMapper batchMapper;
    private CanteenMealImportLineMapper lineMapper;
    private CanteenMapper canteenMapper;
    private CanteenMealPeriodMapper mealPeriodMapper;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private CanteenMealRecordMapper recordMapper;
    private ICanteenBusinessHistoryService businessHistoryService;
    private AuditTrail auditTrail;
    private BusinessNumberGenerator numberGenerator;
    private CanteenMealSubsidyCalculator subsidyCalculator;
    private CanteenMealImportBatchServiceImpl service;
    private CanteenMealImportBatchTxService batchTx;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenMealImportBatchTxService.class);
        batchMapper = mock(CanteenMealImportBatchMapper.class);
        lineMapper = mock(CanteenMealImportLineMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        mealPeriodMapper = mock(CanteenMealPeriodMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        recordMapper = mock(CanteenMealRecordMapper.class);
        businessHistoryService = mock(ICanteenBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        subsidyCalculator = mock(CanteenMealSubsidyCalculator.class);
        service = new CanteenMealImportBatchServiceImpl(txService, batchMapper, lineMapper, canteenMapper,
                mealPeriodMapper, idempotencyGuard, companyScopeResolver);
        batchTx = new CanteenMealImportBatchTxService(batchMapper, lineMapper, recordMapper,
                businessHistoryService, auditTrail, idempotencyGuard, numberGenerator, subsidyCalculator);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(null);
        when(canteenMapper.selectById(10L)).thenReturn(canteen(10L, 1L));
        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 10L, 1L));
        when(txService.create(any(), any(), any(), any(), any())).thenReturn(800L);
    }

    private static Canteen canteen(Long id, Long companyId) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        return canteen;
    }

    private static CanteenMealPeriod period(Long id, Long canteenId, Long companyId) {
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setId(id);
        period.setCanteenId(canteenId);
        period.setCompanyId(companyId);
        return period;
    }

    private static CanteenMealImportBatch batch(Long id, Long companyId, Long canteenId,
                                                String batchStatus, Long uploadedBy) {
        CanteenMealImportBatch batch = new CanteenMealImportBatch();
        batch.setId(id);
        batch.setCompanyId(companyId);
        batch.setBatchNo("GAD-CIM-000001");
        batch.setCanteenId(canteenId);
        batch.setSourceSystem("SAP");
        batch.setFileRelationId(50L);
        batch.setBatchStatus(batchStatus);
        batch.setUploadedBy(uploadedBy);
        batch.setUploadedAt(LocalDateTime.of(2026, 12, 17, 9, 0, 0));
        return batch;
    }

    private static CanteenMealImportLine line(Long id, Long batchId, Integer lineNo, String lineStatus,
                                              String sourceSnapshot) {
        CanteenMealImportLine line = new CanteenMealImportLine();
        line.setId(id);
        line.setBatchId(batchId);
        line.setLineNo(lineNo);
        line.setSourceRecordNo("SRC-" + id);
        line.setSourceSnapshot(sourceSnapshot);
        line.setLineStatus(lineStatus);
        return line;
    }

    private static CanteenMealImportLine normalizedLine(Long id, Long batchId, Integer lineNo,
                                                        String externalRecordNo) {
        CanteenMealImportLine line = line(id, batchId, lineNo, CanteenMealConstants.IMPORT_LINE_VALID,
                VALID_SOURCE_SNAPSHOT);
        line.setNormalizedSnapshot("{\"mealPeriodId\":2,\"mealAt\":\"2026-12-17 12:00:00\","
                + "\"quantity\":\"1\",\"grossAmount\":\"20.00\",\"currencyCode\":\"CNY\","
                + "\"dinerType\":\"EMPLOYEE\",\"mealMethod\":\"DINE_IN\",\"employeeId\":100,"
                + "\"employeeName\":\"张三\",\"departmentId\":5,\"externalRecordNo\":\""
                + externalRecordNo + "\",\"recordSource\":\"IMPORT\"}");
        return line;
    }

    private static CanteenMealRecord record(Long id, Long companyId, String externalRecordNo) {
        CanteenMealRecord record = new CanteenMealRecord();
        record.setId(id);
        record.setCompanyId(companyId);
        record.setExternalRecordNo(externalRecordNo);
        record.setRecordSource(CanteenMealConstants.RECORD_SOURCE_IMPORT);
        return record;
    }

    private static String snapshotWithPeriod(Long mealPeriodId) {
        return "{\"mealPeriodId\":" + mealPeriodId
                + ",\"mealAt\":\"2026-12-17 12:00:00\",\"quantity\":1,\"grossAmount\":\"20.00\"}";
    }

    private static CanteenMealImportBatchCreateRequest createRequest() {
        CanteenMealImportBatchCreateRequest request = new CanteenMealImportBatchCreateRequest();
        request.setCompanyId(1L);
        request.setCanteenId(10L);
        request.setSourceSystem("SAP");
        request.setFileRelationId(50L);
        return request;
    }

    private static CanteenActionRequest actionRequest(String reason) {
        CanteenActionRequest request = new CanteenActionRequest();
        request.setReason(reason);
        return request;
    }

    private static CanteenMealSubsidyCalculator.Result calculation(String subsidy) {
        CanteenMealSubsidyCalculator.Result result = new CanteenMealSubsidyCalculator.Result();
        result.setGrossAmount(new BigDecimal("20.00"));
        result.setSubsidyAmount(new BigDecimal(subsidy));
        result.setApplied(true);
        result.setEligibilityStatus(CanteenMealConstants.ELIGIBILITY_ACTIVE);
        result.setQualificationStatus(CanteenMealConstants.QUALIFICATION_ACTIVE);
        result.setEmployeeSubsidyId(900L);
        result.setRuleId(500L);
        result.setRuleCode("R-001");
        result.setRuleName("午餐补贴");
        result.setSubsidyMethod(CanteenMealConstants.METHOD_FIXED_AMOUNT);
        result.setRuleSubsidyAmount(new BigDecimal("5.00"));
        return result;
    }

    private static List<Object> params(Wrapper<?> wrapper) {
        AbstractWrapper<?, ?, ?> abstractWrapper = (AbstractWrapper<?, ?, ?>) wrapper;
        abstractWrapper.getTargetSql();
        return new ArrayList<>(abstractWrapper.getParamNameValuePairs().values());
    }

    // ------------------------------------------------------------ Imple 守卫

    @Test
    void create_setsUploadedDefaultsAndDelegatesWithDefaultReason() {
        String id = service.create(createRequest(), "k");

        assertEquals("800", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(canteenMapper).selectById(10L);
        ArgumentCaptor<CanteenMealImportBatch> batchCaptor =
                ArgumentCaptor.forClass(CanteenMealImportBatch.class);
        verify(txService).create(batchCaptor.capture(), eq(CanteenMealConstants.DEFAULT_CREATE_REASON),
                same(operator), eq("k"), any());
        CanteenMealImportBatch saved = batchCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals("SAP", saved.getSourceSystem());
        assertEquals(50L, saved.getFileRelationId());
        assertEquals(0, saved.getTotalCount());
        assertEquals(0, saved.getSuccessCount());
        assertEquals(0, saved.getFailureCount());
        assertEquals(CanteenMealConstants.IMPORT_BATCH_UPLOADED, saved.getBatchStatus());
        assertEquals(2L, saved.getUploadedBy());
        assertNotNull(saved.getUploadedAt());
    }

    @Test
    void create_replaysExistingIdempotentResultWithoutTouchingCanteen() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(800L);

        assertEquals("800", service.create(createRequest(), "k"));

        verify(canteenMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsForeignCanteenAndInvalidRequest() {
        when(canteenMapper.selectById(10L)).thenReturn(canteen(10L, 2L));
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        CanteenMealImportBatchCreateRequest blankSource = createRequest();
        blankSource.setSourceSystem("  ");
        assertEquals("来源系统不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankSource, "k")).getMessage());

        CanteenMealImportBatchCreateRequest missingCanteen = createRequest();
        missingCanteen.setCanteenId(null);
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingCanteen, "k")).getMessage());

        verify(txService, never()).create(any(), any(), any(), any(), any());
    }

    @Test
    void precheck_evaluatesPendingLinesIntoValidAndInvalidOutcomes() {
        CanteenMealImportBatch batch = batch(800L, 1L, 10L, "UPLOADED", 2L);
        when(batchMapper.selectById(800L)).thenReturn(batch);
        when(mealPeriodMapper.selectById(99L)).thenReturn(null);
        when(mealPeriodMapper.selectById(3L)).thenReturn(period(3L, 20L, 1L));
        when(mealPeriodMapper.selectById(4L)).thenReturn(period(4L, 10L, 2L));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(801L, 800L, 1, "PENDING", VALID_SOURCE_SNAPSHOT),
                line(802L, 800L, 2, "PENDING", snapshotWithPeriod(99L)),
                line(803L, 800L, 3, "PENDING", "not-json"),
                line(804L, 800L, 4, "PENDING", "[]"),
                line(805L, 800L, 5, "PENDING", snapshotWithPeriod(3L)),
                line(806L, 800L, 6, "PENDING", snapshotWithPeriod(4L)),
                line(807L, 800L, 7, "VALID", VALID_SOURCE_SNAPSHOT)));

        service.precheck(1L, 800L, actionRequest(" 预检批次 "), "k");

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<List<CanteenMealImportBatchTxService.PrecheckOutcome>> outcomesCaptor =
                (ArgumentCaptor) ArgumentCaptor.forClass(List.class);
        verify(txService).precheck(same(batch), outcomesCaptor.capture(), eq("预检批次"),
                same(operator), eq("k"), any());
        List<CanteenMealImportBatchTxService.PrecheckOutcome> outcomes =
                outcomesCaptor.getValue();
        assertEquals(7, outcomes.size());
        assertEquals(801L, outcomes.get(0).getLineId());
        assertEquals(CanteenMealConstants.IMPORT_LINE_VALID, outcomes.get(0).getLineStatus());
        assertNull(outcomes.get(0).getErrorMessage());
        assertTrue(outcomes.get(0).getNormalizedSnapshot().contains("\"externalRecordNo\":\"SRC-801\""));
        assertTrue(outcomes.get(0).getNormalizedSnapshot().contains("\"grossAmount\":\"20.00\""));
        assertTrue(outcomes.get(0).getNormalizedSnapshot().contains("\"mealAt\":\"2026-12-17 12:00:00\""));
        assertEquals(CanteenMealConstants.IMPORT_LINE_INVALID, outcomes.get(1).getLineStatus());
        assertEquals("餐次不存在或无权访问", outcomes.get(1).getErrorMessage());
        assertEquals("来源快照必须是合法的 JSON", outcomes.get(2).getErrorMessage());
        assertEquals("来源快照必须是合法的 JSON 对象", outcomes.get(3).getErrorMessage());
        assertEquals("餐次不属于导入批次餐厅", outcomes.get(4).getErrorMessage());
        assertEquals("餐次不存在或无权访问", outcomes.get(5).getErrorMessage());
        assertEquals("导入明细状态不允许预检", outcomes.get(6).getErrorMessage());
        verify(batchMapper, never()).update(any(), any());
    }

    @Test
    void precheck_rejectsNonUploadedBatchAndEmptyLines() {
        CanteenMealImportBatch prechecked = batch(800L, 1L, 10L, "PRECHECKED", 2L);
        when(batchMapper.selectById(800L)).thenReturn(prechecked);
        assertEquals("仅已上传状态的导入批次允许预检", assertThrows(ServiceException.class,
                () -> service.precheck(1L, 800L, null, "k")).getMessage());
        verify(txService, never()).precheck(any(), any(), any(), any(), any(), any());

        CanteenMealImportBatch uploaded = batch(800L, 1L, 10L, "UPLOADED", 2L);
        when(batchMapper.selectById(800L)).thenReturn(uploaded);
        when(lineMapper.selectList(any())).thenReturn(List.<CanteenMealImportLine>of());
        assertEquals("导入批次没有可预检的明细", assertThrows(ServiceException.class,
                () -> service.precheck(1L, 800L, null, "k")).getMessage());
        verify(txService, never()).precheck(any(), any(), any(), any(), any(), any());
    }

    @Test
    void actionReplays_skipExecutionWhenIdempotentReplayExists() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(800L);

        service.precheck(1L, 800L, null, "k");
        service.confirm(1L, 800L, null, "k");
        service.process(1L, 800L, null, "k");
        service.cancel(1L, 800L, actionRequest("取消批次"), "k");

        verify(batchMapper, never()).selectById(any());
        verify(lineMapper, never()).selectList(any());
        verify(txService, never()).precheck(any(), any(), any(), any(), any(), any());
        verify(txService, never()).confirm(any(), any(), any(), any(), any());
        verify(txService, never()).process(any(), any(), any(), any(), any(), any());
        verify(txService, never()).cancel(any(), any(), any(), any(), any());
    }

    @Test
    void confirm_requiresDifferentConfirmerAndPrecheckedStatus() {
        CanteenMealImportBatch prechecked = batch(800L, 1L, 10L, "PRECHECKED", 2L);
        when(batchMapper.selectById(800L)).thenReturn(prechecked);

        assertEquals("确认人不得为上传人本人", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 800L, null, "k")).getMessage());
        verify(txService, never()).confirm(any(), any(), any(), any(), any());

        setOperator(3L);
        service.confirm(1L, 800L, actionRequest(" 复核通过 "), "k");
        verify(txService).confirm(same(prechecked), eq("复核通过"), same(operator), eq("k"), any());

        setOperator(2L);
        prechecked.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_UPLOADED);
        assertEquals("仅预检通过的导入批次允许确认", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 800L, null, "k")).getMessage());
        verify(txService, times(1)).confirm(any(), any(), any(), any(), any());
    }

    @Test
    void process_requiresConfirmedStatusAndExecutesLines() {
        CanteenMealImportBatch confirmed = batch(800L, 1L, 10L, "CONFIRMED", 2L);
        CanteenMealImportLine line = line(901L, 800L, 1, "VALID", VALID_SOURCE_SNAPSHOT);
        when(batchMapper.selectById(800L)).thenReturn(confirmed);
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        service.process(1L, 800L, actionRequest(" 执行批次 "), "k");

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<List<CanteenMealImportLine>> linesCaptor =
                (ArgumentCaptor) ArgumentCaptor.forClass(List.class);
        verify(txService).process(same(confirmed), linesCaptor.capture(), eq("执行批次"),
                same(operator), eq("k"), any());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals(901L, linesCaptor.getValue().get(0).getId());

        confirmed.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_UPLOADED);
        assertEquals("仅已确认的导入批次允许执行", assertThrows(ServiceException.class,
                () -> service.process(1L, 800L, null, "k")).getMessage());

        confirmed.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_CONFIRMED);
        when(lineMapper.selectList(any())).thenReturn(List.<CanteenMealImportLine>of());
        assertEquals("导入批次没有可执行导入的明细", assertThrows(ServiceException.class,
                () -> service.process(1L, 800L, null, "k")).getMessage());
        verify(txService, times(1)).process(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_onlyAllowsUploadedOrPrecheckedAndRequiresReason() {
        CanteenMealImportBatch batch = batch(800L, 1L, 10L, "UPLOADED", 2L);
        when(batchMapper.selectById(800L)).thenReturn(batch);

        assertEquals("取消原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 800L, null, "k")).getMessage());
        CanteenActionRequest blank = new CanteenActionRequest();
        blank.setReason("   ");
        assertEquals("取消原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 800L, blank, "k")).getMessage());

        for (String blocked : List.of("CONFIRMED", "PROCESSING", "COMPLETED", "FAILED", "CANCELLED")) {
            batch.setBatchStatus(blocked);
            assertEquals("仅已上传或预检状态的导入批次允许取消", assertThrows(ServiceException.class,
                    () -> service.cancel(1L, 800L, actionRequest("取消批次"), "k")).getMessage());
        }
        verify(txService, never()).cancel(any(), any(), any(), any(), any());

        batch.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_UPLOADED);
        service.cancel(1L, 800L, actionRequest(" 取消批次 "), "k");
        batch.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_PRECHECKED);
        service.cancel(1L, 800L, actionRequest("取消批次"), "k");
        verify(txService, times(2)).cancel(same(batch), eq("取消批次"), same(operator), eq("k"),
                any());
    }

    @Test
    void statusMatrix_coversFullLifecycleAndTerminals() {
        assertTrue(CanteenMealConstants.canTransitImportBatchStatus("UPLOADED", "PRECHECKED"));
        assertTrue(CanteenMealConstants.canTransitImportBatchStatus("UPLOADED", "CANCELLED"));
        assertFalse(CanteenMealConstants.canTransitImportBatchStatus("UPLOADED", "CONFIRMED"));
        assertTrue(CanteenMealConstants.canTransitImportBatchStatus("PRECHECKED", "CONFIRMED"));
        assertTrue(CanteenMealConstants.canTransitImportBatchStatus("PRECHECKED", "CANCELLED"));
        assertFalse(CanteenMealConstants.canTransitImportBatchStatus("PRECHECKED", "PROCESSING"));
        assertTrue(CanteenMealConstants.canTransitImportBatchStatus("CONFIRMED", "PROCESSING"));
        assertFalse(CanteenMealConstants.canTransitImportBatchStatus("CONFIRMED", "CANCELLED"));
        assertTrue(CanteenMealConstants.canTransitImportBatchStatus("PROCESSING", "COMPLETED"));
        assertTrue(CanteenMealConstants.canTransitImportBatchStatus("PROCESSING", "FAILED"));
        assertFalse(CanteenMealConstants.canTransitImportBatchStatus("PROCESSING", "CANCELLED"));
        for (String terminal : List.of("COMPLETED", "FAILED", "CANCELLED")) {
            for (String target : CanteenMealConstants.IMPORT_BATCH_STATUSES) {
                assertFalse(CanteenMealConstants.canTransitImportBatchStatus(terminal, target));
            }
        }
    }

    @Test
    void page_mapsBatchVoAndValidatesQuery() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        CanteenMealImportBatchQuery query = new CanteenMealImportBatchQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(query)).getMessage());

        query.setCompanyId(1L);
        query.setCanteenId(10L);
        query.setSourceSystem(" SAP ");
        query.setBatchStatus("completed");
        query.setKeyword(" GAD ");
        when(batchMapper.selectPage(any(), any())).thenReturn(null);
        IPage<CanteenMealImportBatchVO> empty = service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());

        CanteenMealImportBatch row = batch(800L, 1L, 10L, "COMPLETED", 2L);
        row.setTotalCount(3);
        row.setSuccessCount(2);
        row.setFailureCount(1);
        row.setConfirmedBy(3L);
        row.setConfirmedAt(LocalDateTime.of(2026, 12, 17, 9, 5, 0));
        row.setCompletedAt(LocalDateTime.of(2026, 12, 17, 9, 10, 0));
        row.setCreatedAt(LocalDateTime.of(2026, 12, 17, 8, 59, 0));
        Page<CanteenMealImportBatch> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(batchMapper.selectPage(any(), any())).thenReturn(page);

        IPage<CanteenMealImportBatchVO> result = service.page(query);
        assertEquals(1L, result.getTotal());
        CanteenMealImportBatchVO vo = result.getRecords().get(0);
        assertEquals("800", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-CIM-000001", vo.getBatchNo());
        assertEquals("10", vo.getCanteenId());
        assertEquals("SAP", vo.getSourceSystem());
        assertEquals("50", vo.getFileRelationId());
        assertEquals("3", vo.getTotalCount());
        assertEquals("2", vo.getSuccessCount());
        assertEquals("1", vo.getFailureCount());
        assertEquals("COMPLETED", vo.getBatchStatus());
        assertEquals("2", vo.getUploadedBy());
        assertEquals("2026-12-17 09:00:00", vo.getUploadedAt());
        assertEquals("3", vo.getConfirmedBy());
        assertEquals("2026-12-17 09:05:00", vo.getConfirmedAt());
        assertEquals("2026-12-17 09:10:00", vo.getCompletedAt());
        assertEquals("2026-12-17 08:59:00", vo.getCreatedAt());

        query.setBatchStatus("bad");
        assertEquals("导入批次状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.page(query)).getMessage());
        verify(batchMapper, times(2)).selectPage(any(), any());
    }

    @Test
    void detail_rejectsForeignCompanyAndMapsVo() {
        CanteenMealImportBatch row = batch(800L, 1L, 10L, "UPLOADED", 2L);
        row.setTotalCount(1);
        row.setSuccessCount(0);
        row.setFailureCount(0);
        when(batchMapper.selectById(800L)).thenReturn(row);

        CanteenMealImportBatchVO vo = service.detail(1L, 800L);
        assertEquals("800", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-CIM-000001", vo.getBatchNo());
        assertEquals("1", vo.getTotalCount());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 800L)).getMessage());
        assertEquals("导入批次ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("导入批次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(2L, 800L)).getMessage());
        when(batchMapper.selectById(800L)).thenReturn(null);
        assertEquals("导入批次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 800L)).getMessage());
    }

    // ------------------------------------------------------------ Tx 落库守卫

    @Test
    void batchTx_createGeneratesNumberAndWritesAuditIdempotency() {
        CanteenMealImportBatch batch = new CanteenMealImportBatch();
        batch.setCompanyId(1L);
        batch.setCanteenId(10L);
        batch.setSourceSystem("SAP");
        batch.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_UPLOADED);
        batch.setUploadedBy(2L);
        when(numberGenerator.next(CanteenMealConstants.RULE_MEAL_IMPORT, null))
                .thenReturn("GAD-CIM-000001");
        when(batchMapper.insert(any(CanteenMealImportBatch.class))).thenAnswer(invocation -> {
            CanteenMealImportBatch saved = invocation.getArgument(0);
            saved.setId(900L);
            return 1;
        });

        Long id = batchTx.create(batch, "新增批次", operator, "k", "fp");

        assertEquals(900L, id);
        assertEquals("GAD-CIM-000001", batch.getBatchNo());
        assertNotNull(batch.getCreatedAt());
        assertNotNull(batch.getUploadedAt());
        verify(numberGenerator).next(CanteenMealConstants.RULE_MEAL_IMPORT, null);
        verify(auditTrail).logStatus(1L, BIZ_BATCH, 900L, StatusLog.DIM_BUSINESS, null,
                CanteenMealConstants.IMPORT_BATCH_UPLOADED, CanteenMealConstants.ACTION_CREATE,
                operator, "新增批次");
        verify(idempotencyGuard).record(BIZ_BATCH, "k", "fp", 900L, 1L, 2L);

        CanteenMealImportBatch duplicate = new CanteenMealImportBatch();
        duplicate.setCompanyId(1L);
        duplicate.setCanteenId(10L);
        when(batchMapper.insert(any(CanteenMealImportBatch.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertEquals("导入批次编号已存在", assertThrows(ServiceException.class,
                () -> batchTx.create(duplicate, "新增批次", operator, "k2", "fp2")).getMessage());
        verify(auditTrail, times(1)).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(eq(BIZ_BATCH), eq("k2"), any(), any(), any(), any());
    }

    @Test
    void batchTx_precheckCountsValidAndInvalidAndRejectsConcurrentUpdate() {
        CanteenMealImportBatch batch = batch(900L, 1L, 10L, "UPLOADED", 2L);
        List<CanteenMealImportBatchTxService.PrecheckOutcome> outcomes = List.of(
                CanteenMealImportBatchTxService.PrecheckOutcome.valid(901L, "{\"mealPeriodId\":2}"),
                CanteenMealImportBatchTxService.PrecheckOutcome.invalid(902L, "坏数据"));
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(batchMapper.update(isNull(), any())).thenReturn(1);

        batchTx.precheck(batch, outcomes, "预检批次", operator, "k", "fp");

        ArgumentCaptor<Wrapper<CanteenMealImportLine>> lineCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(lineMapper, times(2)).update(isNull(), lineCaptor.capture());
        List<Object> firstLineParams = params(lineCaptor.getAllValues().get(0));
        assertTrue(firstLineParams.contains(CanteenMealConstants.IMPORT_LINE_VALID));
        assertTrue(firstLineParams.contains(901L));
        assertTrue(firstLineParams.contains(CanteenMealConstants.IMPORT_LINE_PENDING));
        assertTrue(firstLineParams.contains("{\"mealPeriodId\":2}"));
        List<Object> secondLineParams = params(lineCaptor.getAllValues().get(1));
        assertTrue(secondLineParams.contains(CanteenMealConstants.IMPORT_LINE_INVALID));
        assertTrue(secondLineParams.contains(902L));
        assertTrue(secondLineParams.contains("坏数据"));

        ArgumentCaptor<Wrapper<CanteenMealImportBatch>> batchCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(batchMapper).update(isNull(), batchCaptor.capture());
        List<Object> batchParams = params(batchCaptor.getValue());
        assertTrue(batchParams.contains(CanteenMealConstants.IMPORT_BATCH_PRECHECKED));
        assertTrue(batchParams.contains(2));
        assertTrue(batchParams.contains(1));
        assertTrue(batchParams.contains(CanteenMealConstants.IMPORT_BATCH_UPLOADED));
        assertTrue(batchParams.contains(900L));
        verify(auditTrail).logStatus(1L, BIZ_BATCH, 900L, StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_UPLOADED,
                CanteenMealConstants.IMPORT_BATCH_PRECHECKED, CanteenMealConstants.ACTION_PRECHECK,
                operator, "预检批次");
        verify(idempotencyGuard).record(BIZ_BATCH, "k", "fp", 900L, 1L, 2L);

        when(lineMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("导入明细已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> batchTx.precheck(batch, outcomes, "预检批次", operator, "k2", "fp2")).getMessage());
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(batchMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("导入批次已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> batchTx.precheck(batch, outcomes, "预检批次", operator, "k3", "fp3")).getMessage());
        verify(auditTrail, times(1)).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(eq(BIZ_BATCH), eq("k2"), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(eq(BIZ_BATCH), eq("k3"), any(), any(), any(), any());
    }

    @Test
    void batchTx_confirmUsesCasUpdateAuditsAndRejectsZeroRows() {
        CanteenMealImportBatch batch = batch(900L, 1L, 10L, "PRECHECKED", 2L);
        when(batchMapper.update(isNull(), any())).thenReturn(1);

        batchTx.confirm(batch, "确认批次", operator, "k", "fp");

        ArgumentCaptor<Wrapper<CanteenMealImportBatch>> batchCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(batchMapper).update(isNull(), batchCaptor.capture());
        List<Object> batchParams = params(batchCaptor.getValue());
        assertTrue(batchParams.contains(CanteenMealConstants.IMPORT_BATCH_CONFIRMED));
        assertTrue(batchParams.contains(2L));
        assertTrue(batchParams.contains(CanteenMealConstants.IMPORT_BATCH_PRECHECKED));
        assertTrue(batchParams.contains(900L));
        verify(auditTrail).logStatus(1L, BIZ_BATCH, 900L, StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_PRECHECKED,
                CanteenMealConstants.IMPORT_BATCH_CONFIRMED, CanteenMealConstants.ACTION_CONFIRM,
                operator, "确认批次");
        verify(idempotencyGuard).record(BIZ_BATCH, "k", "fp", 900L, 1L, 2L);

        when(batchMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("导入批次已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> batchTx.confirm(batch, "确认批次", operator, "k2", "fp2")).getMessage());
        verify(auditTrail, times(1)).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(eq(BIZ_BATCH), eq("k2"), any(), any(), any(), any());
    }

    @Test
    void batchTx_cancelUsesCasUpdateAuditsAndRejectsZeroRows() {
        CanteenMealImportBatch batch = batch(900L, 1L, 10L, "PRECHECKED", 2L);
        when(batchMapper.update(isNull(), any())).thenReturn(1);

        batchTx.cancel(batch, "取消批次", operator, "k", "fp");

        ArgumentCaptor<Wrapper<CanteenMealImportBatch>> batchCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(batchMapper).update(isNull(), batchCaptor.capture());
        List<Object> batchParams = params(batchCaptor.getValue());
        assertTrue(batchParams.contains(CanteenMealConstants.IMPORT_BATCH_CANCELLED));
        assertTrue(batchParams.contains(CanteenMealConstants.IMPORT_BATCH_PRECHECKED));
        assertTrue(batchParams.contains(900L));
        verify(auditTrail).logStatus(1L, BIZ_BATCH, 900L, StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_PRECHECKED,
                CanteenMealConstants.IMPORT_BATCH_CANCELLED, CanteenMealConstants.ACTION_CANCEL,
                operator, "取消批次");
        verify(idempotencyGuard).record(BIZ_BATCH, "k", "fp", 900L, 1L, 2L);

        when(batchMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("导入批次已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> batchTx.cancel(batch, "取消批次", operator, "k2", "fp2")).getMessage());
        verify(auditTrail, times(1)).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(eq(BIZ_BATCH), eq("k2"), any(), any(), any(), any());
    }

    @Test
    void batchTx_processImportsValidLineCalculatesSubsidyAndWritesHistory() {
        CanteenMealImportBatch batch = batch(900L, 1L, 10L, "CONFIRMED", 2L);
        CanteenMealImportLine line = normalizedLine(901L, 900L, 1, "EXT-901");
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(recordMapper.selectList(any())).thenReturn(List.<CanteenMealRecord>of());
        when(subsidyCalculator.calculate(1L, 10L, 2L, 100L, 5L, "EMPLOYEE",
                LocalDate.of(2026, 12, 17), new BigDecimal("20.00")))
                .thenReturn(calculation("5.00"));
        when(numberGenerator.next(CanteenMealConstants.RULE_MEAL_RECORD, null))
                .thenReturn("GAD-CMR-000001");
        when(recordMapper.insert(any(CanteenMealRecord.class))).thenAnswer(invocation -> {
            CanteenMealRecord saved = invocation.getArgument(0);
            saved.setId(950L);
            return 1;
        });

        CanteenMealImportBatchTxService.ProcessSummary summary = batchTx.process(batch,
                List.of(line), "导入执行", operator, "k", "fp");

        assertEquals(1, summary.getTotalCount());
        assertEquals(1, summary.getSuccessCount());
        assertEquals(0, summary.getFailureCount());
        assertEquals(CanteenMealConstants.IMPORT_BATCH_COMPLETED, summary.getBatchStatus());

        ArgumentCaptor<CanteenMealRecord> recordCaptor = ArgumentCaptor.forClass(CanteenMealRecord.class);
        verify(recordMapper).insert(recordCaptor.capture());
        CanteenMealRecord saved = recordCaptor.getValue();
        assertEquals(950L, saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals(2L, saved.getMealPeriodId());
        assertEquals(100L, saved.getEmployeeId());
        assertEquals("张三", saved.getEmployeeName());
        assertEquals(5L, saved.getDepartmentId());
        assertEquals("EMPLOYEE", saved.getDinerType());
        assertEquals("DINE_IN", saved.getMealMethod());
        assertEquals(LocalDateTime.of(2026, 12, 17, 12, 0), saved.getMealAt());
        assertEquals(new BigDecimal("1"), saved.getQuantity());
        assertEquals(new BigDecimal("20.00"), saved.getGrossAmount());
        assertEquals(new BigDecimal("5.00"), saved.getSubsidyAmount());
        assertEquals(new BigDecimal("15.00"), saved.getPayableAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("EXT-901", saved.getExternalRecordNo());
        assertEquals(CanteenMealConstants.RECORD_SOURCE_IMPORT, saved.getRecordSource());
        assertEquals(CanteenMealConstants.RECORD_STATUS_NORMAL, saved.getRecordStatus());
        assertEquals("GAD-CMR-000001", saved.getMealRecordNo());
        assertEquals(2L, saved.getRecordedBy());
        assertNotNull(saved.getRecordedAt());
        assertNotNull(saved.getCreatedAt());

        ArgumentCaptor<String> snapshotCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_MEAL_RECORD),
                eq(950L), eq(CanteenBaseConstants.HISTORY_CHANGE_CREATE), isNull(),
                snapshotCaptor.capture(), eq("导入执行"), eq(2L));
        assertTrue(snapshotCaptor.getValue().contains("\"mealRecordNo\":\"GAD-CMR-000001\""));
        assertTrue(snapshotCaptor.getValue().contains("\"subsidyAmount\":\"5.00\""));
        verify(auditTrail).logStatus(1L, BIZ_RECORD, 950L, StatusLog.DIM_BUSINESS, null,
                CanteenMealConstants.RECORD_STATUS_NORMAL, CanteenMealConstants.ACTION_CREATE,
                operator, "导入执行");

        ArgumentCaptor<Wrapper<CanteenMealImportBatch>> batchCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(batchMapper, times(2)).update(isNull(), batchCaptor.capture());
        List<Object> startParams = params(batchCaptor.getAllValues().get(0));
        assertTrue(startParams.contains(CanteenMealConstants.IMPORT_BATCH_PROCESSING));
        assertTrue(startParams.contains(CanteenMealConstants.IMPORT_BATCH_CONFIRMED));
        List<Object> endParams = params(batchCaptor.getAllValues().get(1));
        assertTrue(endParams.contains(CanteenMealConstants.IMPORT_BATCH_COMPLETED));
        assertTrue(endParams.contains(1));
        assertTrue(endParams.contains(0));
        assertTrue(endParams.contains(CanteenMealConstants.IMPORT_BATCH_PROCESSING));
        verify(auditTrail).logStatus(1L, BIZ_BATCH, 900L, StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_CONFIRMED,
                CanteenMealConstants.IMPORT_BATCH_PROCESSING, CanteenMealConstants.ACTION_PROCESS,
                operator, "导入执行");
        verify(auditTrail).logStatus(1L, BIZ_BATCH, 900L, StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_PROCESSING,
                CanteenMealConstants.IMPORT_BATCH_COMPLETED, CanteenMealConstants.ACTION_COMPLETE,
                operator, "导入执行");

        ArgumentCaptor<Wrapper<CanteenMealImportLine>> lineCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(lineMapper).update(isNull(), lineCaptor.capture());
        List<Object> lineParams = params(lineCaptor.getValue());
        assertTrue(lineParams.contains(CanteenMealConstants.IMPORT_LINE_IMPORTED));
        assertTrue(lineParams.contains(950L));
        assertTrue(lineParams.contains(901L));
        assertTrue(lineParams.contains(900L));
        verify(idempotencyGuard).record(BIZ_BATCH, "k", "fp", 900L, 1L, 2L);
    }

    @Test
    void batchTx_processSkipsDuplicateExternalRecordAndHandlesInsertCollision() {
        CanteenMealImportBatch batch = batch(900L, 1L, 10L, "CONFIRMED", 2L);
        CanteenMealImportLine existingByQuery = normalizedLine(911L, 900L, 1, "EXT-DUP-1");
        CanteenMealImportLine insertCollision = normalizedLine(912L, 900L, 2, "EXT-DUP-2");
        CanteenMealImportLine insertConflict = normalizedLine(913L, 900L, 3, "EXT-DUP-3");
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(recordMapper.selectList(any())).thenReturn(
                List.of(record(960L, 1L, "EXT-DUP-1")),
                List.<CanteenMealRecord>of(),
                List.of(record(970L, 1L, "EXT-DUP-2")),
                List.<CanteenMealRecord>of(),
                List.<CanteenMealRecord>of());
        when(subsidyCalculator.calculate(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(calculation("5.00"));
        when(numberGenerator.next(CanteenMealConstants.RULE_MEAL_RECORD, null))
                .thenReturn("GAD-CMR-000002", "GAD-CMR-000003");
        when(recordMapper.insert(any(CanteenMealRecord.class)))
                .thenThrow(new DuplicateKeyException("dup"));

        CanteenMealImportBatchTxService.ProcessSummary summary = batchTx.process(batch,
                List.of(existingByQuery, insertCollision, insertConflict), "导入执行", operator,
                "k", "fp");

        assertEquals(3, summary.getTotalCount());
        assertEquals(2, summary.getSuccessCount());
        assertEquals(1, summary.getFailureCount());
        assertEquals(CanteenMealConstants.IMPORT_BATCH_COMPLETED, summary.getBatchStatus());
        verify(recordMapper, times(2)).insert(any(CanteenMealRecord.class));
        verify(subsidyCalculator, times(2))
                .calculate(any(), any(), any(), any(), any(), any(), any(), any());
        verify(businessHistoryService, never()).record(any(), any(), any(), any(), any(), any(),
                any(), any());
        verify(auditTrail, never()).logStatus(any(), eq(BIZ_RECORD), any(), anyString(), any(),
                any(), anyString(), any(), anyString());

        ArgumentCaptor<Wrapper<CanteenMealImportLine>> lineCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(lineMapper, times(3)).update(isNull(), lineCaptor.capture());
        List<Object> querySkipParams = params(lineCaptor.getAllValues().get(0));
        assertTrue(querySkipParams.contains(CanteenMealConstants.IMPORT_LINE_SKIPPED));
        assertTrue(querySkipParams.contains(960L));
        assertTrue(querySkipParams.contains(911L));
        List<Object> collisionSkipParams = params(lineCaptor.getAllValues().get(1));
        assertTrue(collisionSkipParams.contains(CanteenMealConstants.IMPORT_LINE_SKIPPED));
        assertTrue(collisionSkipParams.contains(970L));
        assertTrue(collisionSkipParams.contains(912L));
        List<Object> conflictParams = params(lineCaptor.getAllValues().get(2));
        assertTrue(conflictParams.contains(CanteenMealConstants.IMPORT_LINE_INVALID));
        assertTrue(conflictParams.contains("就餐记录编号或外部消费流水已存在，疑似重复消费"));
        assertTrue(conflictParams.contains(913L));

        ArgumentCaptor<Wrapper<CanteenMealImportBatch>> batchCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(batchMapper, times(2)).update(isNull(), batchCaptor.capture());
        List<Object> endParams = params(batchCaptor.getAllValues().get(1));
        assertTrue(endParams.contains(CanteenMealConstants.IMPORT_BATCH_COMPLETED));
        assertTrue(endParams.contains(3));
        assertTrue(endParams.contains(2));
        assertTrue(endParams.contains(1));
        verify(idempotencyGuard).record(BIZ_BATCH, "k", "fp", 900L, 1L, 2L);
    }

    @Test
    void batchTx_processMarksInvalidLinesAsFailuresAndEndsFailedWhenNoneSucceed() {
        CanteenMealImportBatch batch = batch(900L, 1L, 10L, "CONFIRMED", 2L);
        CanteenMealImportLine alreadyInvalid = line(921L, 900L, 1, "INVALID",
                VALID_SOURCE_SNAPSHOT);
        CanteenMealImportLine notValidStatus = line(922L, 900L, 2, "PENDING",
                VALID_SOURCE_SNAPSHOT);
        CanteenMealImportLine brokenSnapshot = line(923L, 900L, 3, "VALID",
                VALID_SOURCE_SNAPSHOT);
        brokenSnapshot.setNormalizedSnapshot("{");
        CanteenMealImportLine subsidyRejected = normalizedLine(924L, 900L, 4, "EXT-924");
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(recordMapper.selectList(any())).thenReturn(List.<CanteenMealRecord>of());
        when(subsidyCalculator.calculate(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new ServiceException("未配置补贴规则"));

        CanteenMealImportBatchTxService.ProcessSummary summary = batchTx.process(batch,
                List.of(alreadyInvalid, notValidStatus, brokenSnapshot, subsidyRejected),
                "导入执行", operator, "k", "fp");

        assertEquals(4, summary.getTotalCount());
        assertEquals(0, summary.getSuccessCount());
        assertEquals(4, summary.getFailureCount());
        assertEquals(CanteenMealConstants.IMPORT_BATCH_FAILED, summary.getBatchStatus());
        verify(recordMapper, never()).insert(any(CanteenMealRecord.class));
        verify(businessHistoryService, never()).record(any(), any(), any(), any(), any(), any(),
                any(), any());

        ArgumentCaptor<Wrapper<CanteenMealImportLine>> lineCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(lineMapper, times(3)).update(isNull(), lineCaptor.capture());
        List<Object> invalidStatusParams = params(lineCaptor.getAllValues().get(0));
        assertTrue(invalidStatusParams.contains(CanteenMealConstants.IMPORT_LINE_INVALID));
        assertTrue(invalidStatusParams.contains("导入明细状态不允许执行导入"));
        assertTrue(invalidStatusParams.contains(922L));
        List<Object> brokenSnapshotParams = params(lineCaptor.getAllValues().get(1));
        assertTrue(brokenSnapshotParams.contains(CanteenMealConstants.IMPORT_LINE_INVALID));
        assertTrue(brokenSnapshotParams.contains("标准化快照必须是合法的 JSON"));
        assertTrue(brokenSnapshotParams.contains(923L));
        List<Object> subsidyParams = params(lineCaptor.getAllValues().get(2));
        assertTrue(subsidyParams.contains(CanteenMealConstants.IMPORT_LINE_INVALID));
        assertTrue(subsidyParams.contains("未配置补贴规则"));
        assertTrue(subsidyParams.contains(924L));

        ArgumentCaptor<Wrapper<CanteenMealImportBatch>> batchCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(batchMapper, times(2)).update(isNull(), batchCaptor.capture());
        List<Object> endParams = params(batchCaptor.getAllValues().get(1));
        assertTrue(endParams.contains(CanteenMealConstants.IMPORT_BATCH_FAILED));
        assertTrue(endParams.contains(4));
        assertTrue(endParams.contains(0));
        assertTrue(endParams.contains(CanteenMealConstants.IMPORT_BATCH_PROCESSING));
        verify(auditTrail).logStatus(1L, BIZ_BATCH, 900L, StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_BATCH_PROCESSING,
                CanteenMealConstants.IMPORT_BATCH_FAILED, CanteenMealConstants.ACTION_FAIL,
                operator, "导入执行");
        verify(idempotencyGuard).record(BIZ_BATCH, "k", "fp", 900L, 1L, 2L);
    }
}
