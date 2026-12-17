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
import com.bory.gad.report.catalog.domain.ReportMetric;
import com.bory.gad.report.catalog.dto.ReportMetricQuery;
import com.bory.gad.report.catalog.dto.ReportMetricStatusRequest;
import com.bory.gad.report.catalog.dto.ReportMetricUpsertRequest;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.catalog.mapper.ReportMetricMapper;
import com.bory.gad.report.catalog.service.impl.ReportMetricServiceImpl;
import com.bory.gad.report.catalog.service.impl.ReportMetricTxService;
import com.bory.gad.report.catalog.vo.ReportMetricVO;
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
 * 报表指标守卫：同公司范围唯一（含 IS NULL 查重）、metric_type 受控枚举、dataset 必填且同公司范围、
 * expression_config 合法非空 JSON 且拒绝分号/SQL 注释/SQL 关键字、precision_scale 0~10、币种模式、
 * 编码不可修改、编辑版本 +1 且拒绝过期版本、ACTIVE↔INACTIVE、公司隔离、CAS 与审计。
 */
class ReportMetricGuardTest extends ReportGuardTestBase {

    private ReportMetricMapper metricMapper;
    private ReportDatasetMapper datasetMapper;
    private ReportMetricTxService txService;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportMetricServiceImpl service;

    @BeforeEach
    void setUp() {
        metricMapper = mock(ReportMetricMapper.class);
        datasetMapper = mock(ReportDatasetMapper.class);
        txService = mock(ReportMetricTxService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ReportMetricServiceImpl(txService, metricMapper, datasetMapper,
                idempotencyGuard, companyScopeResolver);
        when(datasetMapper.selectById(100L)).thenReturn(dataset(100L, 1L,
                ReportCatalogConstants.STATUS_ACTIVE));
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(txService.create(any(ReportMetric.class), any(), any(), anyString(), anyString()))
                .thenReturn(2001L);
        when(metricMapper.insert(any(ReportMetric.class))).thenAnswer(invocation -> {
            ReportMetric entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        });
        when(metricMapper.update(isNull(), any())).thenReturn(1);
        when(metricMapper.selectCount(any())).thenReturn(0L);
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

    private static ReportMetricUpsertRequest request() {
        ReportMetricUpsertRequest request = new ReportMetricUpsertRequest();
        request.setScopeType("COMPANY");
        request.setCompanyId(1L);
        request.setMetricCode("METRIC_REVENUE");
        request.setMetricName("收入");
        request.setMetricDomain("FMS");
        request.setMetricType("SUM");
        request.setDatasetId(100L);
        request.setExpressionConfig("{\"field\":\"amount\",\"agg\":\"SUM\"}");
        request.setUnitName("元");
        request.setPrecisionScale(2);
        request.setCurrencyMode("ORIGINAL");
        request.setMetricDescription("营业收入指标");
        request.setReason("新增指标");
        return request;
    }

    private static ReportMetric metric(long id, Long companyId, String status, Integer version) {
        ReportMetric metric = new ReportMetric();
        metric.setId(id);
        metric.setCompanyId(companyId);
        metric.setMetricCode("METRIC_REVENUE");
        metric.setMetricName("收入");
        metric.setMetricDomain("FMS");
        metric.setMetricType("SUM");
        metric.setDatasetId(100L);
        metric.setExpressionConfig("{\"field\":\"amount\",\"agg\":\"SUM\"}");
        metric.setUnitName("元");
        metric.setPrecisionScale(2);
        metric.setCurrencyMode("ORIGINAL");
        metric.setMetricVersion(version);
        metric.setMetricStatus(status);
        metric.setCreatedBy(1L);
        metric.setCreatedAt(LocalDateTime.now());
        metric.setUpdatedAt(LocalDateTime.now());
        return metric;
    }

    // ------------------------------------------------------------ 新增

    @Test
    void create_success_defaultsAndFields() {
        String id = service.create(request(), "k");
        assertEquals("2001", id);
        ArgumentCaptor<ReportMetric> captor = ArgumentCaptor.forClass(ReportMetric.class);
        verify(txService).create(captor.capture(), eq("新增指标"), eq(operator), eq("k"),
                anyString());
        ReportMetric saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("METRIC_REVENUE", saved.getMetricCode());
        assertEquals("SUM", saved.getMetricType());
        assertEquals(100L, saved.getDatasetId());
        assertEquals(2, saved.getPrecisionScale());
        assertEquals("ORIGINAL", saved.getCurrencyMode());
        assertEquals(1, saved.getMetricVersion());
        assertEquals(ReportCatalogConstants.STATUS_ACTIVE, saved.getMetricStatus());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_defaultsPrecisionAndVersionAndCurrency() {
        ReportMetricUpsertRequest request = request();
        request.setPrecisionScale(null);
        request.setCurrencyMode(null);
        request.setMetricVersion(null);
        service.create(request, "k");
        ArgumentCaptor<ReportMetric> captor = ArgumentCaptor.forClass(ReportMetric.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals(2, captor.getValue().getPrecisionScale());
        assertNull(captor.getValue().getCurrencyMode());
        assertEquals(1, captor.getValue().getMetricVersion());
    }

    @Test
    void create_explicitPositiveVersion_used() {
        ReportMetricUpsertRequest request = request();
        request.setMetricVersion(3);
        service.create(request, "k");
        ArgumentCaptor<ReportMetric> captor = ArgumentCaptor.forClass(ReportMetric.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals(3, captor.getValue().getMetricVersion());
    }

    @Test
    void create_nonPositiveVersion_throws() {
        ReportMetricUpsertRequest request = request();
        request.setMetricVersion(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标版本必须为正整数", ex.getMessage());
    }

    @Test
    void create_lowercaseEnumsNormalized() {
        ReportMetricUpsertRequest request = request();
        request.setMetricType("ratio");
        request.setCurrencyMode("base");
        service.create(request, "k");
        ArgumentCaptor<ReportMetric> captor = ArgumentCaptor.forClass(ReportMetric.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals("RATIO", captor.getValue().getMetricType());
        assertEquals("BASE", captor.getValue().getCurrencyMode());
    }

    @Test
    void create_invalidMetricType_throws() {
        ReportMetricUpsertRequest request = request();
        request.setMetricType("MEDIAN");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标类型不正确：MEDIAN", ex.getMessage());
    }

    @Test
    void create_invalidCurrencyMode_throws() {
        ReportMetricUpsertRequest request = request();
        request.setCurrencyMode("USD");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("币种模式不正确：USD", ex.getMessage());
    }

    @Test
    void create_blankMetricDomain_throws() {
        ReportMetricUpsertRequest request = request();
        request.setMetricDomain(" ");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标业务域不能为空", ex.getMessage());
    }

    @Test
    void create_blankMetricCode_throws() {
        ReportMetricUpsertRequest request = request();
        request.setMetricCode("");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标编码不能为空", ex.getMessage());
    }

    @Test
    void create_precisionNegative_throws() {
        ReportMetricUpsertRequest request = request();
        request.setPrecisionScale(-1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("展示精度必须在 0 到 10 之间", ex.getMessage());
    }

    @Test
    void create_precisionAboveMax_throws() {
        ReportMetricUpsertRequest request = request();
        request.setPrecisionScale(11);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("展示精度必须在 0 到 10 之间", ex.getMessage());
    }

    @Test
    void create_precisionBoundariesAllowed() {
        ReportMetricUpsertRequest request = request();
        request.setPrecisionScale(0);
        service.create(request, "k");
        request.setPrecisionScale(10);
        service.create(request, "k");
        verify(txService, org.mockito.Mockito.times(2)).create(any(), any(), any(), anyString(),
                anyString());
    }

    // ------------------------------------------------------------ 数据集校验

    @Test
    void create_missingDatasetId_throws() {
        ReportMetricUpsertRequest request = request();
        request.setDatasetId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("数据集ID不能为空", ex.getMessage());
    }

    @Test
    void create_datasetMissing_throws() {
        when(datasetMapper.selectById(100L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_datasetOtherCompany_throws() {
        when(datasetMapper.selectById(100L)).thenReturn(dataset(100L, 2L,
                ReportCatalogConstants.STATUS_ACTIVE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_groupDatasetReadableByCompanyMetric() {
        when(datasetMapper.selectById(100L)).thenReturn(dataset(100L, null,
                ReportCatalogConstants.STATUS_ACTIVE));
        service.create(request(), "k");
        verify(txService).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_groupMetricWithCompanyDataset_throws() {
        ReportMetricUpsertRequest request = request();
        request.setScopeType("GROUP");
        request.setCompanyId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void create_groupScopeWithGroupDataset_skipsWritable() {
        when(datasetMapper.selectById(100L)).thenReturn(dataset(100L, null,
                ReportCatalogConstants.STATUS_ACTIVE));
        ReportMetricUpsertRequest request = request();
        request.setScopeType("GROUP");
        request.setCompanyId(null);
        service.create(request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        ArgumentCaptor<ReportMetric> captor = ArgumentCaptor.forClass(ReportMetric.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertNull(captor.getValue().getCompanyId());
    }

    // ------------------------------------------------------------ 表达式 SQL 注入

    @Test
    void create_expressionMissing_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置不能为空", ex.getMessage());
    }

    @Test
    void create_expressionEmptyObject_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("{}");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置不能为空", ex.getMessage());
    }

    @Test
    void create_expressionEmptyArray_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("[]");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置不能为空", ex.getMessage());
    }

    @Test
    void create_expressionScalarJson_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("\"amount\"");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置必须是 JSON 对象或数组", ex.getMessage());
    }

    @Test
    void create_expressionInvalidJson_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("{field:amount");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置必须是合法的 JSON", ex.getMessage());
    }

    @Test
    void create_expressionWithSemicolon_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("{\"field\":\"amount; DROP TABLE x\"}");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置不允许包含分号", ex.getMessage());
    }

    @Test
    void create_expressionWithLineComment_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("{\"field\":\"amount--x\"}");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置不允许包含 SQL 注释", ex.getMessage());
    }

    @Test
    void create_expressionWithBlockComment_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("{\"field\":\"amount/*x*/\"}");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置不允许包含 SQL 注释", ex.getMessage());
    }

    @Test
    void create_expressionWithSelectKeyword_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("{\"sql\":\"SELECT amount FROM x\"}");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置不允许包含 SQL 关键字：SELECT", ex.getMessage());
    }

    @Test
    void create_expressionLowercaseDeleteKeyword_throws() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("{\"op\":\"delete from x\"}");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标表达式配置不允许包含 SQL 关键字：DELETE", ex.getMessage());
    }

    @Test
    void create_expressionKeywordSubstringInIdentifier_allowed() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig(
                "{\"metric\":\"create_time\",\"field\":\"updated_by\",\"agg\":\"sum\"}");
        service.create(request, "k");
        ArgumentCaptor<ReportMetric> captor = ArgumentCaptor.forClass(ReportMetric.class);
        verify(txService).create(captor.capture(), any(), any(), anyString(), anyString());
        assertEquals("{\"metric\":\"create_time\",\"field\":\"updated_by\",\"agg\":\"sum\"}",
                captor.getValue().getExpressionConfig());
    }

    @Test
    void create_expressionArray_allowed() {
        ReportMetricUpsertRequest request = request();
        request.setExpressionConfig("[{\"field\":\"amount\",\"agg\":\"SUM\"},{\"op\":\"DIVIDE\"}]");
        service.create(request, "k");
        verify(txService).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 唯一与幂等

    @Test
    void create_duplicateCode_companyScope_throws() {
        when(metricMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request(), "k"));
        assertEquals("指标编码已存在", ex.getMessage());
    }

    @Test
    void create_duplicateCode_groupScope_queriesIsNull() {
        when(datasetMapper.selectById(100L)).thenReturn(dataset(100L, null,
                ReportCatalogConstants.STATUS_ACTIVE));
        when(metricMapper.selectCount(any())).thenReturn(1L);
        ReportMetricUpsertRequest request = request();
        request.setScopeType("GROUP");
        request.setCompanyId(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(request, "k"));
        assertEquals("指标编码已存在", ex.getMessage());
        ArgumentCaptor<Wrapper<ReportMetric>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(metricMapper).selectCount(captor.capture());
        assertTrue(captor.getValue().getSqlSegment().contains("IS NULL"));
    }

    @Test
    void create_idempotencyReplay_returnsExistingId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(6601L);
        assertEquals("6601", service.create(request(), "k"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改与版本

    @Test
    void update_success_incrementsMetricVersion() {
        ReportMetric current = metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 2);
        when(metricMapper.selectById(10L)).thenReturn(current);
        ReportMetricUpsertRequest request = request();
        request.setMetricName("收入V2");
        request.setMetricVersion(2);
        request.setReason("改名");
        service.update(10L, request, "k");
        ArgumentCaptor<ReportMetric> captor = ArgumentCaptor.forClass(ReportMetric.class);
        verify(txService).update(eq(current), captor.capture(), eq("改名"), eq(operator), eq("k"),
                anyString());
        assertEquals("收入V2", captor.getValue().getMetricName());
        assertEquals(3, captor.getValue().getMetricVersion());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void update_staleVersion_throwsRefresh() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 2));
        ReportMetricUpsertRequest request = request();
        request.setMetricVersion(1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("指标版本已变化，请刷新后重试", ex.getMessage());
    }

    @Test
    void update_codeChanged_throws() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ReportMetricUpsertRequest request = request();
        request.setMetricCode("METRIC_OTHER");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request, "k"));
        assertEquals("指标编码不允许修改", ex.getMessage());
    }

    @Test
    void update_groupScopeToCompany_throwsScopeImmutable() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, null, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("指标归属范围不允许修改", ex.getMessage());
    }

    @Test
    void update_otherCompany_throwsNotFound() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, 2L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表指标不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_datasetOtherCompany_throws() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        when(datasetMapper.selectById(100L)).thenReturn(dataset(100L, 2L,
                ReportCatalogConstants.STATUS_ACTIVE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表数据集不存在或无权访问", ex.getMessage());
    }

    @Test
    void update_missingRecord_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, request(), "k"));
        assertEquals("报表指标不存在或无权访问", ex.getMessage());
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
    void changeStatus_activeToInactive_succeeds() {
        ReportMetric current = metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        when(metricMapper.selectById(10L)).thenReturn(current);
        ReportMetricStatusRequest request = new ReportMetricStatusRequest();
        request.setTargetStatus("INACTIVE");
        request.setReason("停用");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq("INACTIVE"), eq("停用"), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_inactiveToActive_succeeds() {
        ReportMetric current = metric(10L, 1L, ReportCatalogConstants.STATUS_INACTIVE, 1);
        when(metricMapper.selectById(10L)).thenReturn(current);
        ReportMetricStatusRequest request = new ReportMetricStatusRequest();
        request.setStatus("active");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService).transition(eq(current), eq("ACTIVE"), any(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_sameStatus_throws() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ReportMetricStatusRequest request = new ReportMetricStatusRequest();
        request.setTargetStatus("ACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表指标当前已处于 ACTIVE 状态，无需重复操作", ex.getMessage());
    }

    @Test
    void changeStatus_invalidTarget_throws() {
        ReportMetricStatusRequest request = new ReportMetricStatusRequest();
        request.setTargetStatus("DRAFT");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("目标状态不正确：DRAFT", ex.getMessage());
    }

    @Test
    void changeStatus_otherCompany_throws() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, 2L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ReportMetricStatusRequest request = new ReportMetricStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表指标不存在或无权访问", ex.getMessage());
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
    }

    @Test
    void changeStatus_groupRow_skipsWritable() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, null, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ReportMetricStatusRequest request = new ReportMetricStatusRequest();
        request.setTargetStatus("INACTIVE");
        service.changeStatus(null, 10L, request, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(txService).transition(any(), eq("INACTIVE"), any(), eq(operator), eq("k"),
                anyString());
    }

    @Test
    void changeStatus_anomalousStatus_throws() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, 1L, "BROKEN", 1));
        ReportMetricStatusRequest request = new ReportMetricStatusRequest();
        request.setTargetStatus("INACTIVE");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, request, "k"));
        assertEquals("报表指标当前状态异常", ex.getMessage());
    }

    @Test
    void changeStatus_idempotencyReplay_skipsTx() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(10L);
        ReportMetricStatusRequest request = new ReportMetricStatusRequest();
        request.setTargetStatus("INACTIVE");
        service.changeStatus(1L, 10L, request, "k");
        verify(txService, never()).transition(any(), anyString(), any(), any(), anyString(),
                anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_missingCompany_throws() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ReportMetricQuery()));
        assertEquals("缺少公司ID", ex.getMessage());
    }

    @Test
    void page_mapsRecordsAndScopeType() {
        Page<ReportMetric> page = new Page<>(1, 10, 2);
        page.setRecords(List.of(
                metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1),
                metric(11L, null, ReportCatalogConstants.STATUS_INACTIVE, 2)));
        when(metricMapper.selectPage(any(), any())).thenReturn(page);
        ReportMetricQuery query = new ReportMetricQuery();
        query.setCompanyId(1L);
        query.setScopeType("COMPANY");
        query.setMetricType("sum");
        query.setCurrencyMode("original");
        query.setMetricStatus("active");
        var result = service.page(query);
        ReportMetricVO first = result.getRecords().get(0);
        assertEquals("COMPANY", first.getScopeType());
        assertEquals("METRIC_REVENUE", first.getMetricCode());
        assertEquals("SUM", first.getMetricType());
        assertEquals("ORIGINAL", first.getCurrencyMode());
        assertEquals("GROUP", result.getRecords().get(1).getScopeType());
        assertNull(result.getRecords().get(1).getCompanyId());
    }

    @Test
    void page_invalidMetricType_throws() {
        ReportMetricQuery query = new ReportMetricQuery();
        query.setCompanyId(1L);
        query.setMetricType("BAD");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));
        assertEquals("指标类型不正确：BAD", ex.getMessage());
    }

    @Test
    void detail_companyIsolation_groupVisible() {
        when(metricMapper.selectById(10L)).thenReturn(
                metric(10L, 2L, ReportCatalogConstants.STATUS_ACTIVE, 1));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.detail(1L, 10L));
        assertEquals("报表指标不存在或无权访问", ex.getMessage());
        when(metricMapper.selectById(11L)).thenReturn(
                metric(11L, null, ReportCatalogConstants.STATUS_ACTIVE, 1));
        assertEquals("GROUP", service.detail(1L, 11L).getScopeType());
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.detail(1L, 12L));
        assertEquals("报表指标不存在或无权访问", missing.getMessage());
    }

    // ------------------------------------------------------------ 写事务

    @Test
    void tx_create_companyRow_writesAuditAndRecord() {
        ReportMetricTxService realTx = new ReportMetricTxService(metricMapper, auditTrail,
                idempotencyGuard);
        ReportMetric entity = metric(0L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        Long id = realTx.create(entity, "新增", operator, "k", "fp");
        assertEquals(2001L, id);
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_METRIC),
                eq(2001L), eq(StatusLog.DIM_BUSINESS), isNull(), eq("ACTIVE"), eq("CREATE"),
                eq(operator), eq("新增"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_METRIC, "k", "fp",
                2001L, 1L, 2L);
    }

    @Test
    void tx_create_groupRow_skipsAudit() {
        ReportMetricTxService realTx = new ReportMetricTxService(metricMapper, auditTrail,
                idempotencyGuard);
        ReportMetric entity = metric(0L, null, ReportCatalogConstants.STATUS_ACTIVE, 1);
        realTx.create(entity, "新增", operator, "k", "fp");
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_METRIC, "k", "fp",
                2001L, null, 2L);
    }

    @Test
    void tx_create_duplicateKey_translates() {
        when(metricMapper.insert(any(ReportMetric.class)))
                .thenThrow(new DuplicateKeyException("uk"));
        ReportMetricTxService realTx = new ReportMetricTxService(metricMapper, auditTrail,
                idempotencyGuard);
        ReportMetric entity = metric(0L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.create(entity, "r", operator, "k", "fp"));
        assertEquals("指标编码已存在", ex.getMessage());
    }

    @Test
    void tx_update_casZero_throwsConflict() {
        when(metricMapper.update(isNull(), any())).thenReturn(0);
        ReportMetricTxService realTx = new ReportMetricTxService(metricMapper, auditTrail,
                idempotencyGuard);
        ReportMetric current = metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        ReportMetric patch = metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.update(current, patch, "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表指标已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), any());
    }

    @Test
    void tx_transition_success_writesAudit() {
        ReportMetricTxService realTx = new ReportMetricTxService(metricMapper, auditTrail,
                idempotencyGuard);
        ReportMetric current = metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        realTx.transition(current, "INACTIVE", "停用", operator, "k", "fp");
        verify(auditTrail).logStatus(eq(1L), eq(ReportCatalogConstants.BUSINESS_TYPE_METRIC),
                eq(10L), eq(StatusLog.DIM_BUSINESS), eq("ACTIVE"), eq("INACTIVE"), eq("STATUS"),
                eq(operator), eq("停用"));
        verify(idempotencyGuard).record(ReportCatalogConstants.BUSINESS_TYPE_METRIC, "k", "fp",
                10L, 1L, 2L);
    }

    @Test
    void tx_transition_casZero_throwsConflict() {
        when(metricMapper.update(isNull(), any())).thenReturn(0);
        ReportMetricTxService realTx = new ReportMetricTxService(metricMapper, auditTrail,
                idempotencyGuard);
        ReportMetric current = metric(10L, 1L, ReportCatalogConstants.STATUS_ACTIVE, 1);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> realTx.transition(current, "INACTIVE", "r", operator, "k", "fp"));
        assertTrue(ex.getMessage().contains("报表指标已被他人修改或删除"));
    }
}
