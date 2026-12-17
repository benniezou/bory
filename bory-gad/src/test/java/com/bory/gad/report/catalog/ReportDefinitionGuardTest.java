package com.bory.gad.report.catalog;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportCategory;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.domain.ReportDefinitionVersion;
import com.bory.gad.report.catalog.dto.ReportCategoryUpsertRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionNewVersionRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionPublishRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportCategoryMapper;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.catalog.service.impl.ReportDefinitionServiceImpl;
import com.bory.gad.report.catalog.service.impl.ReportDefinitionTxService;
import com.bory.gad.report.catalog.service.impl.ReportDefinitionVersionTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表定义守卫：编码同公司范围唯一、report_type/report_domain(GAD-01~GAD-11) 受控、
 * category/dataset 公司范围校验、JSON 配置合法性、仅 DRAFT 可编辑且编码不可改、
 * DRAFT→(publish)ACTIVE、ACTIVE↔INACTIVE、任意非归档→ARCHIVED、ARCHIVED 终态、
 * 发布校验数据集 ACTIVE 并生成版本快照、仅 ACTIVE/INACTIVE 升级版本（version+1→DRAFT 追加快照）。
 */
class ReportDefinitionGuardTest extends ReportGuardTestBase {

    private ReportDefinitionMapper definitionMapper;
    private ReportCategoryMapper categoryMapper;
    private ReportDatasetMapper datasetMapper;
    private ReportDefinitionTxService txService;
    private ReportDefinitionVersionTxService versionTxService;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportDefinitionServiceImpl service;

    @BeforeEach
    void setUp() {
        definitionMapper = mock(ReportDefinitionMapper.class);
        categoryMapper = mock(ReportCategoryMapper.class);
        datasetMapper = mock(ReportDatasetMapper.class);
        txService = mock(ReportDefinitionTxService.class);
        versionTxService = mock(ReportDefinitionVersionTxService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ReportDefinitionServiceImpl(txService, definitionMapper, categoryMapper,
                datasetMapper, idempotencyGuard, companyScopeResolver);
        when(categoryMapper.selectById(100L)).thenReturn(category(100L, null));
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.create(any(ReportDefinition.class), any(), any(), anyString(), anyString()))
                .thenReturn(2001L);
        when(txService.newVersion(any(ReportDefinition.class), anyInt(), anyString(), any(),
                anyString(), anyString())).thenReturn(10L);
        when(definitionMapper.insert(any(ReportDefinition.class))).thenAnswer(invocation -> {
            ReportDefinition entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        });
        when(definitionMapper.update(isNull(), any())).thenReturn(1);
        when(definitionMapper.selectCount(any())).thenReturn(0L);
    }

    private static ReportCategory category(long id, Long companyId) {
        ReportCategory category = new ReportCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode("RPT_ROOT");
        category.setCategoryName("报表根分类");
        category.setStatus(ReportCatalogConstants.STATUS_ACTIVE);
        return category;
    }

    private static ReportDataset dataset(long id, Long companyId, String status) {
        ReportDataset dataset = new ReportDataset();
        dataset.setId(id);
        dataset.setCompanyId(companyId);
        dataset.setDatasetCode("DS_FIN_BILL");
        dataset.setDatasetName("财务单据数据集");
        dataset.setSourceDomain("FMS");
        dataset.setDatasetType("VIEW");
        dataset.setDatasetVersion(1);
        dataset.setDatasetStatus(status);
        return dataset;
    }

    private static ReportDefinitionUpsertRequest request() {
        ReportDefinitionUpsertRequest request = new ReportDefinitionUpsertRequest();
        request.setScopeType("COMPANY");
        request.setCompanyId(1L);
        request.setReportCode("RPT_SALES_SUMMARY");
        request.setReportName("销售汇总报表");
        request.setCategoryId(100L);
        request.setReportType("TABLE");
        request.setReportDomain("GAD-09");
        request.setReportDescription("销售汇总");
        request.setReportConfig("{\"layout\":\"grid\"}");
        request.setDefaultParameters("{\"period\":\"month\"}");
        request.setDefaultSortConfig("[{\"field\":\"amount\",\"order\":\"desc\"}]");
        request.setPermissionCode("gad:report:definition:query");
        request.setReason("新增报表");
        return request;
    }

    private static ReportDefinition definition(long id, Long companyId, String status, Integer version) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(id);
        definition.setCompanyId(companyId);
        definition.setReportCode("RPT_SALES_SUMMARY");
        definition.setReportName("销售汇总报表");
        definition.setCategoryId(100L);
        definition.setReportType("TABLE");
        definition.setReportDomain("GAD-09");
        definition.setReportConfig("{\"layout\":\"grid\"}");
        definition.setDefaultParameters("{\"period\":\"month\"}");
        definition.setDefaultSortConfig("[{\"field\":\"amount\"}]");
        definition.setPermissionCode("gad:report:definition:query");
        definition.setVersion(version);
        definition.setReportStatus(status);
        definition.setCreatedBy(1L);
        definition.setCreatedAt(LocalDateTime.now());
        definition.setUpdatedAt(LocalDateTime.now());
        return definition;
    }

    // ------------------------------------------------------------ 新增

    @Test
    void create_success_setsDraftAndVersionOne() {
        String id = service.create(request(), "k");
        assertEquals("2001", id);
        ArgumentCaptor<ReportDefinition> captor = ArgumentCaptor.forClass(ReportDefinition.class);
        verify(txService).create(captor.capture(), eq("新增报表"), eq(operator), eq("k"),
                anyString());
        ReportDefinition saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("RPT_SALES_SUMMARY", saved.getReportCode());
        assertEquals("GAD-09", saved.getReportDomain());
        assertEquals("TABLE", saved.getReportType());
        assertEquals(1, saved.getVersion());
        assertEquals(ReportCatalogConstants.STATUS_DRAFT, saved.getReportStatus());
        assertEquals("{\"layout\":\"grid\"}", saved.getReportConfig());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_reportDomainLowercaseAndGad11_normalized() {
        ReportDefinitionUpsertRequest request = request();
        request.setReportDomain("gad-11");
        service.create(request, "k");
        ArgumentCaptor<ReportDefinition> captor = ArgumentCaptor.forClass(ReportDefinition.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals("GAD-11", captor.getValue().getReportDomain());
    }

    @Test
    void create_groupScope_skipsWritable() {
        ReportDefinitionUpsertRequest request = request();
        request.setScopeType("GROUP");
        request.setCompanyId(null);
        service.create(request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        ArgumentCaptor<ReportDefinition> captor = ArgumentCaptor.forClass(ReportDefinition.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertNull(captor.getValue().getCompanyId());
    }

    @Test
    void create_invalidReportType_throws() {
        ReportDefinitionUpsertRequest request = request();
        request.setReportType("PIVOT");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表类型不正确：PIVOT", ex.getMessage());
    }

    @Test
    void create_reportDomainOutOfRange_throws() {
        ReportDefinitionUpsertRequest request = request();
        request.setReportDomain("GAD-12");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表业务域必须为 GAD-01 至 GAD-11", ex.getMessage());
    }

    @Test
    void create_reportDomainGad00_throws() {
        ReportDefinitionUpsertRequest request = request();
        request.setReportDomain("GAD-00");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表业务域必须为 GAD-01 至 GAD-11", ex.getMessage());
    }

    @Test
    void create_reportConfigInvalidJson_throws() {
        ReportDefinitionUpsertRequest request = request();
        request.setReportConfig("{layout:grid");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_defaultParametersInvalidJson_throws() {
        ReportDefinitionUpsertRequest request = request();
        request.setDefaultParameters("[period");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("默认参数配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_defaultSortConfigInvalidJson_throws() {
        ReportDefinitionUpsertRequest request = request();
        request.setDefaultSortConfig("not-json");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("默认排序配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_jsonNullLiteral_throws() {
        ReportDefinitionUpsertRequest request = request();
        request.setReportConfig("null");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_optionalJsonConfigsBlank_allowed() {
        ReportDefinitionUpsertRequest request = request();
        request.setReportConfig(" ");
        request.setDefaultParameters(null);
        request.setDefaultSortConfig("");
        request.setPermissionCode(null);
        service.create(request, "k");
        ArgumentCaptor<ReportDefinition> captor = ArgumentCaptor.forClass(ReportDefinition.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertNull(captor.getValue().getReportConfig());
        assertNull(captor.getValue().getDefaultParameters());
        assertNull(captor.getValue().getDefaultSortConfig());
    }

    @Test
    void create_categoryMissing_throws() {
        when(categoryMapper.selectById(100L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("报表分类不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_categoryOtherCompany_throws() {
        when(categoryMapper.selectById(100L)).thenReturn(category(100L, 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("报表分类不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_datasetMissing_throws() {
        ReportDefinitionUpsertRequest request = request();
        request.setDatasetId(300L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_datasetOtherCompany_throws() {
        when(datasetMapper.selectById(300L)).thenReturn(
                dataset(300L, 2L, ReportCatalogConstants.STATUS_ACTIVE));
        ReportDefinitionUpsertRequest request = request();
        request.setDatasetId(300L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_datasetDraftAllowedBeforePublish() {
        when(datasetMapper.selectById(300L)).thenReturn(
                dataset(300L, 1L, ReportCatalogConstants.STATUS_DRAFT));
        ReportDefinitionUpsertRequest request = request();
        request.setDatasetId(300L);
        service.create(request, "k");
        ArgumentCaptor<ReportDefinition> captor = ArgumentCaptor.forClass(ReportDefinition.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals(300L, captor.getValue().getDatasetId());
    }

    @Test
    void create_groupCategoryUsableByCompanyReport() {
        when(categoryMapper.selectById(100L)).thenReturn(category(100L, null));
        service.create(request(), "k");
        verify(txService).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_duplicateCode_throws() {
        when(definitionMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("报表编码已存在", ex.getMessage());
    }

    @Test
    void create_idempotencyReplay_returnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(5501L);
        assertEquals("5501", service.create(request(), "k"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_success_passesPatchToTx() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        ReportDefinitionUpsertRequest request = request();
        request.setReportName("销售汇总报表V2");
        request.setReason("调整配置");
        service.update(10L, request, "k");
        ArgumentCaptor<ReportDefinition> captor = ArgumentCaptor.forClass(ReportDefinition.class);
        verify(txService).update(eq(current), captor.capture(), eq("调整配置"), eq(operator),
                eq("k"), anyString());
        assertEquals("销售汇总报表V2", captor.getValue().getReportName());
        assertEquals("GAD-09", captor.getValue().getReportDomain());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void update_nonDraft_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("仅草稿(DRAFT)状态的报表定义可修改，当前状态：ACTIVE", ex.getMessage());
    }

    @Test
    void update_codeChanged_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ReportDefinitionUpsertRequest request = request();
        request.setReportCode("RPT_OTHER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("报表编码不允许修改", ex.getMessage());
    }

    @Test
    void update_groupScopeToCompany_throwsScopeImmutable() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, null, ReportCatalogConstants.STATUS_DRAFT, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表归属范围不允许修改", ex.getMessage());
    }

    @Test
    void update_otherCompany_throwsNotFound() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 2L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表定义不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_missingRecord_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表定义不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_categoryOtherCompany_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1));
        when(categoryMapper.selectById(100L)).thenReturn(category(100L, 2L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表分类不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_idempotencyReplay_skipsTx() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(10L);
        service.update(10L, request(), "k");
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 状态流转

    private void statusTransition(String from, String to, boolean expectSuccess) {
        ReportDefinition current = definition(10L, 1L, from, 1);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus(to);
        request.setReason("流转");
        if (expectSuccess) {
            service.changeStatus(1L, 10L, request, "k");
            verify(txService).changeStatus(eq(current), eq(to), eq("流转"), eq(operator), eq("k"),
                    anyString());
        } else {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.changeStatus(1L, 10L, request, "k"));
            assertTrue(ex.getMessage().length() > 0);
        }
    }

    @Test
    void changeStatus_draftToActive_requiresPublish() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("草稿(DRAFT)状态的报表定义请通过发布(publish)操作生效", ex.getMessage());
        verify(txService, never()).changeStatus(any(), anyString(), any(), any(), anyString(),
                anyString());
    }

    @Test
    void changeStatus_draftToInactive_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表定义状态不允许从 DRAFT 变更为 INACTIVE", ex.getMessage());
        verify(txService, never()).changeStatus(any(), anyString(), any(), any(), anyString(),
                anyString());
    }

    @Test
    void changeStatus_draftToArchived_succeeds() {
        statusTransition("DRAFT", "ARCHIVED", true);
    }

    @Test
    void changeStatus_activeToInactive_succeeds() {
        statusTransition("ACTIVE", "INACTIVE", true);
    }

    @Test
    void changeStatus_activeToArchived_succeeds() {
        statusTransition("ACTIVE", "ARCHIVED", true);
    }

    @Test
    void changeStatus_inactiveToActive_succeeds() {
        statusTransition("INACTIVE", "ACTIVE", true);
    }

    @Test
    void changeStatus_inactiveToArchived_succeeds() {
        statusTransition("INACTIVE", "ARCHIVED", true);
    }

    @Test
    void changeStatus_archivedToActive_throwsTerminal() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_ARCHIVED, 1));
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("已归档(ARCHIVED)的报表定义为终态，不允许流转", ex.getMessage());
    }

    @Test
    void changeStatus_archivedToInactive_throwsTerminal() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_ARCHIVED, 1));
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("已归档(ARCHIVED)的报表定义为终态，不允许流转", ex.getMessage());
    }

    @Test
    void changeStatus_draftToDraft_throwsSameStatus() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("DRAFT");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表定义当前已处于 DRAFT 状态，无需重复操作", ex.getMessage());
    }

    @Test
    void changeStatus_invalidTarget_throws() {
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("DELETED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("目标状态不正确：DELETED", ex.getMessage());
    }

    @Test
    void changeStatus_otherCompany_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 2L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表定义不存在或无权访问", ex.getMessage());
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
    }

    @Test
    void changeStatus_groupRow_skipsWritable() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, null, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("INACTIVE");
        service.changeStatus(null, 10L, request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(txService).changeStatus(any(), eq("INACTIVE"), any(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_anomalousCurrentStatus_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, "BROKEN", 1));
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表定义当前状态异常", ex.getMessage());
    }

    @Test
    void changeStatus_idempotencyReplay_skipsTx() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(10L);
        ReportDefinitionStatusRequest request = new ReportDefinitionStatusRequest();
        request.setTargetStatus("ARCHIVED");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService, never()).changeStatus(any(), anyString(), any(), any(), anyString(),
                anyString());
    }

    // ------------------------------------------------------------ 发布

    @Test
    void publish_draft_succeedsWithDefaultReason() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        String id = service.publish(1L, 10L, null, "k");
        assertEquals("10", id);
        verify(txService).publish(eq(current), eq("发布报表定义"), eq(operator), eq("k"),
                anyString());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void publish_draftWithReason_passesReason() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        ReportDefinitionPublishRequest request = new ReportDefinitionPublishRequest();
        request.setReason("首次发布");
        service.publish(1L, 10L, request, "k");
        verify(txService).publish(eq(current), eq("首次发布"), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void publish_withActiveDataset_succeeds() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        current.setDatasetId(300L);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        when(datasetMapper.selectById(300L)).thenReturn(
                dataset(300L, 1L, ReportCatalogConstants.STATUS_ACTIVE));
        assertEquals("10", service.publish(1L, 10L, null, "k"));
        verify(txService).publish(eq(current), anyString(), eq(operator), eq("k"), anyString());
    }

    @Test
    void publish_datasetDraft_throwsNotActive() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        current.setDatasetId(300L);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        when(datasetMapper.selectById(300L)).thenReturn(
                dataset(300L, 1L, ReportCatalogConstants.STATUS_DRAFT));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(1L, 10L, null, "k"));
        assertEquals("报表引用的数据集未生效(ACTIVE)，无法发布", ex.getMessage());
    }

    @Test
    void publish_datasetOtherCompany_throws() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        current.setDatasetId(300L);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        when(datasetMapper.selectById(300L)).thenReturn(
                dataset(300L, 2L, ReportCatalogConstants.STATUS_ACTIVE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(1L, 10L, null, "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void publish_categoryMissing_throws() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(100L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(1L, 10L, null, "k"));
        assertEquals("报表分类不存在或无权访问", ex.getMessage());
    }

    @Test
    void publish_nonDraft_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(1L, 10L, null, "k"));
        assertEquals("仅草稿(DRAFT)状态的报表定义可发布，当前状态：ACTIVE", ex.getMessage());
    }

    @Test
    void publish_otherCompany_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 2L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(1L, 10L, null, "k"));
        assertEquals("报表定义不存在或无权访问", ex.getMessage());
    }

    @Test
    void publish_missingDefinition_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(1L, 10L, null, "k"));
        assertEquals("报表定义不存在或无权访问", ex.getMessage());
    }

    @Test
    void publish_groupRow_skipsWritable() {
        ReportDefinition current = definition(10L, null, ReportCatalogConstants.STATUS_DRAFT, 1);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        assertEquals("10", service.publish(null, 10L, null, "k"));
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
    }

    @Test
    void publish_idempotencyReplay_returnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(77L);
        assertEquals("77", service.publish(1L, 10L, null, "k"));
        verify(definitionMapper, never()).selectById(any());
        verify(txService, never()).publish(any(), anyString(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 升级版本

    @Test
    void newVersion_active_incrementsVersion() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        String id = service.newVersion(1L, 10L, null, "k");
        assertEquals("10", id);
        verify(txService).newVersion(eq(current), eq(2), eq("升级报表定义版本"), eq(operator),
                eq("k"), anyString());
    }

    @Test
    void newVersion_inactive_usesCurrentVersionPlusOne() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_INACTIVE, 2);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        ReportDefinitionNewVersionRequest request = new ReportDefinitionNewVersionRequest();
        request.setReason("新增季度字段");
        service.newVersion(1L, 10L, request, "k");
        verify(txService).newVersion(eq(current), eq(3), eq("新增季度字段"), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void newVersion_versionNull_defaultsOneThenTwo() {
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, null);
        when(definitionMapper.selectById(10L)).thenReturn(current);
        service.newVersion(1L, 10L, null, "k");
        verify(txService).newVersion(eq(current), eq(2), anyString(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void newVersion_draft_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.newVersion(1L, 10L, null, "k"));
        assertEquals("仅已生效(ACTIVE)或已停用(INACTIVE)的报表定义允许升级版本，当前状态：DRAFT",
                ex.getMessage());
    }

    @Test
    void newVersion_archived_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 1L, ReportCatalogConstants.STATUS_ARCHIVED, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.newVersion(1L, 10L, null, "k"));
        assertEquals("仅已生效(ACTIVE)或已停用(INACTIVE)的报表定义允许升级版本，当前状态：ARCHIVED",
                ex.getMessage());
    }

    @Test
    void newVersion_otherCompany_throws() {
        when(definitionMapper.selectById(10L)).thenReturn(
                definition(10L, 2L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.newVersion(1L, 10L, null, "k"));
        assertEquals("报表定义不存在或无权访问", ex.getMessage());
    }

    @Test
    void newVersion_idempotencyReplay_returnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(77L);
        assertEquals("77", service.newVersion(1L, 10L, null, "k"));
        verify(txService, never()).newVersion(any(), anyInt(), anyString(), any(), anyString(),
                anyString());
    }

    // ------------------------------------------------------------ 写事务（真实 TxService）

    @Test
    void tx_create_companyRow_writesAuditAndGroupSkips() {
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition entity = definition(0L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        Long id = realTx.create(entity, "新增", operator, "k", "fp");
        assertEquals(2001L, id);
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_DEFINITION),
                eq(2001L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("DRAFT"), eq("CREATE"),
                eq(operator), eq("新增"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DEFINITION, "k", "fp",
                2001L, 1L, 2L);
    }

    @Test
    void tx_create_groupRow_skipsAudit() {
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        realTx.create(definition(0L, null, ReportCatalogConstants.STATUS_DRAFT, 1), "新增",
                operator, "k", "fp");
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
    }

    @Test
    void tx_create_duplicateKey_translates() {
        when(definitionMapper.insert(any(ReportDefinition.class)))
                .thenThrow(new DuplicateKeyException("uk"));
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ServiceException ex = assertThrows(ServiceException.class, () -> realTx.create(
                definition(0L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1), "r", operator, "k",
                "fp"));
        assertEquals("报表编码已存在", ex.getMessage());
    }

    @Test
    void tx_update_casZero_throwsConflict() {
        when(definitionMapper.update(isNull(), any())).thenReturn(0);
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        ReportDefinition patch = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.update(current, patch, "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表定义已被他人修改或删除"));
    }

    @Test
    void tx_changeStatus_success_writesAudit() {
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        realTx.changeStatus(current, "INACTIVE", "停用", operator, "k", "fp");
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_DEFINITION),
                eq(10L), eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("INACTIVE"), eq("STATUS"),
                eq(operator), eq("停用"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DEFINITION, "k",
                "fp", 10L, 1L, 2L);
    }

    @Test
    void tx_publish_updatesStatusWritesSnapshotAndAudit() {
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 2);
        current.setDatasetId(300L);
        realTx.publish(current, "发布", operator, "k", "fp");
        verify(versionTxService).upsertSnapshot(eq(10L), eq(2), eq("{\"layout\":\"grid\"}"),
                eq("{\"period\":\"month\"}"), eq(300L), eq("发布"), eq(2L),
                any(LocalDateTime.class), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_DEFINITION),
                eq(10L), eq(StatusLog.DIM_BUSINESS), eq("DRAFT"), eq("ACTIVE"), eq("PUBLISH"),
                eq(operator), eq("发布"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DEFINITION, "k",
                "fp", 10L, 1L, 2L);
        verify(definitionMapper).update(isNull(), any());
    }

    @Test
    void tx_publish_versionNull_snapshotVersionOne() {
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, null);
        realTx.publish(current, "发布", operator, "k", "fp");
        verify(versionTxService).upsertSnapshot(eq(10L), eq(1), any(), any(), any(), eq("发布"),
                eq(2L), any(LocalDateTime.class), eq(2L));
    }

    @Test
    void tx_publish_groupRow_skipsAudit() {
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, null, ReportCatalogConstants.STATUS_DRAFT, 1);
        realTx.publish(current, "发布", operator, "k", "fp");
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
        verify(versionTxService).upsertSnapshot(eq(10L), eq(1), any(), any(), any(), anyString(),
                eq(2L), any(LocalDateTime.class), eq(2L));
    }

    @Test
    void tx_publish_casZero_throwsBeforeSnapshot() {
        when(definitionMapper.update(isNull(), any())).thenReturn(0);
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_DRAFT, 1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.publish(current, "发布", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表定义已被他人修改或删除"));
        verify(versionTxService, never()).upsertSnapshot(any(), any(), any(), any(), any(), any(),
                any(), any(), any());
    }

    @Test
    void tx_newVersion_resetsDraftAndAppendsSnapshot() {
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        current.setDatasetId(300L);
        Long id = realTx.newVersion(current, 2, "升级版本", operator, "k", "fp");
        assertEquals(10L, id);
        ArgumentCaptor<ReportDefinitionVersion> captor =
                ArgumentCaptor.forClass(ReportDefinitionVersion.class);
        verify(versionTxService).insertSnapshot(captor.capture());
        ReportDefinitionVersion snapshot = captor.getValue();
        assertEquals(10L, snapshot.getReportId());
        assertEquals(2, snapshot.getVersionNo());
        assertEquals("{\"layout\":\"grid\"}", snapshot.getReportConfig());
        assertEquals("{\"period\":\"month\"}", snapshot.getParameterConfig());
        assertEquals(300L, snapshot.getDatasetId());
        assertEquals("升级版本", snapshot.getChangeReason());
        assertNull(snapshot.getPublishedBy());
        assertNull(snapshot.getPublishedAt());
        assertEquals(2L, snapshot.getCreatedBy());
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_DEFINITION),
                eq(10L), eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("DRAFT"),
                eq("NEW_VERSION"), eq(operator), eq("升级版本"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DEFINITION, "k",
                "fp", 10L, 1L, 2L);
    }

    @Test
    void tx_newVersion_blankReportConfig_defaultsEmptyObject() {
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        current.setReportConfig("  ");
        realTx.newVersion(current, 2, "升级版本", operator, "k", "fp");
        ArgumentCaptor<ReportDefinitionVersion> captor =
                ArgumentCaptor.forClass(ReportDefinitionVersion.class);
        verify(versionTxService).insertSnapshot(captor.capture());
        assertEquals("{}", captor.getValue().getReportConfig());
    }

    @Test
    void tx_newVersion_casZero_throwsBeforeInsert() {
        when(definitionMapper.update(isNull(), any())).thenReturn(0);
        ReportDefinitionTxService realTx = new ReportDefinitionTxService(definitionMapper,
                versionTxService, auditTrail, idempotencyGuard);
        ReportDefinition current = definition(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.newVersion(current, 2, "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表定义已被他人修改或删除"));
        verify(versionTxService, never()).insertSnapshot(any());
    }
}
