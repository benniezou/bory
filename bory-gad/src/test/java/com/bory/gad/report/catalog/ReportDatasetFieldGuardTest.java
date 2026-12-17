package com.bory.gad.report.catalog;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.domain.ReportDatasetField;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldQuery;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportDatasetFieldMapper;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.catalog.service.impl.ReportDatasetFieldServiceImpl;
import com.bory.gad.report.catalog.service.impl.ReportDatasetFieldTxService;
import com.bory.gad.report.catalog.vo.ReportDatasetFieldVO;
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
 * 数据集字段白名单守卫：(dataset_id, field_code) 唯一、仅所属数据集 DRAFT 时可维护（否则白名单锁定）、
 * MEASURE 必须非 NONE 聚合、DIMENSION/FILTER 不允许非 NONE 聚合、is_sensitive=1 必须配置 mask_rule、
 * 标志位 0/1、字段编码与所属数据集不可修改、公司隔离（通过数据集）、CAS 与审计。
 */
class ReportDatasetFieldGuardTest extends ReportGuardTestBase {

    private ReportDatasetFieldMapper fieldMapper;
    private ReportDatasetMapper datasetMapper;
    private ReportDatasetFieldTxService txService;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportDatasetFieldServiceImpl service;
    private ReportDataset draftDataset;

    @BeforeEach
    void setUp() {
        fieldMapper = mock(ReportDatasetFieldMapper.class);
        datasetMapper = mock(ReportDatasetMapper.class);
        txService = mock(ReportDatasetFieldTxService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        draftDataset = dataset(100L, 1L, ReportCatalogConstants.STATUS_DRAFT);
        service = new ReportDatasetFieldServiceImpl(txService, fieldMapper, datasetMapper,
                idempotencyGuard, companyScopeResolver);
        when(datasetMapper.selectById(100L)).thenReturn(draftDataset);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.create(any(ReportDatasetField.class), any(ReportDataset.class), any(),
                any(), anyString(), anyString())).thenReturn(2001L);
        when(fieldMapper.insert(any(ReportDatasetField.class))).thenAnswer(invocation -> {
            ReportDatasetField entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        });
        when(fieldMapper.update(isNull(), any())).thenReturn(1);
        when(fieldMapper.selectCount(any())).thenReturn(0L);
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

    private static ReportDatasetFieldUpsertRequest request() {
        ReportDatasetFieldUpsertRequest request = new ReportDatasetFieldUpsertRequest();
        request.setCompanyId(1L);
        request.setDatasetId(100L);
        request.setFieldCode("AMOUNT");
        request.setFieldName("金额");
        request.setSourceField("amount");
        request.setFieldType("DECIMAL");
        request.setFieldRole("MEASURE");
        request.setAggregationType("SUM");
        request.setIsFilterable(1);
        request.setIsSortable(1);
        request.setIsExportable(1);
        request.setIsSensitive(0);
        request.setSortOrder(1);
        request.setReason("新增字段");
        return request;
    }

    private static ReportDatasetField field(long id, long datasetId, String fieldCode, String status) {
        ReportDatasetField field = new ReportDatasetField();
        field.setId(id);
        field.setDatasetId(datasetId);
        field.setFieldCode(fieldCode);
        field.setFieldName("金额");
        field.setSourceField("amount");
        field.setFieldType("DECIMAL");
        field.setFieldRole("MEASURE");
        field.setAggregationType("SUM");
        field.setIsFilterable(1);
        field.setIsSortable(1);
        field.setIsExportable(1);
        field.setIsSensitive(0);
        field.setSortOrder(1);
        field.setFieldStatus(status);
        field.setCreatedAt(LocalDateTime.now());
        field.setUpdatedAt(LocalDateTime.now());
        return field;
    }

    // ------------------------------------------------------------ 新增

    @Test
    void create_success_measureWithSum() {
        String id = service.create(request(), "k");
        assertEquals("2001", id);
        ArgumentCaptor<ReportDatasetField> captor = ArgumentCaptor.forClass(ReportDatasetField.class);
        verify(txService).create(captor.capture(), eq(draftDataset), eq("新增字段"), eq(operator),
                eq("k"), anyString());
        ReportDatasetField saved = captor.getValue();
        assertEquals(100L, saved.getDatasetId());
        assertEquals("AMOUNT", saved.getFieldCode());
        assertEquals("MEASURE", saved.getFieldRole());
        assertEquals("SUM", saved.getAggregationType());
        assertEquals(1, saved.getIsFilterable());
        assertEquals(1, saved.getIsSortable());
        assertEquals(1, saved.getIsExportable());
        assertEquals(0, saved.getIsSensitive());
        assertEquals(ReportCatalogConstants.STATUS_ACTIVE, saved.getFieldStatus());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_defaultsDimensionRoleAndFlags() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setFieldRole(null);
        request.setAggregationType(null);
        request.setIsFilterable(null);
        request.setIsSortable(null);
        request.setIsExportable(null);
        request.setIsSensitive(null);
        request.setSortOrder(null);
        service.create(request, "k");
        ArgumentCaptor<ReportDatasetField> captor = ArgumentCaptor.forClass(ReportDatasetField.class);
        verify(txService).create(captor.capture(), any(), any(), any(), anyString(), anyString());
        ReportDatasetField saved = captor.getValue();
        assertEquals("DIMENSION", saved.getFieldRole());
        assertNull(saved.getAggregationType());
        assertEquals(0, saved.getIsFilterable());
        assertEquals(0, saved.getIsSortable());
        assertEquals(1, saved.getIsExportable());
        assertEquals(0, saved.getIsSensitive());
        assertEquals(0, saved.getSortOrder());
    }

    @Test
    void create_measureWithoutAggregation_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setAggregationType(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("度量(MEASURE)字段必须指定非 NONE 的聚合类型", ex.getMessage());
    }

    @Test
    void create_measureWithNoneAggregation_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setAggregationType("NONE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("度量(MEASURE)字段必须指定非 NONE 的聚合类型", ex.getMessage());
    }

    @Test
    void create_dimensionWithAggregation_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setFieldRole("DIMENSION");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("维度/筛选字段不允许配置非 NONE 的聚合类型", ex.getMessage());
    }

    @Test
    void create_filterWithNoneAggregation_allowed() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setFieldRole("FILTER");
        request.setAggregationType("NONE");
        service.create(request, "k");
        ArgumentCaptor<ReportDatasetField> captor = ArgumentCaptor.forClass(ReportDatasetField.class);
        verify(txService).create(captor.capture(), any(), any(), any(), anyString(), anyString());
        assertEquals("FILTER", captor.getValue().getFieldRole());
        assertEquals("NONE", captor.getValue().getAggregationType());
    }

    @Test
    void create_invalidAggregationType_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setAggregationType("MEDIAN");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("聚合类型不正确：MEDIAN", ex.getMessage());
    }

    @Test
    void create_invalidFieldType_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setFieldType("BLOB");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("字段类型不正确：BLOB", ex.getMessage());
    }

    @Test
    void create_invalidFieldRole_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setFieldRole("AXIS");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("字段角色不正确：AXIS", ex.getMessage());
    }

    @Test
    void create_lowercaseFieldTypeAndRoleNormalized() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setFieldType("decimal");
        request.setFieldRole("measure");
        request.setAggregationType("avg");
        service.create(request, "k");
        ArgumentCaptor<ReportDatasetField> captor = ArgumentCaptor.forClass(ReportDatasetField.class);
        verify(txService).create(captor.capture(), any(), any(), any(), anyString(), anyString());
        assertEquals("DECIMAL", captor.getValue().getFieldType());
        assertEquals("MEASURE", captor.getValue().getFieldRole());
        assertEquals("AVG", captor.getValue().getAggregationType());
    }

    @Test
    void create_sensitiveWithoutMaskRule_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setIsSensitive(1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("敏感字段必须配置脱敏规则", ex.getMessage());
    }

    @Test
    void create_sensitiveWithMaskRule_succeeds() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setIsSensitive(1);
        request.setMaskRule("PHONE_MASK");
        service.create(request, "k");
        ArgumentCaptor<ReportDatasetField> captor = ArgumentCaptor.forClass(ReportDatasetField.class);
        verify(txService).create(captor.capture(), any(), any(), any(), anyString(), anyString());
        assertEquals(1, captor.getValue().getIsSensitive());
        assertEquals("PHONE_MASK", captor.getValue().getMaskRule());
    }

    @Test
    void create_invalidSensitiveFlag_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setIsSensitive(2);
        request.setMaskRule("X");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("是否敏感字段只能为 0 或 1", ex.getMessage());
    }

    @Test
    void create_invalidExportableFlag_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setIsExportable(-1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("是否可导出只能为 0 或 1", ex.getMessage());
    }

    @Test
    void create_negativeSortOrder_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setSortOrder(-5);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("排序不能为负数", ex.getMessage());
    }

    @Test
    void create_datasetActive_whitelistLocked() {
        when(datasetMapper.selectById(100L)).thenReturn(
                dataset(100L, 1L, ReportCatalogConstants.STATUS_ACTIVE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("仅草稿(DRAFT)状态的数据集允许新增字段白名单，字段白名单已锁定，当前状态：ACTIVE",
                ex.getMessage());
    }

    @Test
    void create_datasetInactive_whitelistLocked() {
        when(datasetMapper.selectById(100L)).thenReturn(
                dataset(100L, 1L, ReportCatalogConstants.STATUS_INACTIVE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertTrue(ex.getMessage().contains("当前状态：INACTIVE"));
    }

    @Test
    void create_datasetMissing_throws() {
        when(datasetMapper.selectById(100L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_otherCompanyRequest_throws() {
        ReportDatasetFieldUpsertRequest request = request();
        request.setCompanyId(2L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_groupDataset_skipsWritable() {
        ReportDataset group = dataset(100L, null, ReportCatalogConstants.STATUS_DRAFT);
        when(datasetMapper.selectById(100L)).thenReturn(group);
        ReportDatasetFieldUpsertRequest request = request();
        request.setCompanyId(null);
        service.create(request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(txService).create(any(), eq(group), any(), any(), anyString(), anyString());
    }

    @Test
    void create_duplicateFieldCode_throws() {
        when(fieldMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("字段编码在该数据集下已存在", ex.getMessage());
    }

    @Test
    void create_idempotencyReplay_returnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(7701L);
        assertEquals("7701", service.create(request(), "k"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_success_passesPatch() {
        ReportDatasetField current = field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        when(fieldMapper.selectById(10L)).thenReturn(current);
        ReportDatasetFieldUpsertRequest request = request();
        request.setFieldName("金额（含税）");
        request.setReason("改名");
        service.update(10L, request, "k");
        ArgumentCaptor<ReportDatasetField> captor = ArgumentCaptor.forClass(ReportDatasetField.class);
        verify(txService).update(eq(current), captor.capture(), eq(draftDataset), eq("改名"),
                eq(operator), eq("k"), anyString());
        assertEquals("金额（含税）", captor.getValue().getFieldName());
        assertEquals("SUM", captor.getValue().getAggregationType());
    }

    @Test
    void update_datasetLocked_throws() {
        when(fieldMapper.selectById(10L)).thenReturn(field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE));
        when(datasetMapper.selectById(100L)).thenReturn(
                dataset(100L, 1L, ReportCatalogConstants.STATUS_ACTIVE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("仅草稿(DRAFT)状态的数据集允许修改字段白名单，字段白名单已锁定，当前状态：ACTIVE",
                ex.getMessage());
    }

    @Test
    void update_datasetIdChanged_throws() {
        when(fieldMapper.selectById(10L)).thenReturn(field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE));
        ReportDatasetFieldUpsertRequest request = request();
        request.setDatasetId(101L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("字段所属数据集不允许修改", ex.getMessage());
    }

    @Test
    void update_fieldCodeChanged_throws() {
        when(fieldMapper.selectById(10L)).thenReturn(field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE));
        ReportDatasetFieldUpsertRequest request = request();
        request.setFieldCode("AMOUNT_TAX");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("字段编码不允许修改", ex.getMessage());
    }

    @Test
    void update_missingField_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("数据集字段不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_otherCompanyRequest_throws() {
        when(fieldMapper.selectById(10L)).thenReturn(field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE));
        ReportDatasetFieldUpsertRequest request = request();
        request.setCompanyId(2L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_idempotencyReplay_skipsTx() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(10L);
        service.update(10L, request(), "k");
        verify(txService, never()).update(any(), any(), any(), any(), any(), anyString(),
                anyString());
    }

    // ------------------------------------------------------------ 状态变更

    @Test
    void changeStatus_activeToInactive_succeeds() {
        ReportDatasetField current = field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        when(fieldMapper.selectById(10L)).thenReturn(current);
        ReportDatasetFieldStatusRequest request = new ReportDatasetFieldStatusRequest();
        request.setTargetStatus("INACTIVE");
        request.setReason("停用字段");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq(draftDataset), eq("INACTIVE"),
                eq("停用字段"), eq(operator), eq("k"), anyString());
    }

    @Test
    void changeStatus_datasetLocked_throws() {
        when(fieldMapper.selectById(10L)).thenReturn(field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE));
        when(datasetMapper.selectById(100L)).thenReturn(
                dataset(100L, 1L, ReportCatalogConstants.STATUS_INACTIVE));
        ReportDatasetFieldStatusRequest request = new ReportDatasetFieldStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertTrue(ex.getMessage().contains("变更字段状态"));
    }

    @Test
    void changeStatus_sameStatus_throws() {
        when(fieldMapper.selectById(10L)).thenReturn(field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE));
        ReportDatasetFieldStatusRequest request = new ReportDatasetFieldStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("数据集字段当前已处于 ACTIVE 状态，无需重复操作", ex.getMessage());
    }

    @Test
    void changeStatus_invalidTarget_throws() {
        ReportDatasetFieldStatusRequest request = new ReportDatasetFieldStatusRequest();
        request.setTargetStatus("DELETED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("目标状态不正确：DELETED", ex.getMessage());
    }

    @Test
    void changeStatus_otherCompanyPath_throws() {
        when(fieldMapper.selectById(10L)).thenReturn(field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE));
        ReportDatasetFieldStatusRequest request = new ReportDatasetFieldStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(2L, 10L, request, "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void changeStatus_groupDataset_skipsWritable() {
        ReportDataset group = dataset(100L, null, ReportCatalogConstants.STATUS_DRAFT);
        when(datasetMapper.selectById(100L)).thenReturn(group);
        ReportDatasetField current = field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        when(fieldMapper.selectById(10L)).thenReturn(current);
        ReportDatasetFieldStatusRequest request = new ReportDatasetFieldStatusRequest();
        request.setTargetStatus("INACTIVE");
        service.changeStatus(null, 10L, request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(txService).transition(eq(current), eq(group), eq("INACTIVE"), any(), eq(operator),
                eq("k"), anyString());
    }

    @Test
    void changeStatus_idempotencyReplay_skipsTx() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(10L);
        ReportDatasetFieldStatusRequest request = new ReportDatasetFieldStatusRequest();
        request.setTargetStatus("INACTIVE");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService, never()).transition(any(), any(), anyString(), any(), any(), anyString(),
                anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_missingDatasetId_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ReportDatasetFieldQuery()));
        assertEquals("数据集ID不能为空", ex.getMessage());
    }

    @Test
    void page_datasetOtherCompany_throws() {
        when(datasetMapper.selectById(100L)).thenReturn(
                dataset(100L, 2L, ReportCatalogConstants.STATUS_ACTIVE));
        ReportDatasetFieldQuery query = new ReportDatasetFieldQuery();
        query.setDatasetId(100L);
        query.setCompanyId(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void page_invalidSensitiveFilter_throws() {
        ReportDatasetFieldQuery query = new ReportDatasetFieldQuery();
        query.setDatasetId(100L);
        query.setCompanyId(1L);
        query.setIsSensitive(2);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("是否敏感字段只能为 0 或 1", ex.getMessage());
    }

    @Test
    void page_success_mapsRecords() {
        Page<ReportDatasetField> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(field(10L, 100L, "AMOUNT", ReportCatalogConstants.STATUS_ACTIVE)));
        when(fieldMapper.selectPage(any(), any())).thenReturn(page);
        ReportDatasetFieldQuery query = new ReportDatasetFieldQuery();
        query.setDatasetId(100L);
        query.setCompanyId(1L);
        query.setFieldType("decimal");
        query.setFieldRole("measure");
        var result = service.page(query);
        ReportDatasetFieldVO vo = result.getRecords().get(0);
        assertEquals("10", vo.getId());
        assertEquals("100", vo.getDatasetId());
        assertEquals("AMOUNT", vo.getFieldCode());
        assertEquals("SUM", vo.getAggregationType());
    }

    @Test
    void detail_companyIsolationAndVisibility() {
        ReportDatasetField f = field(10L, 100L, "AMOUNT", ReportCatalogConstants.STATUS_ACTIVE);
        when(fieldMapper.selectById(10L)).thenReturn(f);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(2L, 10L));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.detail(null, 10L));
        assertEquals("报表数据集不存在或无权访问", ex2.getMessage());
        assertEquals("AMOUNT", service.detail(1L, 10L).getFieldCode());

        when(datasetMapper.selectById(100L)).thenReturn(
                dataset(100L, null, ReportCatalogConstants.STATUS_ACTIVE));
        assertEquals("AMOUNT", service.detail(null, 10L).getFieldCode());
    }

    @Test
    void detail_missingField_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 10L));
        assertEquals("数据集字段不存在或无权访问", ex.getMessage());
    }

    // ------------------------------------------------------------ 写事务

    @Test
    void tx_create_companyDataset_writesAuditWithDatasetCompany() {
        ReportDatasetFieldTxService realTx = new ReportDatasetFieldTxService(fieldMapper, auditTrail,
                idempotencyGuard);
        ReportDatasetField entity = field(0L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        Long id = realTx.create(entity, draftDataset, "新增", operator, "k", "fp");
        assertEquals(2001L, id);
        verify(auditTrail).logStatus(eq(1L),
                eq(ReportCatalogConstants.BUSINESS_TYPE_DATASET_FIELD), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq("ACTIVE"), eq("CREATE"), eq(operator),
                eq("新增"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DATASET_FIELD, "k",
                "fp", 2001L, 1L, 2L);
    }

    @Test
    void tx_create_groupDataset_skipsAudit() {
        ReportDatasetFieldTxService realTx = new ReportDatasetFieldTxService(fieldMapper, auditTrail,
                idempotencyGuard);
        ReportDataset group = dataset(100L, null, ReportCatalogConstants.STATUS_DRAFT);
        ReportDatasetField entity = field(0L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        realTx.create(entity, group, "新增", operator, "k", "fp");
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DATASET_FIELD, "k",
                "fp", 2001L, null, 2L);
    }

    @Test
    void tx_create_duplicateKey_translates() {
        when(fieldMapper.insert(any(ReportDatasetField.class)))
                .thenThrow(new DuplicateKeyException("uk"));
        ReportDatasetFieldTxService realTx = new ReportDatasetFieldTxService(fieldMapper, auditTrail,
                idempotencyGuard);
        ReportDatasetField entity = field(0L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.create(entity, draftDataset, "r", operator, "k", "fp"));
        assertEquals("字段编码在该数据集下已存在", ex.getMessage());
    }

    @Test
    void tx_update_casZero_throwsConflict() {
        when(fieldMapper.update(isNull(), any())).thenReturn(0);
        ReportDatasetFieldTxService realTx = new ReportDatasetFieldTxService(fieldMapper, auditTrail,
                idempotencyGuard);
        ReportDatasetField current = field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        ReportDatasetField patch = field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.update(current, patch, draftDataset, "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("数据集字段已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
    }

    @Test
    void tx_transition_success_writesAudit() {
        ReportDatasetFieldTxService realTx = new ReportDatasetFieldTxService(fieldMapper, auditTrail,
                idempotencyGuard);
        ReportDatasetField current = field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        realTx.transition(current, draftDataset, "INACTIVE", "停用", operator, "k", "fp");
        verify(auditTrail).logStatus(eq(1L),
                eq(ReportCatalogConstants.BUSINESS_TYPE_DATASET_FIELD), eq(10L),
                eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("INACTIVE"), eq("STATUS"),
                eq(operator), eq("停用"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_DATASET_FIELD, "k",
                "fp", 10L, 1L, 2L);
    }

    @Test
    void tx_transition_casZero_throwsConflict() {
        when(fieldMapper.update(isNull(), any())).thenReturn(0);
        ReportDatasetFieldTxService realTx = new ReportDatasetFieldTxService(fieldMapper, auditTrail,
                idempotencyGuard);
        ReportDatasetField current = field(10L, 100L, "AMOUNT",
                ReportCatalogConstants.STATUS_ACTIVE);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.transition(current, draftDataset, "INACTIVE", "r", operator, "k",
                        "fp"));
        assertTrue(ex.getMessage().contains("数据集字段已被他人修改或删除"));
    }
}
