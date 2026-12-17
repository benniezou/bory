package com.bory.gad.canteen.meal;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealImportBatch;
import com.bory.gad.canteen.meal.domain.CanteenMealImportLine;
import com.bory.gad.canteen.meal.dto.CanteenMealImportLineQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealImportLineUpsertRequest;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportBatchMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportLineMapper;
import com.bory.gad.canteen.meal.service.impl.CanteenMealImportLineServiceImpl;
import com.bory.gad.canteen.meal.service.impl.CanteenMealImportLineTxService;
import com.bory.gad.canteen.meal.vo.CanteenMealImportLineVO;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.ArrayList;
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
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 就餐导入明细守卫：仅 UPLOADED 批次可维护、仅 PENDING 明细可修改、
 * (batch_id, line_no) 批次内唯一、idempotency_key 全局唯一（同批次重复提交幂等返回已有明细）。
 */
class CanteenMealImportLineGuardTest extends CanteenMealGuardTestBase {

    private static final String BIZ_LINE = CanteenMealConstants.BIZ_MEAL_IMPORT_LINE;

    private static final String VALID_SOURCE_SNAPSHOT = "{\"mealPeriodId\":2,"
            + "\"mealAt\":\"2026-12-17 12:00:00\",\"quantity\":1,\"grossAmount\":\"20.00\"}";

    private CanteenMealImportLineTxService txService;
    private CanteenMealImportLineMapper lineMapper;
    private CanteenMealImportBatchMapper batchMapper;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private AuditTrail auditTrail;
    private CanteenMealImportLineServiceImpl service;
    private CanteenMealImportLineTxService lineTx;
    private CanteenMealImportBatch batch600;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenMealImportLineTxService.class);
        lineMapper = mock(CanteenMealImportLineMapper.class);
        batchMapper = mock(CanteenMealImportBatchMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        auditTrail = mock(AuditTrail.class);
        service = new CanteenMealImportLineServiceImpl(txService, lineMapper, batchMapper,
                idempotencyGuard, companyScopeResolver);
        lineTx = new CanteenMealImportLineTxService(lineMapper, batchMapper, auditTrail,
                idempotencyGuard);
        batch600 = batch(600L, 1L, CanteenMealConstants.IMPORT_BATCH_UPLOADED);
        when(batchMapper.selectById(600L)).thenReturn(batch600);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(null);
        when(txService.add(any(), any(), any(), any(), any(), any())).thenReturn(701L);
    }

    private static CanteenMealImportBatch batch(Long id, Long companyId, String batchStatus) {
        CanteenMealImportBatch batch = new CanteenMealImportBatch();
        batch.setId(id);
        batch.setCompanyId(companyId);
        batch.setBatchNo("GAD-CIM-000001");
        batch.setCanteenId(10L);
        batch.setSourceSystem("SAP");
        batch.setBatchStatus(batchStatus);
        batch.setUploadedBy(2L);
        return batch;
    }

    private static CanteenMealImportLine line(Long id, Long batchId, Integer lineNo, String lineStatus,
                                              String sourceRecordNo, String sourceSnapshot,
                                              String idempotencyKey) {
        CanteenMealImportLine line = new CanteenMealImportLine();
        line.setId(id);
        line.setBatchId(batchId);
        line.setLineNo(lineNo);
        line.setSourceRecordNo(sourceRecordNo);
        line.setSourceSnapshot(sourceSnapshot);
        line.setIdempotencyKey(idempotencyKey);
        line.setLineStatus(lineStatus);
        return line;
    }

    private static CanteenMealImportLineUpsertRequest addRequest() {
        CanteenMealImportLineUpsertRequest request = new CanteenMealImportLineUpsertRequest();
        request.setCompanyId(1L);
        request.setBatchId(600L);
        request.setLineNo(1);
        request.setSourceRecordNo(" SRC-1 ");
        request.setSourceSnapshot(VALID_SOURCE_SNAPSHOT);
        request.setIdempotencyKey(" line-key-1 ");
        return request;
    }

    private static CanteenMealImportLineUpsertRequest updateRequest() {
        CanteenMealImportLineUpsertRequest request = new CanteenMealImportLineUpsertRequest();
        request.setId(701L);
        request.setCompanyId(1L);
        request.setBatchId(600L);
        request.setLineNo(2);
        request.setSourceRecordNo(" SRC-2 ");
        request.setSourceSnapshot(VALID_SOURCE_SNAPSHOT);
        request.setIdempotencyKey(" line-key-2 ");
        return request;
    }

    private static List<Object> params(Wrapper<?> wrapper) {
        AbstractWrapper<?, ?, ?> abstractWrapper = (AbstractWrapper<?, ?, ?>) wrapper;
        abstractWrapper.getTargetSql();
        return new ArrayList<>(abstractWrapper.getParamNameValuePairs().values());
    }

    // ------------------------------------------------------------ Imple 守卫

    @Test
    void add_normalizesFieldsCreatesPendingLineAndDelegates() {
        when(lineMapper.selectList(any())).thenReturn(List.<CanteenMealImportLine>of());
        when(lineMapper.selectCount(any())).thenReturn(0L);

        String id = service.add(addRequest(), "k");

        assertEquals("701", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenMealImportLine> lineCaptor =
                ArgumentCaptor.forClass(CanteenMealImportLine.class);
        verify(txService).add(same(batch600), lineCaptor.capture(),
                eq(CanteenMealConstants.DEFAULT_CREATE_REASON), same(operator), eq("k"), any());
        CanteenMealImportLine saved = lineCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(600L, saved.getBatchId());
        assertEquals(1, saved.getLineNo());
        assertEquals("SRC-1", saved.getSourceRecordNo());
        assertEquals(VALID_SOURCE_SNAPSHOT, saved.getSourceSnapshot());
        assertEquals("line-key-1", saved.getIdempotencyKey());
        assertEquals(CanteenMealConstants.IMPORT_LINE_PENDING, saved.getLineStatus());
        assertNull(saved.getNormalizedSnapshot());
        assertNull(saved.getTargetMealRecordId());
        assertNull(saved.getErrorMessage());
    }

    @Test
    void add_replaysExistingIdempotentResultWithoutReadingMapper() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(701L);

        assertEquals("701", service.add(addRequest(), "k"));

        verify(lineMapper, never()).selectList(any());
        verify(lineMapper, never()).selectCount(any());
        verify(batchMapper, never()).selectById(any());
        verify(txService, never()).add(any(), any(), any(), any(), any(), any());
    }

    @Test
    void add_returnsExistingLineWhenSameBatchIdempotencyKeyDuplicates() {
        CanteenMealImportLine existing = line(701L, 600L, 1,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");
        when(lineMapper.selectList(any())).thenReturn(List.of(existing));

        assertEquals("701", service.add(addRequest(), "k"));

        verify(lineMapper, never()).selectCount(any());
        verify(txService, never()).add(any(), any(), any(), any(), any(), any());
    }

    @Test
    void add_rejectsIdempotencyKeyOwnedByOtherBatchAndDuplicateLineNo() {
        CanteenMealImportLine otherBatch = line(701L, 601L, 1,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");
        when(lineMapper.selectList(any())).thenReturn(List.of(otherBatch));
        assertEquals("幂等键已被其他导入明细占用", assertThrows(ServiceException.class,
                () -> service.add(addRequest(), "k")).getMessage());

        when(lineMapper.selectList(any())).thenReturn(List.<CanteenMealImportLine>of());
        when(lineMapper.selectCount(any())).thenReturn(1L);
        assertEquals("明细行号已存在", assertThrows(ServiceException.class,
                () -> service.add(addRequest(), "k")).getMessage());
        verify(txService, never()).add(any(), any(), any(), any(), any(), any());
    }

    @Test
    void add_rejectsNonUploadedBatchAndInvalidFields() {
        when(lineMapper.selectList(any())).thenReturn(List.<CanteenMealImportLine>of());
        batch600.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_PRECHECKED);
        assertEquals("仅已上传状态的导入批次允许维护明细", assertThrows(ServiceException.class,
                () -> service.add(addRequest(), "k")).getMessage());
        batch600.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_UPLOADED);

        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.add(null, "k")).getMessage());

        CanteenMealImportLineUpsertRequest missingLineNo = addRequest();
        missingLineNo.setLineNo(null);
        assertEquals("明细行号不能为空", assertThrows(ServiceException.class,
                () -> service.add(missingLineNo, "k")).getMessage());

        CanteenMealImportLineUpsertRequest zeroLineNo = addRequest();
        zeroLineNo.setLineNo(0);
        assertEquals("明细行号必须大于 0", assertThrows(ServiceException.class,
                () -> service.add(zeroLineNo, "k")).getMessage());

        CanteenMealImportLineUpsertRequest arraySnapshot = addRequest();
        arraySnapshot.setSourceSnapshot("[1]");
        assertEquals("来源快照必须是合法的 JSON 对象", assertThrows(ServiceException.class,
                () -> service.add(arraySnapshot, "k")).getMessage());

        CanteenMealImportLineUpsertRequest brokenSnapshot = addRequest();
        brokenSnapshot.setSourceSnapshot("{\"a\":");
        assertEquals("来源快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> service.add(brokenSnapshot, "k")).getMessage());

        CanteenMealImportLineUpsertRequest blankKey = addRequest();
        blankKey.setIdempotencyKey("  ");
        assertEquals("幂等键不能为空", assertThrows(ServiceException.class,
                () -> service.add(blankKey, "k")).getMessage());

        verify(txService, never()).add(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_updatesPendingLineFieldsAndDelegates() {
        CanteenMealImportLine current = line(701L, 600L, 1,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");
        when(lineMapper.selectById(701L)).thenReturn(current);
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectList(any())).thenReturn(List.of(current));

        service.update(updateRequest(), "k");

        ArgumentCaptor<CanteenMealImportLine> patchCaptor =
                ArgumentCaptor.forClass(CanteenMealImportLine.class);
        verify(txService).update(same(batch600), same(current), patchCaptor.capture(),
                eq(CanteenMealConstants.DEFAULT_UPDATE_REASON), same(operator), eq("k"), any());
        CanteenMealImportLine patch = patchCaptor.getValue();
        assertEquals(701L, patch.getId());
        assertEquals(600L, patch.getBatchId());
        assertEquals(2, patch.getLineNo());
        assertEquals("SRC-2", patch.getSourceRecordNo());
        assertEquals(VALID_SOURCE_SNAPSHOT, patch.getSourceSnapshot());
        assertEquals("line-key-2", patch.getIdempotencyKey());
        assertEquals(CanteenMealConstants.IMPORT_LINE_PENDING, patch.getLineStatus());
    }

    @Test
    void update_rejectsBatchChangeForeignLineAndNonUploadedBatch() {
        CanteenMealImportLine pending = line(701L, 600L, 1,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");

        when(lineMapper.selectById(701L)).thenReturn(null);
        assertEquals("导入明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(updateRequest(), "k")).getMessage());

        when(lineMapper.selectById(701L)).thenReturn(pending);
        when(batchMapper.selectById(600L)).thenReturn(batch(600L, 2L, "UPLOADED"));
        assertEquals("导入明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(updateRequest(), "k")).getMessage());

        when(batchMapper.selectById(600L)).thenReturn(batch600);
        CanteenMealImportLineUpsertRequest otherBatch = updateRequest();
        otherBatch.setBatchId(601L);
        assertEquals("导入明细所属批次不允许修改", assertThrows(ServiceException.class,
                () -> service.update(otherBatch, "k")).getMessage());

        batch600.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_PRECHECKED);
        assertEquals("仅已上传状态的导入批次允许维护明细", assertThrows(ServiceException.class,
                () -> service.update(updateRequest(), "k")).getMessage());

        batch600.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_UPLOADED);
        CanteenMealImportLine validLine = line(701L, 600L, 1,
                CanteenMealConstants.IMPORT_LINE_VALID, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");
        when(lineMapper.selectById(701L)).thenReturn(validLine);
        assertEquals("仅待预检的导入明细允许修改", assertThrows(ServiceException.class,
                () -> service.update(updateRequest(), "k")).getMessage());
        verify(txService, never()).update(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_rejectsDuplicateLineNoAndIdempotencyKeyOwnedByOtherLine() {
        CanteenMealImportLine current = line(701L, 600L, 1,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");
        when(lineMapper.selectById(701L)).thenReturn(current);
        when(lineMapper.selectCount(any())).thenReturn(1L);
        assertEquals("明细行号已存在", assertThrows(ServiceException.class,
                () -> service.update(updateRequest(), "k")).getMessage());

        CanteenMealImportLine other = line(702L, 600L, 2,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-2", VALID_SOURCE_SNAPSHOT,
                "line-key-2");
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectList(any())).thenReturn(List.of(other));
        assertEquals("幂等键已被其他导入明细占用", assertThrows(ServiceException.class,
                () -> service.update(updateRequest(), "k")).getMessage());
        verify(txService, never()).update(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_replaysExistingIdempotentResult() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(701L);

        service.update(updateRequest(), "k");

        verify(lineMapper, never()).selectById(any());
        verify(batchMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void detailAndPage_validateAccessAndMapVo() {
        CanteenMealImportLine pending = line(701L, 600L, 1,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");
        pending.setCreatedAt(LocalDateTime.of(2026, 12, 17, 9, 0, 0));
        pending.setUpdatedAt(LocalDateTime.of(2026, 12, 17, 9, 5, 0));
        when(lineMapper.selectById(701L)).thenReturn(pending);
        when(batchMapper.selectById(600L)).thenReturn(batch600);

        CanteenMealImportLineVO vo = service.detail(1L, 701L);
        assertEquals("701", vo.getId());
        assertEquals("600", vo.getBatchId());
        assertEquals("1", vo.getLineNo());
        assertEquals("SRC-1", vo.getSourceRecordNo());
        assertEquals(VALID_SOURCE_SNAPSHOT, vo.getSourceSnapshot());
        assertEquals("PENDING", vo.getLineStatus());
        assertEquals("line-key-1", vo.getIdempotencyKey());
        assertEquals("2026-12-17 09:00:00", vo.getCreatedAt());
        assertEquals("2026-12-17 09:05:00", vo.getUpdatedAt());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 701L)).getMessage());
        assertEquals("导入明细ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());

        when(batchMapper.selectById(600L)).thenReturn(batch(600L, 2L, "UPLOADED"));
        assertEquals("导入明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 701L)).getMessage());
        when(lineMapper.selectById(701L)).thenReturn(null);
        assertEquals("导入明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 701L)).getMessage());

        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        CanteenMealImportLineQuery query = new CanteenMealImportLineQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(query)).getMessage());
        query.setCompanyId(1L);
        assertEquals("导入批次ID不能为空", assertThrows(ServiceException.class,
                () -> service.page(query)).getMessage());

        query.setBatchId(600L);
        assertEquals("导入批次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.page(query)).getMessage());
        when(batchMapper.selectById(600L)).thenReturn(batch600);
        query.setLineStatus("bad");
        assertEquals("导入明细状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.page(query)).getMessage());

        query.setLineStatus("pending");
        query.setKeyword(" SRC ");
        when(lineMapper.selectPage(any(), any())).thenReturn(null);
        IPage<CanteenMealImportLineVO> empty = service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());

        Page<CanteenMealImportLine> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(pending));
        when(lineMapper.selectPage(any(), any())).thenReturn(page);
        IPage<CanteenMealImportLineVO> result = service.page(query);
        assertEquals(1L, result.getTotal());
        CanteenMealImportLineVO row = result.getRecords().get(0);
        assertEquals("701", row.getId());
        assertEquals("600", row.getBatchId());
        assertEquals("1", row.getLineNo());
        assertEquals("SRC-1", row.getSourceRecordNo());
        assertEquals("PENDING", row.getLineStatus());
        assertEquals("line-key-1", row.getIdempotencyKey());
        assertEquals("2026-12-17 09:00:00", row.getCreatedAt());
        verify(lineMapper, times(2)).selectPage(any(), any());
    }

    // ------------------------------------------------------------ Tx 落库守卫

    @Test
    void lineTx_addInsertsIncrementsBatchTotalAndTranslatesDuplicateAndConflict() {
        CanteenMealImportLine line = line(null, 600L, 1,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");
        when(lineMapper.insert(any(CanteenMealImportLine.class))).thenAnswer(invocation -> {
            CanteenMealImportLine saved = invocation.getArgument(0);
            saved.setId(701L);
            return 1;
        });
        when(batchMapper.update(isNull(), any())).thenReturn(1);

        Long id = lineTx.add(batch600, line, "新增明细", operator, "k", "fp");

        assertEquals(701L, id);
        assertNotNull(line.getCreatedAt());
        assertEquals(line.getCreatedAt(), line.getUpdatedAt());
        ArgumentCaptor<Wrapper<CanteenMealImportBatch>> batchCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(batchMapper).update(isNull(), batchCaptor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) batchCaptor.getValue();
        assertTrue(wrapper.getSqlSet().contains("total_count = COALESCE(total_count, 0) + 1"));
        List<Object> batchParams = params(batchCaptor.getValue());
        assertTrue(batchParams.contains(CanteenMealConstants.IMPORT_BATCH_UPLOADED));
        assertTrue(batchParams.contains(600L));
        assertTrue(batchParams.contains(1L));
        verify(auditTrail).logStatus(1L, BIZ_LINE, 701L, StatusLog.DIM_BUSINESS, null,
                CanteenMealConstants.IMPORT_LINE_PENDING, CanteenMealConstants.ACTION_CREATE,
                operator, "新增明细");
        verify(idempotencyGuard).record(BIZ_LINE, "k", "fp", 701L, 1L, 2L);

        CanteenMealImportLine duplicate = line(null, 600L, 2,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-2", VALID_SOURCE_SNAPSHOT,
                "line-key-2");
        when(lineMapper.insert(any(CanteenMealImportLine.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertEquals("导入明细幂等键或批次行号已存在", assertThrows(ServiceException.class,
                () -> lineTx.add(batch600, duplicate, "新增明细", operator, "k2", "fp2"))
                .getMessage());

        CanteenMealImportLine batchConflict = line(null, 600L, 3,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-3", VALID_SOURCE_SNAPSHOT,
                "line-key-3");
        when(lineMapper.insert(any(CanteenMealImportLine.class))).thenAnswer(invocation -> {
            CanteenMealImportLine saved = invocation.getArgument(0);
            saved.setId(703L);
            return 1;
        });
        when(batchMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("导入批次已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> lineTx.add(batch600, batchConflict, "新增明细", operator, "k3", "fp3"))
                .getMessage());
        verify(auditTrail, times(1)).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(eq(BIZ_LINE), eq("k2"), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(eq(BIZ_LINE), eq("k3"), any(), any(), any(), any());
    }

    @Test
    void lineTx_updateWritesPendingLineFieldsAuditAndRejectsZeroRows() {
        CanteenMealImportLine current = line(701L, 600L, 1,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-1", VALID_SOURCE_SNAPSHOT,
                "line-key-1");
        CanteenMealImportLine patch = line(701L, 600L, 2,
                CanteenMealConstants.IMPORT_LINE_PENDING, "SRC-2", VALID_SOURCE_SNAPSHOT,
                "line-key-2");
        when(lineMapper.update(isNull(), any())).thenReturn(1);

        lineTx.update(batch600, current, patch, "修改明细", operator, "k", "fp");

        ArgumentCaptor<Wrapper<CanteenMealImportLine>> lineCaptor =
                ArgumentCaptor.forClass(Wrapper.class);
        verify(lineMapper).update(isNull(), lineCaptor.capture());
        List<Object> lineParams = params(lineCaptor.getValue());
        assertTrue(lineParams.contains(2));
        assertTrue(lineParams.contains("SRC-2"));
        assertTrue(lineParams.contains(VALID_SOURCE_SNAPSHOT));
        assertTrue(lineParams.contains("line-key-2"));
        assertTrue(lineParams.contains(CanteenMealConstants.IMPORT_LINE_PENDING));
        assertTrue(lineParams.contains(701L));
        assertTrue(lineParams.contains(600L));
        verify(auditTrail).logStatus(1L, BIZ_LINE, 701L, StatusLog.DIM_BUSINESS,
                CanteenMealConstants.IMPORT_LINE_PENDING,
                CanteenMealConstants.IMPORT_LINE_PENDING, CanteenMealConstants.ACTION_UPDATE,
                operator, "修改明细");
        verify(idempotencyGuard).record(BIZ_LINE, "k", "fp", 701L, 1L, 2L);

        when(lineMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("导入明细已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> lineTx.update(batch600, current, patch, "修改明细", operator, "k2", "fp2"))
                .getMessage());
        verify(auditTrail, times(1)).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(eq(BIZ_LINE), eq("k2"), any(), any(), any(), any());
    }
}
