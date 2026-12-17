package com.bory.gad.report.catalog;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.dto.ReportDatasetQuery;
import com.bory.gad.report.catalog.dto.ReportDatasetStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDatasetUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.catalog.service.impl.ReportDatasetServiceImpl;
import com.bory.gad.report.catalog.service.impl.ReportDatasetTxService;
import com.bory.gad.report.catalog.vo.ReportDatasetVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表数据集守卫：同公司范围唯一（含 IS NULL 查重）、受控查询模板防 SQL 注入、field_config 非空 JSON 对象/数组、
 * 仅 DRAFT 可编辑且版本 +1、DRAFT→ACTIVE/INACTIVE、ACTIVE↔INACTIVE、公司隔离、CAS 与审计。
 */
class ReportDatasetGuardTest extends ReportGuardTestBase {

    private ReportDatasetMapper datasetMapper;
    private ReportDatasetTxService txService;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportDatasetServiceImpl service;

    @BeforeEach
    void setUp() {
        datasetMapper = mock(ReportDatasetMapper.class);
        txService = mock(ReportDatasetTxService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ReportDatasetServiceImpl(txService, datasetMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.create(any(ReportDataset.class), any(), any(), anyString(), anyString()))
                .thenReturn(2001L);
        when(datasetMapper.insert(any(ReportDataset.class))).thenAnswer(invocation -> {
            ReportDataset entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        });
        when(datasetMapper.update(isNull(), any())).thenReturn(1);
        when(datasetMapper.selectCount(any())).thenReturn(0L);
    }

    private static ReportDatasetUpsertRequest request() {
        ReportDatasetUpsertRequest request = new ReportDatasetUpsertRequest();
        request.setScopeType("COMPANY");
        request.setCompanyId(1L);
        request.setDatasetCode("DS_FIN_BILL");
        request.setDatasetName("财务单据数据集");
        request.setSourceDomain("FMS");
        request.setDatasetType("VIEW");
        request.setQueryTemplate("gad.finance_bill:summary-v1");
        request.setFieldConfig("[{\"fieldCode\":\"amount\",\"fieldType\":\"DECIMAL\"}]");
        request.setFilterConfig("{\"period\":\"current\"}");
        request.setPermissionConfig("{\"deptScope\":true}");
        request.setRefreshMode("REALTIME");
        request.setReason("初始化数据集");
        return request;
    }

    private static ReportDataset dataset(long id, Long companyId, String status, Integer version) {
        ReportDataset dataset = new ReportDataset();
        dataset.setId(id);
        dataset.setCompanyId(companyId);
        dataset.setDatasetCode("DS_FIN_BILL");
        dataset.setDatasetName("财务单据数据集");
        dataset.setSourceDomain("FMS");
        dataset.setDatasetType("VIEW");
        dataset.setQueryTemplate("gad.finance_bill:summary-v1");
        dataset.setFieldConfig("[{\"fieldCode\":\"amount\"}]");
        dataset.setRefreshMode("REALTIME");
        dataset.setDatasetVersion(version);
        dataset.setDatasetStatus(status);
        dataset.setCreatedBy(1L);
        dataset.setCreatedAt(LocalDateTime.now());
        dataset.setUpdatedAt(LocalDateTime.now());
        return dataset;
    }

    // ------------------------------------------------------------ 新增：模板防注入

    @Test
    void create_success_defaultsAndVersionAndStatus() {
        String id = service.create(request(), "k");
        assertEquals("2001", id);
        ArgumentCaptor<ReportDataset> captor = ArgumentCaptor.forClass(ReportDataset.class);
        verify(txService).create(captor.capture(), eq("初始化数据集"), eq(operator), eq("k"),
                anyString());
        ReportDataset saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("DS_FIN_BILL", saved.getDatasetCode());
        assertEquals("VIEW", saved.getDatasetType());
        assertEquals("gad.finance_bill:summary-v1", saved.getQueryTemplate());
        assertEquals("REALTIME", saved.getRefreshMode());
        assertEquals(1, saved.getDatasetVersion());
        assertEquals(ReportCatalogConstants.STATUS_DRAFT, saved.getDatasetStatus());
    }

    @Test
    void create_blankRefreshMode_defaultsRealtime() {
        ReportDatasetUpsertRequest request = request();
        request.setRefreshMode(null);
        service.create(request, "k");
        ArgumentCaptor<ReportDataset> captor = ArgumentCaptor.forClass(ReportDataset.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals("REALTIME", captor.getValue().getRefreshMode());
    }

    @Test
    void create_lowercaseEnums_areNormalized() {
        ReportDatasetUpsertRequest request = request();
        request.setDatasetType("aggregate");
        request.setRefreshMode("scheduled");
        service.create(request, "k");
        ArgumentCaptor<ReportDataset> captor = ArgumentCaptor.forClass(ReportDataset.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals("AGGREGATE", captor.getValue().getDatasetType());
        assertEquals("SCHEDULED", captor.getValue().getRefreshMode());
    }

    @Test
    void create_blankQueryTemplate_allowedAsNull() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("  ");
        service.create(request, "k");
        ArgumentCaptor<ReportDataset> captor = ArgumentCaptor.forClass(ReportDataset.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertNull(captor.getValue().getQueryTemplate());
    }

    @Test
    void create_queryTemplate_rawSelect_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("SELECT * FROM gad_expense");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("禁止提交原始 SQL"), ex.getMessage());
    }

    @Test
    void create_queryTemplate_semicolon_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("gad.finance_bill; DROP TABLE x");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("查询模板不允许包含 SQL 语句或注释，仅允许受控查询模板标识", ex.getMessage());
    }

    @Test
    void create_queryTemplate_lineComment_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("gad.finance_bill--1");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("查询模板不允许包含 SQL 语句或注释，仅允许受控查询模板标识", ex.getMessage());
    }

    @Test
    void create_queryTemplate_blockComment_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("gad.finance_bill/*x*/");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("查询模板不允许包含 SQL 语句或注释，仅允许受控查询模板标识", ex.getMessage());
    }

    @Test
    void create_queryTemplate_spacesAndParentheses_areRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("gad.finance_bill (1)");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("仅允许受控模板标识"), ex.getMessage());
    }

    @Test
    void create_queryTemplate_quotes_areRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("gad.finance_bill' OR '1'='1");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("仅允许受控模板标识"), ex.getMessage());
    }

    @Test
    void create_queryTemplate_keywordToken_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("gad.select.summary");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("查询模板不允许包含 SQL 关键字：SELECT", ex.getMessage());
    }

    @Test
    void create_queryTemplate_keywordUnion_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("gad.union.summary");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("查询模板不允许包含 SQL 关键字：UNION", ex.getMessage());
    }

    @Test
    void create_queryTemplate_tooLong_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("a".repeat(ReportCatalogConstants.QUERY_TEMPLATE_MAX_LEN + 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertTrue(ex.getMessage().contains("查询模板标识超长"), ex.getMessage());
    }

    @Test
    void create_queryTemplate_keywordSubstringInWord_isAllowed() {
        ReportDatasetUpsertRequest request = request();
        request.setQueryTemplate("gad.selected_dataset:summary_v1");
        service.create(request, "k");
        verify(txService).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 新增：JSON 配置校验

    @Test
    void create_fieldConfigMissing_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setFieldConfig(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("字段白名单配置不能为空", ex.getMessage());
    }

    @Test
    void create_fieldConfigEmptyObject_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setFieldConfig("{}");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("字段白名单配置不能为空", ex.getMessage());
    }

    @Test
    void create_fieldConfigEmptyArray_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setFieldConfig("[]");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("字段白名单配置不能为空", ex.getMessage());
    }

    @Test
    void create_fieldConfigScalarJson_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setFieldConfig("\"amount\"");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("字段白名单配置必须是 JSON 对象或数组", ex.getMessage());
    }

    @Test
    void create_fieldConfigInvalidJson_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setFieldConfig("{fieldCode:amount");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("字段白名单配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_filterConfigInvalidJson_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setFilterConfig("{invalid");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("筛选条件配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_permissionConfigInvalidJson_isRejected() {
        ReportDatasetUpsertRequest request = request();
        request.setPermissionConfig("{\"deptScope\":");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("数据权限配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_fieldConfigObjectAllowed() {
        ReportDatasetUpsertRequest request = request();
        request.setFieldConfig("{\"fields\":[\"amount\"]}");
        request.setFilterConfig(null);
        request.setPermissionConfig(null);
        service.create(request, "k");
        ArgumentCaptor<ReportDataset> captor = ArgumentCaptor.forClass(ReportDataset.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals("{\"fields\":[\"amount\"]}", captor.getValue().getFieldConfig());
        assertNull(captor.getValue().getFilterConfig());
        assertNull(captor.getValue().getPermissionConfig());
    }

    @Test
    void create_invalidDatasetType_throws() {
        ReportDatasetUpsertRequest request = request();
        request.setDatasetType("SQL");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("数据集类型不正确：SQL", ex.getMessage());
    }

    @Test
    void create_invalidRefreshMode_throws() {
        ReportDatasetUpsertRequest request = request();
        request.setRefreshMode("STREAM");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("刷新模式不正确：STREAM", ex.getMessage());
    }

    @Test
    void create_duplicateCode_companyScope_throws() {
        when(datasetMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("数据集编码已存在", ex.getMessage());
    }

    @Test
    void create_duplicateCode_groupScope_queriesIsNull() {
        when(datasetMapper.selectCount(any())).thenReturn(1L);
        ReportDatasetUpsertRequest request = request();
        request.setScopeType("GROUP");
        request.setCompanyId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("数据集编码已存在", ex.getMessage());
        ArgumentCaptor<Wrapper<ReportDataset>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(datasetMapper).selectCount(captor.capture());
        assertTrue(captor.getValue().getSqlSegment().contains("IS NULL"));
    }

    @Test
    void create_groupScope_skipsWritable() {
        ReportDatasetUpsertRequest request = request();
        request.setScopeType("GROUP");
        request.setCompanyId(null);
        service.create(request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        ArgumentCaptor<ReportDataset> captor = ArgumentCaptor.forClass(ReportDataset.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertNull(captor.getValue().getCompanyId());
    }

    @Test
    void create_idempotencyReplay_returnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(9901L);
        assertEquals("9901", service.create(request(), "k"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_success_incrementsDatasetVersion() {
        ReportDataset current = dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 2);
        when(datasetMapper.selectById(10L)).thenReturn(current);
        ReportDatasetUpsertRequest request = request();
        request.setDatasetName("财务单据数据集V2");
        request.setReason("调整字段");
        service.update(10L, request, "k");
        ArgumentCaptor<ReportDataset> captor = ArgumentCaptor.forClass(ReportDataset.class);
        verify(txService).update(eq(current), captor.capture(), eq("调整字段"), eq(operator),
                eq("k"), anyString());
        assertEquals(3, captor.getValue().getDatasetVersion());
        assertEquals("财务单据数据集V2", captor.getValue().getDatasetName());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void update_nonDraft_throws() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("仅草稿(DRAFT)状态的报表数据集可修改，当前状态：ACTIVE", ex.getMessage());
    }

    @Test
    void update_codeChanged_throws() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ReportDatasetUpsertRequest request = request();
        request.setDatasetCode("DS_OTHER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("数据集编码不允许修改", ex.getMessage());
    }

    @Test
    void update_groupScopeToCompany_throwsScopeImmutable() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, null, ReportCatalogConstants.STATUS_DRAFT, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("数据集归属范围不允许修改", ex.getMessage());
    }

    @Test
    void update_otherCompany_throwsNotFound() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 2L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_idempotencyReplay_skipsTx() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(10L);
        service.update(10L, request(), "k");
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void changeStatus_draftToActive_succeeds() {
        ReportDataset current = dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        when(datasetMapper.selectById(10L)).thenReturn(current);
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("ACTIVE");
        request.setReason("生效");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq("ACTIVE"), eq("生效"), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_draftToInactive_succeeds() {
        ReportDataset current = dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        when(datasetMapper.selectById(10L)).thenReturn(current);
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setStatus("inactive");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq("INACTIVE"), any(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_activeToInactive_succeeds() {
        ReportDataset current = dataset(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        when(datasetMapper.selectById(10L)).thenReturn(current);
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("INACTIVE");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq("INACTIVE"), any(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_inactiveToActive_succeeds() {
        ReportDataset current = dataset(10L, 1L, ReportCatalogConstants.STATUS_INACTIVE, 1);
        when(datasetMapper.selectById(10L)).thenReturn(current);
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("ACTIVE");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq("ACTIVE"), any(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_activeToDraft_throws() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("DRAFT");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("目标状态不正确：DRAFT", ex.getMessage());
    }

    @Test
    void changeStatus_inactiveToDraft_throws() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 1L, ReportCatalogConstants.STATUS_INACTIVE, 1));
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("DRAFT");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("目标状态不正确：DRAFT", ex.getMessage());
    }

    @Test
    void changeStatus_sameStatus_throws() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表数据集当前已处于 ACTIVE 状态，无需重复操作", ex.getMessage());
    }

    @Test
    void changeStatus_otherCompany_throws() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 2L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
    }

    @Test
    void changeStatus_groupRow_skipsWritable() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, null, ReportCatalogConstants.STATUS_DRAFT, 1));
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("ACTIVE");
        service.changeStatus(null, 10L, request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(txService).transition(any(), eq("ACTIVE"), any(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_anomalousStatus_throws() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 1L, "BROKEN", 1));
        ReportDatasetStatusRequest request = new ReportDatasetStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表数据集当前状态异常", ex.getMessage());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_missingCompany_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ReportDatasetQuery()));
        assertEquals("缺少公司ID", ex.getMessage());
    }

    @Test
    void page_mapsScopeTypeAndFilters() {
        Page<ReportDataset> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1)));
        when(datasetMapper.selectPage(any(), any())).thenReturn(page);
        ReportDatasetQuery query = new ReportDatasetQuery();
        query.setCompanyId(1L);
        query.setScopeType("COMPANY");
        query.setDatasetType("view");
        query.setRefreshMode("realtime");
        query.setDatasetStatus("draft");
        var result = service.page(query);
        ReportDatasetVO vo = result.getRecords().get(0);
        assertEquals("COMPANY", vo.getScopeType());
        assertEquals("DS_FIN_BILL", vo.getDatasetCode());
        assertEquals("gad.finance_bill:summary-v1", vo.getQueryTemplate());
    }

    @Test
    void detail_otherCompany_throws_groupVisible() {
        when(datasetMapper.selectById(10L)).thenReturn(
                dataset(10L, 2L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 10L));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
        when(datasetMapper.selectById(11L)).thenReturn(
                dataset(11L, null, ReportCatalogConstants.STATUS_ACTIVE, 1));
        assertEquals("GROUP", service.detail(1L, 11L).getScopeType());
    }

    // ------------------------------------------------------------ 写事务

    @Test
    void tx_create_companyRow_writesAuditAndRecord() {
        ReportDatasetTxService realTx = new ReportDatasetTxService(datasetMapper, auditTrail,
                idempotencyGuard);
        ReportDataset entity = dataset(0L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        Long id = realTx.create(entity, "初始化", operator, "k", "fp");
        assertEquals(2001L, id);
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_DATASET),
                eq(2001L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("CREATE"),
                eq(operator), eq("初始化"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DATASET, "k", "fp",
                2001L, 1L, 2L);
    }

    @Test
    void tx_create_groupRow_skipsAudit() {
        ReportDatasetTxService realTx = new ReportDatasetTxService(datasetMapper, auditTrail,
                idempotencyGuard);
        ReportDataset entity = dataset(0L, null, ReportCatalogConstants.STATUS_DRAFT, 1);
        realTx.create(entity, "初始化", operator, "k", "fp");
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
    }

    @Test
    void tx_create_duplicateKey_translates() {
        when(datasetMapper.insert(any(ReportDataset.class)))
                .thenThrow(new DuplicateKeyException("uk"));
        ReportDatasetTxService realTx = new ReportDatasetTxService(datasetMapper, auditTrail,
                idempotencyGuard);
        ServiceException ex = assertThrows(ServiceException.class, () -> realTx.create(
                dataset(0L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1), "r", operator, "k", "fp"));
        assertEquals("数据集编码已存在", ex.getMessage());
    }

    @Test
    void tx_update_casZero_throwsConflict() {
        when(datasetMapper.update(isNull(), any())).thenReturn(0);
        ReportDatasetTxService realTx = new ReportDatasetTxService(datasetMapper, auditTrail,
                idempotencyGuard);
        ReportDataset current = dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        ReportDataset patch = dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.update(current, patch, "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表数据集已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
    }

    @Test
    void tx_transition_success_writesAudit() {
        ReportDatasetTxService realTx = new ReportDatasetTxService(datasetMapper, auditTrail,
                idempotencyGuard);
        ReportDataset current = dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        realTx.transition(current, "ACTIVE", "生效", operator, "k", "fp");
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_DATASET),
                eq(10L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("ACTIVE"), eq("STATUS"),
                eq(operator), eq("生效"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DATASET, "k", "fp",
                10L, 1L, 2L);
    }

    @Test
    void tx_transition_casZero_throwsConflict() {
        when(datasetMapper.update(isNull(), any())).thenReturn(0);
        ReportDatasetTxService realTx = new ReportDatasetTxService(datasetMapper, auditTrail,
                idempotencyGuard);
        ReportDataset current = dataset(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.transition(current, "ACTIVE", "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表数据集已被他人修改或删除"));
    }
}
