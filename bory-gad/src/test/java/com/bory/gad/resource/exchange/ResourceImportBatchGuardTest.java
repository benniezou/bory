package com.bory.gad.resource.exchange;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceImportBatch;
import com.bory.gad.resource.exchange.domain.ResourceImportLine;
import com.bory.gad.resource.exchange.dto.ResourceImportBatchCreateRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportBatchQuery;
import com.bory.gad.resource.exchange.dto.ResourceImportCancelRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportLineRequest;
import com.bory.gad.resource.exchange.dto.ResourceImportLinesRequest;
import com.bory.gad.resource.exchange.mapper.ResourceImportBatchMapper;
import com.bory.gad.resource.exchange.mapper.ResourceImportLineMapper;
import com.bory.gad.resource.exchange.service.impl.ResourceImportBatchServiceImpl;
import com.bory.gad.resource.exchange.service.impl.ResourceImportBatchTxService;
import com.bory.gad.resource.exchange.vo.ResourceImportBatchDetailVO;
import com.bory.gad.resource.exchange.vo.ResourceImportBatchVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源导入批次守卫：分页/详情公司隔离、批次创建校验（类型/文件名/明细行号与幂等标识唯一/原始 JSON）、
 * 明细替换状态边界、预检字段标准化（形态默认/数量规则/分类启用/重复序列号）与就绪/错误判定、
 * 确认导入建档字段装配（资源主档/版本/状态历史/BATCH 批次扩展）与取消状态边界、幂等重放。
 */
class ResourceImportBatchGuardTest extends ResourceExchangeGuardTestBase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ResourceImportBatchTxService txService;

    private ResourceImportBatchMapper batchMapper;

    private ResourceImportLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private ResourceCategoryMapper categoryMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceImportBatchServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceImportBatchTxService.class);
        batchMapper = mock(ResourceImportBatchMapper.class);
        lineMapper = mock(ResourceImportLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        categoryMapper = mock(ResourceCategoryMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceImportBatchServiceImpl(txService, batchMapper, lineMapper, archiveMapper,
                categoryMapper, numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceImportBatch batch(long id, long companyId, String importType, String status) {
        ResourceImportBatch batch = new ResourceImportBatch();
        batch.setId(id);
        batch.setCompanyId(companyId);
        batch.setBatchNo("GAD-RIM-000001");
        batch.setImportType(importType);
        batch.setFileName("assets.xlsx");
        batch.setStatus(status);
        batch.setTotalRows(0);
        batch.setValidRows(0);
        batch.setErrorRows(0);
        batch.setSuccessRows(0);
        batch.setOperatorId(2L);
        batch.setCreatedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        return batch;
    }

    private ResourceImportLine line(long id, long batchId, int rowNo, String status, String rawData) {
        ResourceImportLine line = new ResourceImportLine();
        line.setId(id);
        line.setBatchId(batchId);
        line.setRowNo(rowNo);
        line.setIdempotencyKey("line-" + rowNo);
        line.setRawData(rawData);
        line.setStatus(status);
        return line;
    }

    private ResourceCategory category(long id, Long companyId, String scopeType, String status) {
        ResourceCategory category = new ResourceCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setScopeType(scopeType);
        category.setStatus(status);
        return category;
    }

    private ResourceCategory activeCategory() {
        return category(5L, 1L, ResourceCategoryConstants.SCOPE_COMPANY, ResourceCategoryConstants.STATUS_ACTIVE);
    }

    private static Map<String, Object> rawMap(String resourceName, Long categoryId, String managementMode,
                                              Object quantity, String serialNo) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (resourceName != null) {
            map.put("resourceName", resourceName);
        }
        if (categoryId != null) {
            map.put("categoryId", categoryId);
        }
        if (managementMode != null) {
            map.put("managementMode", managementMode);
        }
        if (quantity != null) {
            map.put("quantity", quantity);
        }
        if (serialNo != null) {
            map.put("serialNo", serialNo);
        }
        map.put("managerDeptId", 30L);
        map.put("acquisitionType", "PURCHASE");
        return map;
    }

    private static String raw(String resourceName, Long categoryId, String managementMode,
                              Object quantity, String serialNo) {
        return ResourceExchangeTestSupport.toJson(rawMap(resourceName, categoryId, managementMode, quantity, serialNo));
    }

    private static String normalized(String resourceName, String managementMode, Object quantity,
                                     Long managerDeptId, String unitCode, String serialNo) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("resourceName", resourceName);
        map.put("categoryId", 5L);
        map.put("managementMode", managementMode);
        map.put("quantity", quantity);
        map.put("acquisitionType", "PURCHASE");
        map.put("managerDeptId", managerDeptId);
        if (unitCode != null) {
            map.put("unitCode", unitCode);
        }
        if (serialNo != null) {
            map.put("serialNo", serialNo);
        }
        return ResourceExchangeTestSupport.toJson(map);
    }

    private ResourceImportLineRequest lineRequest(int rowNo, String key, String rawData) {
        ResourceImportLineRequest request = new ResourceImportLineRequest();
        request.setRowNo(rowNo);
        request.setIdempotencyKey(key);
        request.setRawData(rawData);
        return request;
    }

    private ResourceImportBatchCreateRequest createRequest() {
        ResourceImportBatchCreateRequest request = new ResourceImportBatchCreateRequest();
        request.setCompanyId(1L);
        request.setImportType("batch");
        request.setFileName(" assets.xlsx ");
        request.setFileRelationId(88L);
        request.setFileHash("abc");
        request.setLines(List.of(lineRequest(1, "line-1", raw("笔记本电脑", 5L, null, 2, "SN-001"))));
        return request;
    }

    private ResourceImportLinesRequest linesRequest(List<ResourceImportLineRequest> lines) {
        ResourceImportLinesRequest request = new ResourceImportLinesRequest();
        request.setLines(lines);
        return request;
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ResourceImportBatchQuery()));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(batchMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceImportBatchQuery query = new ResourceImportBatchQuery();
        query.setCompanyId(1L);
        query.setImportType("batch");
        query.setStatus("uploaded");
        query.setKeyword(" GAD-RIM ");
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        batch.setFileRelationId(88L);
        batch.setPrecheckAt(LocalDateTime.of(2026, 12, 17, 11, 0));
        Page<ResourceImportBatch> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(batch));
        when(batchMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceImportBatchVO vo = result.getRecords().get(0);
        assertEquals("100", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RIM-000001", vo.getBatchNo());
        assertEquals("BATCH", vo.getImportType());
        assertEquals("assets.xlsx", vo.getFileName());
        assertEquals("88", vo.getFileRelationId());
        assertEquals("UPLOADED", vo.getStatus());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-12-17 10:00:00", vo.getCreatedAt());
        assertEquals("2026-12-17 11:00:00", vo.getPrecheckAt());
        assertEquals(0, vo.getTotalRows());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceImportBatchQuery query = new ResourceImportBatchQuery();
        query.setCompanyId(1L);
        when(batchMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(null, 100L));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void detail_rejectsMissingBatch() {
        when(batchMapper.selectById(100L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 100L));

        assertTrue(ex.getMessage().contains("导入批次不存在或无权访问"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(batchMapper.selectById(100L)).thenReturn(
                batch(100L, 2L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 100L));

        assertTrue(ex.getMessage().contains("导入批次不存在或无权访问"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void detail_includesLines() {
        when(batchMapper.selectById(100L)).thenReturn(
                batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_READY));
        ResourceImportLine line = line(200L, 100L, 1, ExchangeConstants.LINE_STATUS_VALID,
                raw("笔记本电脑", 5L, "BATCH", 2, "SN-001"));
        line.setNormalizedData("{}");
        line.setValidationResult("{\"valid\":true}");
        line.setDuplicateResourceId(900L);
        line.setCreatedResourceId(500L);
        line.setImportedAt(LocalDateTime.of(2026, 12, 17, 12, 0));
        line.setCreatedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        ResourceImportBatchDetailVO detail = service.detail(1L, 100L);

        assertEquals("100", detail.getId());
        assertNotNull(detail.getLines());
        assertEquals(1, detail.getLines().size());
        var lineVO = detail.getLines().get(0);
        assertEquals("200", lineVO.getId());
        assertEquals("100", lineVO.getBatchId());
        assertEquals(1, lineVO.getRowNo());
        assertEquals("line-1", lineVO.getIdempotencyKey());
        assertEquals("{}", lineVO.getNormalizedData());
        assertEquals("{\"valid\":true}", lineVO.getValidationResult());
        assertEquals("900", lineVO.getDuplicateResourceId());
        assertEquals("500", lineVO.getCreatedResourceId());
        assertEquals("VALID", lineVO.getStatus());
        assertEquals("2026-12-17 12:00:00", lineVO.getImportedAt());
        assertEquals("2026-12-17 10:00:00", lineVO.getCreatedAt());
    }

    // ------------------------------------------------------------ 创建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsInvalidImportType() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setImportType("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("导入类型不正确：BAD"));
    }

    @Test
    void create_rejectsBlankFileName() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setFileName("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("原始文件名不能为空"));
    }

    @Test
    void create_rejectsTooLongFileName() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setFileName("a".repeat(256));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("原始文件名超长，最多 255 字符"));
    }

    @Test
    void create_rejectsInvalidFileRelationId() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setFileRelationId(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("文件附件关系ID格式不正确"));
    }

    @Test
    void create_rejectsLineWithoutRowNo() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setLines(List.of(lineRequest(0, "line-1", "{}")));
        request.getLines().get(0).setRowNo(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("Excel行号不能为空"));
    }

    @Test
    void create_rejectsLineWithNonPositiveRowNo() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setLines(List.of(lineRequest(0, "line-1", "{}")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("Excel行号必须大于 0"));
    }

    @Test
    void create_rejectsDuplicateRowNo() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setLines(List.of(lineRequest(1, "line-1", "{}"), lineRequest(1, "line-2", "{}")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("导入明细行号重复：1"));
    }

    @Test
    void create_rejectsDuplicateLineKey() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setLines(List.of(lineRequest(1, "same", "{}"), lineRequest(2, "same", "{}")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("导入明细幂等标识重复：same"));
    }

    @Test
    void create_rejectsBlankLineKey() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setLines(List.of(lineRequest(1, "  ", "{}")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("明细幂等标识不能为空"));
    }

    @Test
    void create_rejectsBlankRawData() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setLines(List.of(lineRequest(1, "line-1", "  ")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("原始导入数据不能为空"));
    }

    @Test
    void create_rejectsInvalidRawDataJson() {
        ResourceImportBatchCreateRequest request = createRequest();
        request.setLines(List.of(lineRequest(1, "line-1", "{bad")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("原始导入数据必须是合法的 JSON"));
    }

    @Test
    void create_rejectsInvalidNormalizedDataJson() {
        ResourceImportBatchCreateRequest request = createRequest();
        ResourceImportLineRequest line = lineRequest(1, "line-1", "{}");
        line.setNormalizedData("[broken");
        request.setLines(List.of(line));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("标准化数据必须是合法的 JSON"));
    }

    @Test
    void create_rejectsInvalidValidationResultJson() {
        ResourceImportBatchCreateRequest request = createRequest();
        ResourceImportLineRequest line = lineRequest(1, "line-1", "{}");
        line.setValidationResult("not-json");
        request.setLines(List.of(line));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("校验结果必须是合法的 JSON"));
    }

    @Test
    void create_createsBatchWithLines() {
        ResourceImportBatchCreateRequest request = createRequest();
        when(numberGenerator.next(eq(ExchangeConstants.NUMBER_IMPORT), any())).thenReturn("GAD-RIM-000001");
        when(txService.create(any(ResourceImportBatch.class), anyList(), eq(operator), eq("k"), anyString()))
                .thenReturn(100L);

        String result = service.create(request, "k");

        assertEquals("100", result);
        ArgumentCaptor<ResourceImportBatch> batchCaptor = ArgumentCaptor.forClass(ResourceImportBatch.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceImportLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(batchCaptor.capture(), linesCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceImportBatch batch = batchCaptor.getValue();
        assertEquals(1L, batch.getCompanyId());
        assertEquals("GAD-RIM-000001", batch.getBatchNo());
        assertEquals("BATCH", batch.getImportType());
        assertEquals("assets.xlsx", batch.getFileName());
        assertEquals(88L, batch.getFileRelationId());
        assertEquals("abc", batch.getFileHash());
        assertEquals(ExchangeConstants.IMPORT_STATUS_UPLOADED, batch.getStatus());
        assertEquals(2L, batch.getOperatorId());
        List<ResourceImportLine> lines = linesCaptor.getValue();
        assertEquals(1, lines.size());
        ResourceImportLine line = lines.get(0);
        assertEquals(1, line.getRowNo());
        assertEquals("line-1", line.getIdempotencyKey());
        assertEquals(request.getLines().get(0).getRawData(), line.getRawData());
        assertEquals(ExchangeConstants.LINE_STATUS_PENDING, line.getStatus());
        assertNull(line.getDuplicateResourceId());
        assertNull(line.getCreatedResourceId());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(777L);

        String result = service.create(createRequest(), "k");

        assertEquals("777", result);
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), anyList(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsBlankGeneratedBatchNo() {
        when(numberGenerator.next(eq(ExchangeConstants.NUMBER_IMPORT), any())).thenReturn("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("导入批次号生成失败"));
        verify(txService, never()).create(any(), anyList(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 明细替换

    @Test
    void replaceLines_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replaceLines(1L, 100L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void replaceLines_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replaceLines(null, 100L, linesRequest(List.of()), "k"));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void replaceLines_rejectsNonEditableStatus() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_READY);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLinesRequest request = linesRequest(List.of(lineRequest(1, "line-1", "{}")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replaceLines(1L, 100L, request, "k"));

        assertTrue(ex.getMessage().contains("仅上传或预检异常状态的导入批次允许维护明细，当前状态：READY"));
        verify(txService, never()).replaceLines(any(), anyList(), any(), anyString(), anyString());
    }

    @Test
    void replaceLines_replacesLinesWhenEditable() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_ERROR);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLinesRequest request = linesRequest(List.of(lineRequest(2, "line-2", "{\"a\":1}")));

        service.replaceLines(1L, 100L, request, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceImportLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).replaceLines(eq(batch), linesCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(1, linesCaptor.getValue().size());
        ResourceImportLine line = linesCaptor.getValue().get(0);
        assertEquals(2, line.getRowNo());
        assertEquals("line-2", line.getIdempotencyKey());
        assertEquals("{\"a\":1}", line.getRawData());
        assertEquals(ExchangeConstants.LINE_STATUS_PENDING, line.getStatus());
        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
    }

    @Test
    void replaceLines_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(100L);

        service.replaceLines(1L, 100L, linesRequest(List.of()), "k");

        verify(batchMapper, never()).selectById(any());
        verify(txService, never()).replaceLines(any(), anyList(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 预检

    @Test
    void precheck_rejectsInvalidStatus() {
        when(batchMapper.selectById(100L)).thenReturn(
                batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_READY));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.precheck(1L, 100L, "k"));

        assertTrue(ex.getMessage().contains("仅上传或预检异常状态的导入批次允许预检，当前状态：READY"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void precheck_marksValidLinesReady() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line1 = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                raw("笔记本电脑", 5L, "BATCH", 2, null));
        ResourceImportLine line2 = line(202L, 100L, 2, ExchangeConstants.LINE_STATUS_PENDING,
                raw("投影仪", 5L, "INDIVIDUAL", 5, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line1, line2));
        when(categoryMapper.selectById(5L)).thenReturn(activeCategory());

        service.precheck(1L, 100L, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceImportLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).precheck(eq(batch), linesCaptor.capture(), eq(2), eq(0),
                eq(ExchangeConstants.IMPORT_STATUS_READY), eq(operator), eq("k"), anyString());
        for (ResourceImportLine line : linesCaptor.getValue()) {
            assertEquals(ExchangeConstants.LINE_STATUS_VALID, line.getStatus());
            assertNull(line.getErrorMessage());
            assertNull(line.getDuplicateResourceId());
            assertNotNull(line.getNormalizedData());
            assertEquals("{\"valid\":true}", line.getValidationResult());
        }
        JsonNode node = MAPPER.readTree(line1.getNormalizedData());
        assertEquals("笔记本电脑", node.get("resourceName").asText());
        assertEquals("BATCH", node.get("managementMode").asText());
        assertEquals("2", node.get("quantity").asText());
        assertEquals("PURCHASE", node.get("acquisitionType").asText());
        assertEquals(5L, node.get("categoryId").longValue());
        assertEquals(30L, node.get("managerDeptId").longValue());
        JsonNode node2 = MAPPER.readTree(line2.getNormalizedData());
        assertEquals("INDIVIDUAL", node2.get("managementMode").asText());
        assertEquals("1", node2.get("quantity").asText());
    }

    @Test
    void precheck_marksInvalidLineAndError() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                "{\"categoryId\":5,\"managerDeptId\":30}");
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        service.precheck(1L, 100L, "k");

        verify(txService).precheck(eq(batch), anyList(), eq(0), eq(1),
                eq(ExchangeConstants.IMPORT_STATUS_ERROR), eq(operator), eq("k"), anyString());
        assertEquals(ExchangeConstants.LINE_STATUS_INVALID, line.getStatus());
        assertTrue(line.getErrorMessage().contains("资源名称不能为空"));
        assertNull(line.getNormalizedData());
        assertNull(line.getDuplicateResourceId());
        assertTrue(line.getValidationResult().contains("\"valid\":false"));
        assertTrue(line.getValidationResult().contains("资源名称不能为空"));
    }

    @Test
    void precheck_rejectsMissingCategoryId() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                "{\"resourceName\":\"笔记本\",\"managerDeptId\":30}");
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_INVALID, line.getStatus());
        assertTrue(line.getErrorMessage().contains("资源分类ID不能为空"));
        verify(categoryMapper, never()).selectById(any());
    }

    @Test
    void precheck_rejectsMissingManagerDeptId() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                "{\"resourceName\":\"笔记本\",\"categoryId\":5}");
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_INVALID, line.getStatus());
        assertTrue(line.getErrorMessage().contains("管理责任部门ID不能为空"));
    }

    @Test
    void precheck_marksInvalidWhenRawDataNotJsonObject() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING, "[]");
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_INVALID, line.getStatus());
        assertTrue(line.getErrorMessage().contains("导入数据必须是合法的 JSON 对象"));
    }

    @Test
    void precheck_defaultsModeFromBatchAndForcesIndividualQuantity() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                raw("工牌", 5L, null, 5, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(activeCategory());

        service.precheck(1L, 100L, "k");

        verify(txService).precheck(eq(batch), anyList(), eq(1), eq(0),
                eq(ExchangeConstants.IMPORT_STATUS_READY), eq(operator), eq("k"), anyString());
        assertEquals(ExchangeConstants.LINE_STATUS_VALID, line.getStatus());
        JsonNode node = MAPPER.readTree(line.getNormalizedData());
        assertEquals("INDIVIDUAL", node.get("managementMode").asText());
        assertEquals("1", node.get("quantity").asText());
    }

    @Test
    void precheck_sharedDefaultsQuantityOneAndAcquisitionTypeOther() {
        ResourceImportBatch batch = batch(100L, 1L, "SHARED", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        Map<String, Object> rawMap = new LinkedHashMap<>();
        rawMap.put("resourceName", "公用打印机");
        rawMap.put("categoryId", 5L);
        rawMap.put("managerDeptId", 30L);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                ResourceExchangeTestSupport.toJson(rawMap));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(activeCategory());

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_VALID, line.getStatus());
        JsonNode node = MAPPER.readTree(line.getNormalizedData());
        assertEquals("SHARED", node.get("managementMode").asText());
        assertEquals("1", node.get("quantity").asText());
        assertEquals(ResourceArchiveConstants.DEFAULT_ACQUISITION_TYPE, node.get("acquisitionType").asText());
    }

    @Test
    void precheck_batchModeRequiresQuantity() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                raw("打印纸", 5L, null, null, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(activeCategory());

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_INVALID, line.getStatus());
        assertTrue(line.getErrorMessage().contains("批量资源数量不能为空"));
        verify(txService).precheck(eq(batch), anyList(), eq(0), eq(1),
                eq(ExchangeConstants.IMPORT_STATUS_ERROR), eq(operator), eq("k"), anyString());
    }

    @Test
    void precheck_rejectsInvalidAcquisitionType() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        Map<String, Object> rawMap = rawMap("工牌", 5L, "INDIVIDUAL", 1, null);
        rawMap.put("acquisitionType", "BAD");
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                ResourceExchangeTestSupport.toJson(rawMap));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(activeCategory());

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_INVALID, line.getStatus());
        assertTrue(line.getErrorMessage().contains("取得方式不正确：BAD"));
    }

    @Test
    void precheck_rejectsInactiveCategory() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                raw("工牌", 5L, "INDIVIDUAL", 1, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(
                category(5L, 1L, ResourceCategoryConstants.SCOPE_COMPANY, ResourceCategoryConstants.STATUS_DRAFT));

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_INVALID, line.getStatus());
        assertTrue(line.getErrorMessage().contains("资源分类未启用"));
    }

    @Test
    void precheck_rejectsCategoryOfOtherCompany() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                raw("工牌", 5L, "INDIVIDUAL", 1, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(
                category(5L, 2L, ResourceCategoryConstants.SCOPE_COMPANY, ResourceCategoryConstants.STATUS_ACTIVE));

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_INVALID, line.getStatus());
        assertTrue(line.getErrorMessage().contains("资源分类不存在或无权访问"));
    }

    @Test
    void precheck_acceptsGroupScopeCategoryFromOtherCompany() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                raw("工牌", 5L, "INDIVIDUAL", 1, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(
                category(5L, 2L, ResourceCategoryConstants.SCOPE_GROUP, ResourceCategoryConstants.STATUS_ACTIVE));

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_VALID, line.getStatus());
    }

    @Test
    void precheck_marksDuplicateByExistingArchive() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                raw("笔记本", 5L, "INDIVIDUAL", 1, "SN-DUP"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(activeCategory());
        ResourceArchive existing = new ResourceArchive();
        existing.setId(900L);
        existing.setCompanyId(1L);
        when(archiveMapper.selectList(any())).thenReturn(List.of(existing));

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_DUPLICATE, line.getStatus());
        assertEquals(900L, line.getDuplicateResourceId());
        assertEquals("重复资源", line.getErrorMessage());
        assertNull(line.getNormalizedData());
        assertTrue(line.getValidationResult().contains("重复资源"));
        verify(txService).precheck(eq(batch), anyList(), eq(0), eq(1),
                eq(ExchangeConstants.IMPORT_STATUS_ERROR), eq(operator), eq("k"), anyString());
    }

    @Test
    void precheck_marksDuplicateWithinBatch() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line1 = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING,
                raw("笔记本A", 5L, "INDIVIDUAL", 1, "SN-SAME"));
        ResourceImportLine line2 = line(202L, 100L, 2, ExchangeConstants.LINE_STATUS_PENDING,
                raw("笔记本B", 5L, "INDIVIDUAL", 1, "SN-SAME"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line1, line2));
        when(categoryMapper.selectById(5L)).thenReturn(activeCategory());
        when(archiveMapper.selectList(any())).thenReturn(List.of());

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_VALID, line1.getStatus());
        assertEquals(ExchangeConstants.LINE_STATUS_DUPLICATE, line2.getStatus());
        assertNull(line2.getDuplicateResourceId());
        assertEquals("重复资源", line2.getErrorMessage());
        verify(txService).precheck(eq(batch), anyList(), eq(1), eq(1),
                eq(ExchangeConstants.IMPORT_STATUS_ERROR), eq(operator), eq("k"), anyString());
    }

    @Test
    void precheck_prefersNormalizedDataOverRaw() {
        ResourceImportBatch batch = batch(100L, 1L, "INDIVIDUAL", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_PENDING, "not-json");
        line.setNormalizedData(normalized("已标准化笔记本", "INDIVIDUAL", 1, 30L, null, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));
        when(categoryMapper.selectById(5L)).thenReturn(activeCategory());

        service.precheck(1L, 100L, "k");

        assertEquals(ExchangeConstants.LINE_STATUS_VALID, line.getStatus());
        JsonNode node = MAPPER.readTree(line.getNormalizedData());
        assertEquals("已标准化笔记本", node.get("resourceName").asText());
    }

    @Test
    void precheck_emptyLinesMarksError() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        when(lineMapper.selectList(any())).thenReturn(List.of());

        service.precheck(1L, 100L, "k");

        verify(txService).precheck(eq(batch), anyList(), eq(0), eq(0),
                eq(ExchangeConstants.IMPORT_STATUS_ERROR), eq(operator), eq("k"), anyString());
    }

    @Test
    void precheck_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(100L);

        service.precheck(1L, 100L, "k");

        verify(batchMapper, never()).selectById(any());
        verify(txService, never()).precheck(any(), anyList(), anyInt(), anyInt(), anyString(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 确认导入

    @Test
    void confirm_rejectsNonReadyStatus() {
        when(batchMapper.selectById(100L)).thenReturn(
                batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_UPLOADED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 100L, "k"));

        assertTrue(ex.getMessage().contains("仅预检就绪状态的导入批次允许确认导入，当前状态：UPLOADED"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void confirm_rejectsWhenNoValidLines() {
        when(batchMapper.selectById(100L)).thenReturn(
                batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_READY));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_INVALID, "{}")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 100L, "k"));

        assertTrue(ex.getMessage().contains("导入批次没有有效明细"));
        verify(txService, never()).confirm(any(), anyList(), any(), anyString(), anyString());
    }

    @Test
    void confirm_createsResourcesVersionsHistoriesAndBatchExtension() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_READY);
        batch.setValidRows(2);
        batch.setErrorRows(0);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportLine line1 = line(201L, 100L, 1, ExchangeConstants.LINE_STATUS_VALID, "{}");
        line1.setNormalizedData(normalized("笔记本电脑", "BATCH", "3", 30L, "台", "SN-001"));
        ResourceImportLine line2 = line(202L, 100L, 2, ExchangeConstants.LINE_STATUS_VALID, "{}");
        line2.setNormalizedData(normalized("投影仪", "INDIVIDUAL", "1", 31L, null, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line1, line2));
        when(numberGenerator.next(eq(ExchangeConstants.NUMBER_RESOURCE), any()))
                .thenReturn("GAD-RS-000001", "GAD-RS-000002");

        service.confirm(1L, 100L, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceImportBatchTxService.ConfirmItem>> itemsCaptor =
                ArgumentCaptor.forClass(List.class);
        verify(txService).confirm(eq(batch), itemsCaptor.capture(), eq(operator), eq("k"), anyString());
        List<ResourceImportBatchTxService.ConfirmItem> items = itemsCaptor.getValue();
        assertEquals(2, items.size());

        ResourceImportBatchTxService.ConfirmItem first = items.get(0);
        assertEquals(201L, first.getLine().getId());
        ResourceArchive resource = first.getResource();
        assertEquals("GAD-RS-000001", resource.getResourceCode());
        assertEquals(1L, resource.getCompanyId());
        assertEquals(5L, resource.getCategoryId());
        assertEquals("笔记本电脑", resource.getResourceName());
        assertEquals("BATCH", resource.getManagementMode());
        assertEquals(0, resource.getQuantity().compareTo(new BigDecimal("3")));
        assertEquals("台", resource.getUnitCode());
        assertEquals("PURCHASE", resource.getAcquisitionType());
        assertEquals(30L, resource.getManagerDeptId());
        assertEquals("SN-001", resource.getSerialNo());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, resource.getStatus());
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED, resource.getOwnershipStatus());
        assertEquals(1, resource.getVersionNo());
        assertEquals(2L, resource.getCreatedBy());
        assertEquals(2L, resource.getUpdatedBy());
        assertNotNull(resource.getCreatedAt());
        assertNotNull(resource.getUpdatedAt());
        ResourceVersion version = first.getVersion();
        assertEquals(1, version.getVersionNo());
        assertNull(version.getBeforeSnapshot());
        assertEquals(ResourceArchiveConstants.CHANGE_TYPE_CREATE, version.getChangeType());
        assertEquals("导入建档", version.getChangeReason());
        assertNotNull(version.getAfterSnapshot());
        assertTrue(version.getAfterSnapshot().contains("GAD-RS-000001"));
        assertEquals(2L, version.getSubmitterId());
        assertNotNull(version.getSubmittedAt());
        assertNotNull(version.getEffectiveAt());
        ResourceStatusHistory history = first.getStatusHistory();
        assertNull(history.getBeforeStatus());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, history.getAfterStatus());
        assertEquals("导入建档", history.getChangeReason());
        assertEquals("IMPORT", history.getSourceType());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
        ResourceBatch resourceBatch = first.getResourceBatch();
        assertNotNull(resourceBatch);
        assertEquals("GAD-RS-000001-B001", resourceBatch.getBatchNo());
        assertEquals(0, resourceBatch.getTotalQty().compareTo(new BigDecimal("3")));
        assertEquals(0, resourceBatch.getAvailableQty().compareTo(new BigDecimal("3")));
        assertEquals(0, resourceBatch.getAssignedQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, resourceBatch.getBorrowedQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, resourceBatch.getMaintenanceQty().compareTo(BigDecimal.ZERO));
        assertEquals(0, resourceBatch.getScrappedQty().compareTo(BigDecimal.ZERO));
        assertEquals("台", resourceBatch.getUnitCode());
        assertEquals(0L, resourceBatch.getVersionNo());

        ResourceImportBatchTxService.ConfirmItem second = items.get(1);
        assertEquals(202L, second.getLine().getId());
        assertEquals("GAD-RS-000002", second.getResource().getResourceCode());
        assertEquals("投影仪", second.getResource().getResourceName());
        assertEquals("INDIVIDUAL", second.getResource().getManagementMode());
        assertEquals(31L, second.getResource().getManagerDeptId());
        assertNull(second.getResourceBatch());
    }

    @Test
    void confirm_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(100L);

        service.confirm(1L, 100L, "k");

        verify(batchMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).confirm(any(), anyList(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 取消

    @Test
    void cancel_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(null, 100L, null, "k"));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void cancel_rejectsCompletedStatus() {
        when(batchMapper.selectById(100L)).thenReturn(
                batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_COMPLETED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 100L, null, "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消导入批次：COMPLETED"));
        verify(txService, never()).cancel(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsCancelledStatus() {
        when(batchMapper.selectById(100L)).thenReturn(
                batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_CANCELLED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 100L, null, "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消导入批次：CANCELLED"));
    }

    @Test
    void cancel_allowsCancellableStatusWithReason() {
        ResourceImportBatch batch = batch(100L, 1L, "BATCH", ExchangeConstants.IMPORT_STATUS_READY);
        when(batchMapper.selectById(100L)).thenReturn(batch);
        ResourceImportCancelRequest request = new ResourceImportCancelRequest();
        request.setReason(" 重复上传 ");

        service.cancel(1L, 100L, request, "k");

        verify(txService).cancel(eq(batch), eq("重复上传"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(100L);

        service.cancel(1L, 100L, null, "k");

        verify(batchMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsTooLongReason() {
        ResourceImportCancelRequest request = new ResourceImportCancelRequest();
        request.setReason("r".repeat(1001));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 100L, request, "k"));

        assertTrue(ex.getMessage().contains("取消原因超长，最多 1000 字符"));
    }
}
