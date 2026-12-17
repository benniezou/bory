package com.bory.gad.resource.archive;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceAttributeValue;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceLocationHistory;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.domain.ResourceSource;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.archive.dto.ResourceArchiveQuery;
import com.bory.gad.resource.archive.dto.ResourceArchiveUpsertRequest;
import com.bory.gad.resource.archive.dto.ResourceAttributeValueRequest;
import com.bory.gad.resource.archive.dto.ResourceLocationChangeRequest;
import com.bory.gad.resource.archive.dto.ResourceOwnershipChangeRequest;
import com.bory.gad.resource.archive.dto.ResourceSourceRequest;
import com.bory.gad.resource.archive.dto.ResourceStatusChangeRequest;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.archive.mapper.ResourceAttributeValueMapper;
import com.bory.gad.resource.archive.mapper.ResourceBatchMapper;
import com.bory.gad.resource.archive.mapper.ResourceLocationHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceOwnershipMapper;
import com.bory.gad.resource.archive.mapper.ResourceSourceMapper;
import com.bory.gad.resource.archive.mapper.ResourceStatusHistoryMapper;
import com.bory.gad.resource.archive.mapper.ResourceVersionMapper;
import com.bory.gad.resource.archive.service.impl.ResourceArchiveServiceImpl;
import com.bory.gad.resource.archive.service.impl.ResourceArchiveTxService;
import com.bory.gad.resource.archive.vo.ResourceArchiveDetailVO;
import com.bory.gad.resource.archive.vo.ResourceArchiveVO;
import com.bory.gad.resource.archive.vo.ResourceLocationHistoryVO;
import com.bory.gad.resource.archive.vo.ResourceOwnershipVO;
import com.bory.gad.resource.archive.vo.ResourceSourceVO;
import com.bory.gad.resource.archive.vo.ResourceStatusHistoryVO;
import com.bory.gad.resource.archive.vo.ResourceVersionVO;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源档案编排守卫：建档不占编码/确认发号/BATCH 初始批次、草稿独占修改、
 * 状态流转矩阵、地点/归属变更版本与历史、公司隔离、查询装配与幂等重放。
 */
class ResourceArchiveGuardTest extends ResourceArchiveGuardTestBase {

    private static final String BIZ = ResourceArchiveConstants.BIZ_ARCHIVE;

    private ResourceArchiveTxService txService;

    private ResourceArchiveMapper archiveMapper;

    private ResourceBatchMapper batchMapper;

    private ResourceAttributeValueMapper attributeValueMapper;

    private ResourceVersionMapper versionMapper;

    private ResourceStatusHistoryMapper statusHistoryMapper;

    private ResourceSourceMapper sourceMapper;

    private ResourceLocationHistoryMapper locationHistoryMapper;

    private ResourceOwnershipMapper ownershipMapper;

    private ResourceCategoryMapper categoryMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceArchiveServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceArchiveTxService.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        batchMapper = mock(ResourceBatchMapper.class);
        attributeValueMapper = mock(ResourceAttributeValueMapper.class);
        versionMapper = mock(ResourceVersionMapper.class);
        statusHistoryMapper = mock(ResourceStatusHistoryMapper.class);
        sourceMapper = mock(ResourceSourceMapper.class);
        locationHistoryMapper = mock(ResourceLocationHistoryMapper.class);
        ownershipMapper = mock(ResourceOwnershipMapper.class);
        categoryMapper = mock(ResourceCategoryMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceArchiveServiceImpl(txService, archiveMapper, batchMapper,
                attributeValueMapper, versionMapper, statusHistoryMapper, sourceMapper,
                locationHistoryMapper, ownershipMapper, categoryMapper, numberGenerator,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceCategory category(long id, Long companyId, String status, String modesJson) {
        ResourceCategory category = new ResourceCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("办公设备");
        category.setManagementModes(modesJson);
        category.setStatus(status);
        category.setVersionNo(1);
        return category;
    }

    private void stubActiveCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 1L,
                ResourceCategoryConstants.STATUS_ACTIVE, "[\"INDIVIDUAL\",\"BATCH\",\"SHARED\"]"));
    }

    private ResourceArchiveUpsertRequest createRequest() {
        ResourceArchiveUpsertRequest request = new ResourceArchiveUpsertRequest();
        request.setCompanyId(1L);
        request.setCategoryId(5L);
        request.setResourceName("投影仪");
        request.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        request.setManagerDeptId(9L);
        return request;
    }

    private ResourceArchive resource(long id, long companyId, String status, String mode, int versionNo) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setCategoryId(5L);
        resource.setResourceCode(ResourceArchiveConstants.STATUS_DRAFT.equals(status) ? null : "GAD-RS-000001");
        resource.setResourceName("投影仪");
        resource.setManagementMode(mode);
        resource.setBrand("爱普生");
        resource.setQuantity(BigDecimal.ONE);
        resource.setUnitCode("台");
        resource.setStatus(status);
        resource.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED);
        resource.setManagerDeptId(9L);
        resource.setVersionNo(versionNo);
        return resource;
    }

    private ResourceAttributeValueRequest attrRequest(String code, String type) {
        ResourceAttributeValueRequest request = new ResourceAttributeValueRequest();
        request.setFieldCode(code);
        request.setFieldType(type);
        request.setValueText("值");
        return request;
    }

    private ResourceSourceRequest sourceRequest(String type) {
        ResourceSourceRequest request = new ResourceSourceRequest();
        request.setSourceType(type);
        request.setOriginalQty(BigDecimal.ONE);
        request.setAcquisitionPrice(new BigDecimal("10.50"));
        return request;
    }

    private ResourceStatusChangeRequest statusRequest(String target, String reason) {
        ResourceStatusChangeRequest request = new ResourceStatusChangeRequest();
        request.setTargetStatus(target);
        request.setChangeReason(reason);
        return request;
    }

    private ResourceLocationChangeRequest locationRequest(String role, Long afterId, String reason) {
        ResourceLocationChangeRequest request = new ResourceLocationChangeRequest();
        request.setLocationRole(role);
        request.setAfterLocationId(afterId);
        request.setChangeReason(reason);
        return request;
    }

    private ResourceOwnershipChangeRequest ownershipRequest() {
        ResourceOwnershipChangeRequest request = new ResourceOwnershipChangeRequest();
        request.setChangeReason("调整归属");
        return request;
    }

    private ResourceArchive currentAvailable(long id) {
        ResourceArchive current = resource(id, 1L, ResourceArchiveConstants.STATUS_AVAILABLE,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        current.setCurrentLocationId(30L);
        current.setCurrentUseLocationId(31L);
        return current;
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingCompanyId() {
        ResourceArchiveQuery query = new ResourceArchiveQuery();

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(archiveMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceArchiveQuery query = new ResourceArchiveQuery();
        query.setCompanyId(1L);
        query.setCategoryId(5L);
        query.setManagementMode("batch");
        query.setStatus("available");
        query.setOwnershipStatus("unassigned");
        query.setKeyword(" 投影 ");
        Page<ResourceArchive> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(currentAvailable(10L)));
        when(archiveMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceArchiveVO vo = result.getRecords().get(0);
        assertEquals("10", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("5", vo.getCategoryId());
        assertEquals("GAD-RS-000001", vo.getResourceCode());
        assertEquals("投影仪", vo.getResourceName());
        assertEquals("1", vo.getQuantity());
        assertEquals("AVAILABLE", vo.getStatus());
        assertEquals("30", vo.getCurrentLocationId());
        assertEquals("9", vo.getManagerDeptId());
        assertEquals(1, vo.getVersionNo());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceArchiveQuery query = new ResourceArchiveQuery();
        query.setCompanyId(1L);
        query.setPageNum(0L);
        query.setPageSize(500L);
        when(archiveMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(null, 10L));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void detail_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 10L));

        assertTrue(ex.getMessage().contains("资源档案不存在或无权访问"));
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 2L,
                ResourceArchiveConstants.STATUS_AVAILABLE, ResourceArchiveConstants.MODE_INDIVIDUAL, 1));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 10L));

        assertTrue(ex.getMessage().contains("资源档案不存在或无权访问"));
    }

    @Test
    void detail_assemblesAttributesSourcesAndOwnerships() {
        ResourceArchive current = currentAvailable(10L);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        ResourceAttributeValue attribute = new ResourceAttributeValue();
        attribute.setId(101L);
        attribute.setResourceId(10L);
        attribute.setFieldCode("color");
        attribute.setFieldType("TEXT");
        attribute.setValueText("白");
        attribute.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        when(attributeValueMapper.selectList(any())).thenReturn(List.of(attribute));

        ResourceSource source = new ResourceSource();
        source.setId(201L);
        source.setCompanyId(1L);
        source.setResourceId(10L);
        source.setSourceType(ResourceArchiveConstants.SOURCE_PURCHASE);
        source.setSourceDocumentNo("PO-001");
        source.setOriginalQty(new BigDecimal("2"));
        source.setAcquisitionPrice(new BigDecimal("10.50"));
        when(sourceMapper.selectList(any())).thenReturn(List.of(source));

        ResourceOwnership ownership = new ResourceOwnership();
        ownership.setId(301L);
        ownership.setCompanyId(1L);
        ownership.setResourceId(10L);
        ownership.setRelationType(ResourceArchiveConstants.RELATION_MANAGEMENT);
        ownership.setOwnerType(ResourceArchiveConstants.OWNER_DEPARTMENT);
        ownership.setDeptId(3L);
        ownership.setIsCurrent(1);
        when(ownershipMapper.selectList(any())).thenReturn(List.of(ownership));

        ResourceArchiveDetailVO detail = service.detail(1L, 10L);

        assertEquals("10", detail.getId());
        assertEquals(1, detail.getAttributeValues().size());
        assertEquals("color", detail.getAttributeValues().get(0).getFieldCode());
        assertEquals("白", detail.getAttributeValues().get(0).getValueText());
        assertEquals("2026-01-02 03:04:05", detail.getAttributeValues().get(0).getUpdatedAt());
        assertEquals(1, detail.getSources().size());
        assertEquals("PO-001", detail.getSources().get(0).getSourceDocumentNo());
        assertEquals("10.50", detail.getSources().get(0).getAcquisitionPrice());
        assertEquals(1, detail.getOwnerships().size());
        assertEquals("DEPARTMENT", detail.getOwnerships().get(0).getOwnerType());
        assertEquals("3", detail.getOwnerships().get(0).getDeptId());
    }

    // ------------------------------------------------------------ 建档

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsManualResourceCode() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setResourceCode("GAD-RS-999999");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("资源编码仅在建档确认时生成"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsMissingCategoryId() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setCategoryId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("资源分类ID不能为空"));
    }

    @Test
    void create_rejectsBlankResourceName() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setResourceName("   ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("资源名称不能为空"));
    }

    @Test
    void create_rejectsInvalidManagementMode() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setManagementMode("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("管理形态不正确：BAD"));
    }

    @Test
    void create_forcesIndividualQuantityToOne() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setQuantity(new BigDecimal("5"));
        stubActiveCategory();
        when(txService.create(any(), any(), any(), any(), anyString(), anyString())).thenReturn(100L);

        String id = service.create(request, "k");

        assertEquals("100", id);
        ArgumentCaptor<ResourceArchive> captor = ArgumentCaptor.forClass(ResourceArchive.class);
        verify(txService).create(captor.capture(), any(), any(), eq(operator), eq("k"), anyString());
        assertEquals(BigDecimal.ONE, captor.getValue().getQuantity());
    }

    @Test
    void create_rejectsBatchWithoutQuantity() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setManagementMode(ResourceArchiveConstants.MODE_BATCH);
        request.setQuantity(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("批量资源数量不能为空"));
    }

    @Test
    void create_rejectsBatchNonPositiveQuantity() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setManagementMode(ResourceArchiveConstants.MODE_BATCH);
        request.setQuantity(BigDecimal.ZERO);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("资源数量必须大于 0"));
    }

    @Test
    void create_defaultsSharedQuantityToOne() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setManagementMode(ResourceArchiveConstants.MODE_SHARED);
        request.setQuantity(null);
        stubActiveCategory();
        when(txService.create(any(), any(), any(), any(), anyString(), anyString())).thenReturn(100L);

        service.create(request, "k");

        ArgumentCaptor<ResourceArchive> captor = ArgumentCaptor.forClass(ResourceArchive.class);
        verify(txService).create(captor.capture(), any(), any(), eq(operator), eq("k"), anyString());
        assertEquals(BigDecimal.ONE, captor.getValue().getQuantity());
    }

    @Test
    void create_rejectsMissingCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源分类不存在或无权访问"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsCategoryOfOtherCompany() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 2L,
                ResourceCategoryConstants.STATUS_ACTIVE, "[\"INDIVIDUAL\"]"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源分类不存在或无权访问"));
    }

    @Test
    void create_rejectsDisabledCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 1L,
                ResourceCategoryConstants.STATUS_DISABLED, "[\"INDIVIDUAL\"]"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源分类未启用，不允许建档"));
    }

    @Test
    void create_rejectsModeDisallowedByCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 1L,
                ResourceCategoryConstants.STATUS_ACTIVE, "[\"BATCH\",\"SHARED\"]"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("所选管理形态不在分类允许范围内：INDIVIDUAL"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_allowsUnparseableCategoryModes() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 1L,
                ResourceCategoryConstants.STATUS_ACTIVE, "NOT-JSON"));
        when(txService.create(any(), any(), any(), any(), anyString(), anyString())).thenReturn(101L);

        String id = service.create(createRequest(), "k");

        assertEquals("101", id);
    }

    @Test
    void create_persistsDraftWithoutResourceCode() {
        stubActiveCategory();
        when(txService.create(any(), any(), any(), any(), anyString(), anyString())).thenReturn(100L);

        String id = service.create(createRequest(), "k");

        assertEquals("100", id);
        verify(numberGenerator, never()).next(anyString(), any());
        ArgumentCaptor<ResourceArchive> resourceCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        verify(txService).create(resourceCaptor.capture(), any(), any(), eq(operator), eq("k"), anyString());
        ResourceArchive saved = resourceCaptor.getValue();
        assertNull(saved.getResourceCode());
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(ResourceArchiveConstants.STATUS_DRAFT, saved.getStatus());
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED, saved.getOwnershipStatus());
        assertEquals(1, saved.getVersionNo());
        assertEquals(ResourceArchiveConstants.DEFAULT_ACQUISITION_TYPE, saved.getAcquisitionType());
        assertEquals("投影仪", saved.getResourceName());
        assertEquals(9L, saved.getManagerDeptId());
    }

    @Test
    void create_rejectsDuplicateAttributeFieldCode() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setAttributeValues(List.of(attrRequest("color", "TEXT"), attrRequest("color", "TEXT")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("动态属性编码重复：color"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsInvalidBooleanAttribute() {
        ResourceArchiveUpsertRequest request = createRequest();
        ResourceAttributeValueRequest attribute = attrRequest("portable", "BOOLEAN");
        attribute.setValueBoolean(2);
        request.setAttributeValues(List.of(attribute));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("布尔属性值只能为 0 或 1"));
    }

    @Test
    void create_rejectsInvalidSourceType() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setSources(List.of(sourceRequest("BAD")));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("来源类型不正确：BAD"));
    }

    @Test
    void create_rejectsInvalidSourceSnapshotJson() {
        ResourceArchiveUpsertRequest request = createRequest();
        ResourceSourceRequest source = sourceRequest(ResourceArchiveConstants.SOURCE_PURCHASE);
        source.setSourceSnapshot("{not-json");
        request.setSources(List.of(source));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("来源快照必须是合法的 JSON"));
    }

    @Test
    void create_rejectsNegativeAcquisitionPrice() {
        ResourceArchiveUpsertRequest request = createRequest();
        ResourceSourceRequest source = sourceRequest(ResourceArchiveConstants.SOURCE_PURCHASE);
        source.setAcquisitionPrice(new BigDecimal("-0.01"));
        request.setSources(List.of(source));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("取得单价不能为负数"));
    }

    @Test
    void create_rejectsWarrantyRangeReversed() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setWarrantyStart(LocalDate.of(2026, 5, 1));
        request.setWarrantyEnd(LocalDate.of(2026, 4, 30));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("保修开始日期不能晚于保修结束日期"));
    }

    @Test
    void create_rejectsNonPositiveUsefulLife() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setUsefulLifeMonths(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("预计使用期限必须大于 0"));
    }

    @Test
    void create_normalizesAttributesAndSources() {
        ResourceArchiveUpsertRequest request = createRequest();
        ResourceAttributeValueRequest attribute = attrRequest("color", "TEXT");
        attribute.setValueJson("{\"k\":1}");
        request.setAttributeValues(List.of(attribute));
        request.setSources(List.of(sourceRequest("purchase")));
        stubActiveCategory();
        when(txService.create(any(), any(), any(), any(), anyString(), anyString())).thenReturn(100L);

        service.create(request, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAttributeValue>> attrCaptor = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceSource>> sourceCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(any(ResourceArchive.class), attrCaptor.capture(), sourceCaptor.capture(),
                eq(operator), eq("k"), anyString());
        assertEquals(1, attrCaptor.getValue().size());
        assertEquals("color", attrCaptor.getValue().get(0).getFieldCode());
        assertEquals("{\"k\":1}", attrCaptor.getValue().get(0).getValueJson());
        assertEquals(1, sourceCaptor.getValue().size());
        assertEquals(ResourceArchiveConstants.SOURCE_PURCHASE, sourceCaptor.getValue().get(0).getSourceType());
        assertEquals(1L, sourceCaptor.getValue().get(0).getCompanyId());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(77L);

        String id = service.create(createRequest(), "k");

        assertEquals("77", id);
        verify(categoryMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsManualResourceCode() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setId(10L);
        request.setResourceCode("GAD-RS-1");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("资源编码仅在建档确认时生成"));
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void update_rejectsMissingResource() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setId(10L);
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("资源档案不存在或无权访问"));
    }

    @Test
    void update_rejectsNonDraftResource() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setId(10L);
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 1L,
                ResourceArchiveConstants.STATUS_AVAILABLE, ResourceArchiveConstants.MODE_INDIVIDUAL, 1));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的资源档案允许修改，当前状态：AVAILABLE"));
        verify(txService, never()).updateDraft(any(), any(), any(), eq(true), any(), anyString(), anyString());
    }

    @Test
    void update_replacesAttributesWhenProvided() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setId(10L);
        request.setResourceName("新投影仪");
        request.setAttributeValues(List.of(attrRequest("color", "TEXT")));
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        stubActiveCategory();

        service.update(request, "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceAttributeValue>> attrCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).updateDraft(eq(current), patchCaptor.capture(), attrCaptor.capture(),
                eq(true), eq(operator), eq("k"), anyString());
        assertEquals(10L, patchCaptor.getValue().getId());
        assertEquals("新投影仪", patchCaptor.getValue().getResourceName());
        assertEquals(2L, patchCaptor.getValue().getUpdatedBy());
        assertEquals(1, attrCaptor.getValue().size());
    }

    @Test
    void update_keepsAttributesWhenListIsNull() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setId(10L);
        request.setAttributeValues(null);
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        stubActiveCategory();

        service.update(request, "k");

        verify(txService).updateDraft(eq(current), any(ResourceArchive.class), isNull(),
                eq(false), eq(operator), eq("k"), anyString());
    }

    @Test
    void update_replaysIdempotentResult() {
        ResourceArchiveUpsertRequest request = createRequest();
        request.setId(10L);
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(10L);

        service.update(request, "k");

        verify(archiveMapper, never()).selectById(any());
        verify(txService, never()).updateDraft(any(), any(), any(), eq(false), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 建档确认

    @Test
    void confirm_rejectsNonDraftResource() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 10L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的资源档案允许建档确认，当前状态：AVAILABLE"));
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void confirm_rejectsFailedCodeGeneration() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null)).thenReturn("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.confirm(1L, 10L, "k"));

        assertTrue(ex.getMessage().contains("资源编码生成失败"));
        verify(txService, never()).confirm(any(), anyString(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void confirm_generatesCodeAndWritesCreateVersionAndStatusHistory() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null)).thenReturn("GAD-RS-000001");
        ResourceAttributeValue attribute = new ResourceAttributeValue();
        attribute.setFieldCode("color");
        attribute.setFieldType("TEXT");
        attribute.setValueText("白");
        when(attributeValueMapper.selectList(any())).thenReturn(List.of(attribute));

        service.confirm(1L, 10L, "k");

        ArgumentCaptor<ResourceVersion> versionCaptor = ArgumentCaptor.forClass(ResourceVersion.class);
        ArgumentCaptor<ResourceStatusHistory> historyCaptor = ArgumentCaptor.forClass(ResourceStatusHistory.class);
        verify(txService).confirm(eq(current), eq("GAD-RS-000001"), isNull(), versionCaptor.capture(),
                historyCaptor.capture(), eq(operator), eq("k"), anyString());
        verify(batchMapper, never()).selectCount(any());
        ResourceVersion version = versionCaptor.getValue();
        assertEquals(1, version.getVersionNo());
        assertNull(version.getBeforeSnapshot());
        assertTrue(version.getAfterSnapshot().contains("\"resourceCode\":\"GAD-RS-000001\""));
        assertTrue(version.getAfterSnapshot().contains("\"status\":\"AVAILABLE\""));
        assertTrue(version.getAfterSnapshot().contains("\"attributeValues\":["));
        assertTrue(version.getAfterSnapshot().contains("\"fieldCode\":\"color\""));
        assertEquals(ResourceArchiveConstants.CHANGE_TYPE_CREATE, version.getChangeType());
        assertEquals(ResourceArchiveConstants.DEFAULT_CONFIRM_REASON, version.getChangeReason());
        assertEquals(2L, version.getSubmitterId());
        assertNotNull(version.getSubmittedAt());
        ResourceStatusHistory history = historyCaptor.getValue();
        assertEquals(ResourceArchiveConstants.STATUS_DRAFT, history.getBeforeStatus());
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, history.getAfterStatus());
        assertEquals(ResourceArchiveConstants.SOURCE_TYPE_CONFIRM, history.getSourceType());
        assertEquals(ResourceArchiveConstants.DEFAULT_CONFIRM_REASON, history.getChangeReason());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
    }

    @Test
    void confirm_batchModeCreatesInitialBatchWhenAbsent() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_BATCH, 1);
        current.setQuantity(new BigDecimal("10"));
        current.setUnitCode("台");
        when(archiveMapper.selectById(10L)).thenReturn(current);
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null)).thenReturn("GAD-RS-000002");
        when(batchMapper.selectCount(any())).thenReturn(0L);

        service.confirm(1L, 10L, "k");

        ArgumentCaptor<ResourceBatch> batchCaptor = ArgumentCaptor.forClass(ResourceBatch.class);
        verify(txService).confirm(eq(current), eq("GAD-RS-000002"), batchCaptor.capture(),
                any(ResourceVersion.class), any(ResourceStatusHistory.class), eq(operator), eq("k"), anyString());
        ResourceBatch batch = batchCaptor.getValue();
        assertNotNull(batch);
        assertEquals("GAD-RS-000002-B001", batch.getBatchNo());
        assertEquals(0, new BigDecimal("10").compareTo(batch.getTotalQty()));
        assertEquals(0, new BigDecimal("10").compareTo(batch.getAvailableQty()));
        assertEquals(0, BigDecimal.ZERO.compareTo(batch.getAssignedQty()));
        assertEquals(0, BigDecimal.ZERO.compareTo(batch.getBorrowedQty()));
        assertEquals(0, BigDecimal.ZERO.compareTo(batch.getMaintenanceQty()));
        assertEquals(0, BigDecimal.ZERO.compareTo(batch.getScrappedQty()));
        assertEquals("台", batch.getUnitCode());
        assertEquals(0L, batch.getVersionNo());
    }

    @Test
    void confirm_batchModeSkipsBatchWhenExisting() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_BATCH, 1);
        current.setQuantity(new BigDecimal("10"));
        when(archiveMapper.selectById(10L)).thenReturn(current);
        when(numberGenerator.next(ResourceArchiveConstants.NUMBER_RESOURCE, null)).thenReturn("GAD-RS-000003");
        when(batchMapper.selectCount(any())).thenReturn(1L);

        service.confirm(1L, 10L, "k");

        verify(txService).confirm(eq(current), eq("GAD-RS-000003"), isNull(),
                any(ResourceVersion.class), any(ResourceStatusHistory.class), eq(operator), eq("k"), anyString());
        verify(batchMapper, never()).insert(any(ResourceBatch.class));
    }

    @Test
    void confirm_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(10L);

        service.confirm(1L, 10L, "k");

        verify(archiveMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    // ------------------------------------------------------------ 状态变更

    @Test
    void changeStatus_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void changeStatus_rejectsMissingTargetStatus() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest(null, "保养"), "k"));
        assertTrue(ex.getMessage().contains("目标状态不能为空"));
    }

    @Test
    void changeStatus_rejectsInvalidTargetStatus() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("FOO", "保养"), "k"));
        assertTrue(ex.getMessage().contains("目标状态不正确：FOO"));
    }

    @Test
    void changeStatus_rejectsBlankReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("MAINTENANCE", "  "), "k"));
        assertTrue(ex.getMessage().contains("变更原因不能为空"));
    }

    @Test
    void changeStatus_rejectsDraftSource() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("MAINTENANCE", "保养"), "k"));

        assertTrue(ex.getMessage().contains("草稿状态资源档案请使用建档确认"));
    }

    @Test
    void changeStatus_rejectsTerminalSource() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_SCRAPPED,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("AVAILABLE", "恢复"), "k"));

        assertTrue(ex.getMessage().contains("资源档案已处于终态 SCRAPPED，不允许变更状态"));
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("AVAILABLE", "重复"), "k"));

        assertTrue(ex.getMessage().contains("资源档案状态不能从 AVAILABLE 变更为 AVAILABLE"));
    }

    @Test
    void changeStatus_rejectsManualInUseTarget() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("IN_USE", "手工占用"), "k"));

        assertTrue(ex.getMessage().contains("目标状态 IN_USE 由分配/借用业务驱动，不允许手工变更"));
    }

    @Test
    void changeStatus_rejectsManualBorrowedTarget() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("BORROWED", "手工借出"), "k"));

        assertTrue(ex.getMessage().contains("目标状态 BORROWED 由分配/借用业务驱动，不允许手工变更"));
    }

    @Test
    void changeStatus_rejectsIllegalTransition() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_PENDING_ASSIGNMENT,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("MAINTENANCE", "保养"), "k"));

        assertTrue(ex.getMessage().contains("资源档案状态不允许从 PENDING_ASSIGNMENT 变更为 MAINTENANCE"));
    }

    @Test
    void changeStatus_rejectsOtherCompanyResource() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 2L,
                ResourceArchiveConstants.STATUS_AVAILABLE, ResourceArchiveConstants.MODE_INDIVIDUAL, 1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, statusRequest("MAINTENANCE", "保养"), "k"));

        assertTrue(ex.getMessage().contains("资源档案不存在或无权访问"));
    }

    @Test
    void changeStatus_succeedsAndBumpsVersion() {
        ResourceArchive current = currentAvailable(10L);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        service.changeStatus(1L, 10L, statusRequest("maintenance", "设备保养"), "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        ArgumentCaptor<ResourceVersion> versionCaptor = ArgumentCaptor.forClass(ResourceVersion.class);
        ArgumentCaptor<ResourceStatusHistory> historyCaptor = ArgumentCaptor.forClass(ResourceStatusHistory.class);
        verify(txService).transition(eq(current), patchCaptor.capture(), versionCaptor.capture(),
                historyCaptor.capture(), eq(ResourceArchiveConstants.ACTION_STATUS), eq(operator),
                eq("k"), anyString());
        ResourceArchive patch = patchCaptor.getValue();
        assertEquals(10L, patch.getId());
        assertEquals(ResourceArchiveConstants.STATUS_MAINTENANCE, patch.getStatus());
        assertEquals(2, patch.getVersionNo());
        assertEquals(2L, patch.getUpdatedBy());
        ResourceVersion version = versionCaptor.getValue();
        assertEquals(2, version.getVersionNo());
        assertTrue(version.getBeforeSnapshot().contains("\"status\":\"AVAILABLE\""));
        assertTrue(version.getAfterSnapshot().contains("\"status\":\"MAINTENANCE\""));
        assertEquals(ResourceArchiveConstants.CHANGE_TYPE_UPDATE, version.getChangeType());
        assertEquals("设备保养", version.getChangeReason());
        assertEquals(2L, version.getSubmitterId());
        ResourceStatusHistory history = historyCaptor.getValue();
        assertEquals(ResourceArchiveConstants.STATUS_AVAILABLE, history.getBeforeStatus());
        assertEquals(ResourceArchiveConstants.STATUS_MAINTENANCE, history.getAfterStatus());
        assertEquals(ResourceArchiveConstants.SOURCE_TYPE_STATUS, history.getSourceType());
        assertEquals("设备保养", history.getChangeReason());
        assertEquals(2L, history.getOperatorId());
    }

    @Test
    void changeStatus_allowsAvailableToScrapped() {
        ResourceArchive current = currentAvailable(10L);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        service.changeStatus(1L, 10L, statusRequest("SCRAPPED", "报废处理"), "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        verify(txService).transition(eq(current), patchCaptor.capture(), any(ResourceVersion.class),
                any(ResourceStatusHistory.class), eq(ResourceArchiveConstants.ACTION_STATUS),
                eq(operator), eq("k"), anyString());
        assertEquals(ResourceArchiveConstants.STATUS_SCRAPPED, patchCaptor.getValue().getStatus());
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(10L);

        service.changeStatus(1L, 10L, statusRequest("MAINTENANCE", "设备保养"), "k");

        verify(archiveMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), any(), any(), any(), anyString(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 地点变更

    @Test
    void changeLocation_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeLocation(1L, 10L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void changeLocation_rejectsInvalidRole() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeLocation(1L, 10L, locationRequest("BAD", 40L, "搬迁"), "k"));
        assertTrue(ex.getMessage().contains("地点角色不正确：BAD"));
    }

    @Test
    void changeLocation_rejectsMissingAfterLocationId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeLocation(1L, 10L, locationRequest("STORAGE", null, "搬迁"), "k"));
        assertTrue(ex.getMessage().contains("新地点ID不能为空"));
    }

    @Test
    void changeLocation_rejectsBlankReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeLocation(1L, 10L, locationRequest("STORAGE", 40L, "   "), "k"));
        assertTrue(ex.getMessage().contains("变更原因不能为空"));
    }

    @Test
    void changeLocation_rejectsDraftResource() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeLocation(1L, 10L, locationRequest("STORAGE", 40L, "搬迁"), "k"));

        assertTrue(ex.getMessage().contains("草稿状态资源档案不允许变更地点"));
    }

    @Test
    void changeLocation_rejectsTerminalResource() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_CLOSED,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeLocation(1L, 10L, locationRequest("STORAGE", 40L, "搬迁"), "k"));

        assertTrue(ex.getMessage().contains("资源档案已处于终态 CLOSED，不允许变更地点"));
    }

    @Test
    void changeLocation_rejectsSameStorageLocation() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeLocation(1L, 10L, locationRequest("STORAGE", 30L, "原地"), "k"));

        assertTrue(ex.getMessage().contains("新地点与当前地点相同，无需变更"));
    }

    @Test
    void changeLocation_updatesStorageLocation() {
        ResourceArchive current = currentAvailable(10L);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        service.changeLocation(1L, 10L, locationRequest("STORAGE", 40L, "搬库"), "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        ArgumentCaptor<ResourceLocationHistory> historyCaptor = ArgumentCaptor.forClass(ResourceLocationHistory.class);
        ArgumentCaptor<ResourceVersion> versionCaptor = ArgumentCaptor.forClass(ResourceVersion.class);
        verify(txService).changeLocation(eq(current), patchCaptor.capture(), historyCaptor.capture(),
                versionCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceArchive patch = patchCaptor.getValue();
        assertEquals(10L, patch.getId());
        assertEquals(40L, patch.getCurrentLocationId());
        assertNull(patch.getCurrentUseLocationId());
        assertEquals(2, patch.getVersionNo());
        ResourceLocationHistory history = historyCaptor.getValue();
        assertEquals(ResourceArchiveConstants.LOCATION_ROLE_STORAGE, history.getLocationRole());
        assertEquals(30L, history.getBeforeLocationId());
        assertEquals(40L, history.getAfterLocationId());
        assertEquals("搬库", history.getChangeReason());
        assertEquals(2L, history.getOperatorId());
        assertNull(history.getConfirmerId());
        assertNull(history.getConfirmedAt());
        assertNotNull(history.getEffectiveAt());
        ResourceVersion version = versionCaptor.getValue();
        assertEquals(2, version.getVersionNo());
        assertTrue(version.getBeforeSnapshot().contains("\"currentLocationId\":30"));
        assertTrue(version.getAfterSnapshot().contains("\"currentLocationId\":40"));
    }

    @Test
    void changeLocation_updatesUsageLocation() {
        ResourceArchive current = currentAvailable(10L);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        service.changeLocation(1L, 10L, locationRequest("USAGE", 41L, "换会议室"), "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        ArgumentCaptor<ResourceLocationHistory> historyCaptor = ArgumentCaptor.forClass(ResourceLocationHistory.class);
        verify(txService).changeLocation(eq(current), patchCaptor.capture(), historyCaptor.capture(),
                any(ResourceVersion.class), eq(operator), eq("k"), anyString());
        assertEquals(41L, patchCaptor.getValue().getCurrentUseLocationId());
        assertNull(patchCaptor.getValue().getCurrentLocationId());
        assertEquals(31L, historyCaptor.getValue().getBeforeLocationId());
        assertEquals(41L, historyCaptor.getValue().getAfterLocationId());
    }

    @Test
    void changeLocation_responsibilityRecordsHistoryOnly() {
        ResourceArchive current = currentAvailable(10L);
        when(archiveMapper.selectById(10L)).thenReturn(current);

        service.changeLocation(1L, 10L, locationRequest("RESPONSIBILITY", 50L, "责任人区域"), "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        ArgumentCaptor<ResourceLocationHistory> historyCaptor = ArgumentCaptor.forClass(ResourceLocationHistory.class);
        verify(txService).changeLocation(eq(current), patchCaptor.capture(), historyCaptor.capture(),
                any(ResourceVersion.class), eq(operator), eq("k"), anyString());
        assertNull(patchCaptor.getValue().getCurrentLocationId());
        assertNull(patchCaptor.getValue().getCurrentUseLocationId());
        assertEquals(2, patchCaptor.getValue().getVersionNo());
        assertNull(historyCaptor.getValue().getBeforeLocationId());
        assertEquals(50L, historyCaptor.getValue().getAfterLocationId());
        assertEquals(ResourceArchiveConstants.LOCATION_ROLE_RESPONSIBILITY,
                historyCaptor.getValue().getLocationRole());
    }

    @Test
    void changeLocation_recordsConfirmerAndEffectiveAt() {
        ResourceArchive current = currentAvailable(10L);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        ResourceLocationChangeRequest request = locationRequest("STORAGE", 40L, "搬库");
        request.setConfirmerId(9L);
        LocalDateTime effectiveAt = LocalDateTime.of(2026, 2, 3, 4, 5);
        request.setEffectiveAt(effectiveAt);

        service.changeLocation(1L, 10L, request, "k");

        ArgumentCaptor<ResourceLocationHistory> historyCaptor = ArgumentCaptor.forClass(ResourceLocationHistory.class);
        verify(txService).changeLocation(eq(current), any(ResourceArchive.class), historyCaptor.capture(),
                any(ResourceVersion.class), eq(operator), eq("k"), anyString());
        assertEquals(9L, historyCaptor.getValue().getConfirmerId());
        assertNotNull(historyCaptor.getValue().getConfirmedAt());
        assertEquals(effectiveAt, historyCaptor.getValue().getEffectiveAt());
    }

    @Test
    void changeLocation_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(10L);

        service.changeLocation(1L, 10L, locationRequest("STORAGE", 40L, "搬库"), "k");

        verify(archiveMapper, never()).selectById(any());
        verify(txService, never()).changeLocation(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 归属变更

    @Test
    void changeOwnership_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void changeOwnership_rejectsBlankReason() {
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setChangeReason("   ");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("变更原因不能为空"));
    }

    @Test
    void changeOwnership_rejectsInvalidRelationType() {
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setRelationType("BAD");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("归属关系类型不正确：BAD"));
    }

    @Test
    void changeOwnership_rejectsInvalidOwnerType() {
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setOwnerType("BAD");
        request.setDeptId(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("归属对象类型不正确：BAD"));
    }

    @Test
    void changeOwnership_rejectsUnassignedTypeWithOwnerFields() {
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setOwnerType(ResourceArchiveConstants.OWNER_UNASSIGNED);
        request.setDeptId(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("归属对象类型为 UNASSIGNED 时不允许指定归属对象"));
    }

    @Test
    void changeOwnership_rejectsDepartmentWithoutDeptId() {
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setOwnerType(ResourceArchiveConstants.OWNER_DEPARTMENT);
        request.setEmployeeId(5L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("部门归属必须指定部门ID"));
    }

    @Test
    void changeOwnership_rejectsPersonWithoutEmployeeId() {
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setOwnerType(ResourceArchiveConstants.OWNER_PERSON);
        request.setDeptId(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("个人归属必须指定员工ID"));
    }

    @Test
    void changeOwnership_rejectsPublicAreaWithoutLocationId() {
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setOwnerType(ResourceArchiveConstants.OWNER_PUBLIC_AREA);
        request.setDeptId(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("公共区域归属必须指定区域地点ID"));
    }

    @Test
    void changeOwnership_rejectsCompanyWithoutOwnerId() {
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setOwnerType(ResourceArchiveConstants.OWNER_COMPANY);
        request.setDeptId(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("公司归属必须指定归属对象ID"));
    }

    @Test
    void changeOwnership_rejectsDraftResource() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_DRAFT,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setDeptId(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("草稿状态资源档案不允许变更归属"));
    }

    @Test
    void changeOwnership_rejectsTerminalResource() {
        ResourceArchive current = resource(10L, 1L, ResourceArchiveConstants.STATUS_CLOSED,
                ResourceArchiveConstants.MODE_INDIVIDUAL, 1);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setDeptId(3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeOwnership(1L, 10L, request, "k"));

        assertTrue(ex.getMessage().contains("资源档案已处于终态 CLOSED，不允许变更归属"));
    }

    @Test
    void changeOwnership_mapsDepartmentAndDefaultsRelationType() {
        ResourceArchive current = currentAvailable(10L);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setDeptId(3L);

        service.changeOwnership(1L, 10L, request, "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        ArgumentCaptor<ResourceOwnership> ownershipCaptor = ArgumentCaptor.forClass(ResourceOwnership.class);
        ArgumentCaptor<ResourceVersion> versionCaptor = ArgumentCaptor.forClass(ResourceVersion.class);
        verify(txService).changeOwnership(eq(current), patchCaptor.capture(), ownershipCaptor.capture(),
                versionCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceArchive patch = patchCaptor.getValue();
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_DEPARTMENT, patch.getOwnershipStatus());
        assertEquals(2, patch.getVersionNo());
        ResourceOwnership ownership = ownershipCaptor.getValue();
        assertEquals(ResourceArchiveConstants.RELATION_MANAGEMENT, ownership.getRelationType());
        assertEquals(ResourceArchiveConstants.OWNER_DEPARTMENT, ownership.getOwnerType());
        assertEquals(3L, ownership.getDeptId());
        assertNull(ownership.getEmployeeId());
        assertEquals(1, ownership.getIsCurrent());
        assertEquals(2L, ownership.getConfirmedBy());
        assertNotNull(ownership.getConfirmedAt());
        assertNotNull(ownership.getValidFrom());
        ResourceVersion version = versionCaptor.getValue();
        assertTrue(version.getBeforeSnapshot().contains("\"ownershipStatus\":\"UNASSIGNED\""));
        assertTrue(version.getAfterSnapshot().contains("\"ownershipStatus\":\"DEPARTMENT\""));
    }

    @Test
    void changeOwnership_mapsPersonToPersonStatus() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setEmployeeId(5L);
        request.setRelationType("usage");

        service.changeOwnership(1L, 10L, request, "k");

        ArgumentCaptor<ResourceOwnership> ownershipCaptor = ArgumentCaptor.forClass(ResourceOwnership.class);
        verify(txService).changeOwnership(any(ResourceArchive.class), any(ResourceArchive.class),
                ownershipCaptor.capture(), any(ResourceVersion.class), eq(operator), eq("k"), anyString());
        assertEquals(ResourceArchiveConstants.OWNER_PERSON, ownershipCaptor.getValue().getOwnerType());
        assertEquals(5L, ownershipCaptor.getValue().getEmployeeId());
        assertEquals(ResourceArchiveConstants.RELATION_USAGE, ownershipCaptor.getValue().getRelationType());
    }

    @Test
    void changeOwnership_mapsPublicAreaToPublicAreaStatus() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setLocationId(7L);

        service.changeOwnership(1L, 10L, request, "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        ArgumentCaptor<ResourceOwnership> ownershipCaptor = ArgumentCaptor.forClass(ResourceOwnership.class);
        verify(txService).changeOwnership(any(ResourceArchive.class), patchCaptor.capture(),
                ownershipCaptor.capture(), any(ResourceVersion.class), eq(operator), eq("k"), anyString());
        assertEquals(ResourceArchiveConstants.OWNER_PUBLIC_AREA, ownershipCaptor.getValue().getOwnerType());
        assertEquals(7L, ownershipCaptor.getValue().getLocationId());
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_PUBLIC_AREA,
                patchCaptor.getValue().getOwnershipStatus());
    }

    @Test
    void changeOwnership_mapsCompanyToAssignedStatus() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setOwnerType("company");
        request.setOwnerId(8L);
        request.setSourceType("purchase");
        request.setSourceId(66L);

        service.changeOwnership(1L, 10L, request, "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        ArgumentCaptor<ResourceOwnership> ownershipCaptor = ArgumentCaptor.forClass(ResourceOwnership.class);
        verify(txService).changeOwnership(any(ResourceArchive.class), patchCaptor.capture(),
                ownershipCaptor.capture(), any(ResourceVersion.class), eq(operator), eq("k"), anyString());
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_ASSIGNED, patchCaptor.getValue().getOwnershipStatus());
        assertEquals(ResourceArchiveConstants.OWNER_COMPANY, ownershipCaptor.getValue().getOwnerType());
        assertEquals(8L, ownershipCaptor.getValue().getOwnerId());
        assertEquals("PURCHASE", ownershipCaptor.getValue().getSourceType());
        assertEquals(66L, ownershipCaptor.getValue().getSourceId());
    }

    @Test
    void changeOwnership_clearsToUnassignedWhenNoOwnerFields() {
        ResourceArchive current = currentAvailable(10L);
        current.setOwnershipStatus(ResourceArchiveConstants.OWNERSHIP_STATUS_DEPARTMENT);
        when(archiveMapper.selectById(10L)).thenReturn(current);
        ResourceOwnershipChangeRequest request = ownershipRequest();

        service.changeOwnership(1L, 10L, request, "k");

        ArgumentCaptor<ResourceArchive> patchCaptor = ArgumentCaptor.forClass(ResourceArchive.class);
        ArgumentCaptor<ResourceOwnership> ownershipCaptor = ArgumentCaptor.forClass(ResourceOwnership.class);
        verify(txService).changeOwnership(any(ResourceArchive.class), patchCaptor.capture(),
                ownershipCaptor.capture(), any(ResourceVersion.class), eq(operator), eq("k"), anyString());
        assertEquals(ResourceArchiveConstants.OWNERSHIP_STATUS_UNASSIGNED, patchCaptor.getValue().getOwnershipStatus());
        assertEquals(ResourceArchiveConstants.OWNER_UNASSIGNED, ownershipCaptor.getValue().getOwnerType());
        assertNull(ownershipCaptor.getValue().getDeptId());
        assertNull(ownershipCaptor.getValue().getOwnerId());
    }

    @Test
    void changeOwnership_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(10L);
        ResourceOwnershipChangeRequest request = ownershipRequest();
        request.setDeptId(3L);

        service.changeOwnership(1L, 10L, request, "k");

        verify(archiveMapper, never()).selectById(any());
        verify(txService, never()).changeOwnership(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 历史列表

    @Test
    void versions_returnsMappedList() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        ResourceVersion version = new ResourceVersion();
        version.setId(501L);
        version.setCompanyId(1L);
        version.setResourceId(10L);
        version.setVersionNo(2);
        version.setChangeType(ResourceArchiveConstants.CHANGE_TYPE_UPDATE);
        version.setChangeReason("设备保养");
        when(versionMapper.selectList(any())).thenReturn(List.of(version));

        List<ResourceVersionVO> versions = service.versions(1L, 10L);

        assertEquals(1, versions.size());
        assertEquals("501", versions.get(0).getId());
        assertEquals(2, versions.get(0).getVersionNo());
        assertEquals("设备保养", versions.get(0).getChangeReason());
    }

    @Test
    void versions_rejectsCompanyMismatch() {
        when(archiveMapper.selectById(10L)).thenReturn(resource(10L, 2L,
                ResourceArchiveConstants.STATUS_AVAILABLE, ResourceArchiveConstants.MODE_INDIVIDUAL, 1));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.versions(1L, 10L));

        assertTrue(ex.getMessage().contains("资源档案不存在或无权访问"));
        verify(versionMapper, never()).selectList(any());
    }

    @Test
    void statusHistory_returnsMappedList() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        ResourceStatusHistory history = new ResourceStatusHistory();
        history.setId(601L);
        history.setCompanyId(1L);
        history.setResourceId(10L);
        history.setBeforeStatus(ResourceArchiveConstants.STATUS_DRAFT);
        history.setAfterStatus(ResourceArchiveConstants.STATUS_AVAILABLE);
        history.setSourceType(ResourceArchiveConstants.SOURCE_TYPE_CONFIRM);
        history.setOperatorId(2L);
        when(statusHistoryMapper.selectList(any())).thenReturn(List.of(history));

        List<ResourceStatusHistoryVO> rows = service.statusHistory(1L, 10L);

        assertEquals(1, rows.size());
        assertEquals("DRAFT", rows.get(0).getBeforeStatus());
        assertEquals("AVAILABLE", rows.get(0).getAfterStatus());
        assertEquals("CONFIRM", rows.get(0).getSourceType());
        assertEquals("2", rows.get(0).getOperatorId());
    }

    @Test
    void sources_returnsMappedList() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        ResourceSource source = new ResourceSource();
        source.setId(701L);
        source.setCompanyId(1L);
        source.setResourceId(10L);
        source.setSourceType(ResourceArchiveConstants.SOURCE_PURCHASE);
        source.setSourceDocumentNo("PO-001");
        source.setOriginalQty(new BigDecimal("2"));
        source.setAcquisitionPrice(new BigDecimal("10.50"));
        when(sourceMapper.selectList(any())).thenReturn(List.of(source));

        List<ResourceSourceVO> rows = service.sources(1L, 10L);

        assertEquals(1, rows.size());
        assertEquals("PURCHASE", rows.get(0).getSourceType());
        assertEquals("2", rows.get(0).getOriginalQty());
        assertEquals("10.50", rows.get(0).getAcquisitionPrice());
        assertEquals("PO-001", rows.get(0).getSourceDocumentNo());
    }

    @Test
    void locationHistory_returnsMappedList() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        ResourceLocationHistory history = new ResourceLocationHistory();
        history.setId(801L);
        history.setCompanyId(1L);
        history.setResourceId(10L);
        history.setLocationRole(ResourceArchiveConstants.LOCATION_ROLE_STORAGE);
        history.setBeforeLocationId(30L);
        history.setAfterLocationId(40L);
        history.setOperatorId(2L);
        when(locationHistoryMapper.selectList(any())).thenReturn(List.of(history));

        List<ResourceLocationHistoryVO> rows = service.locationHistory(1L, 10L);

        assertEquals(1, rows.size());
        assertEquals("STORAGE", rows.get(0).getLocationRole());
        assertEquals("30", rows.get(0).getBeforeLocationId());
        assertEquals("40", rows.get(0).getAfterLocationId());
        assertEquals("2", rows.get(0).getOperatorId());
    }

    @Test
    void ownership_returnsMappedList() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        ResourceOwnership ownership = new ResourceOwnership();
        ownership.setId(901L);
        ownership.setCompanyId(1L);
        ownership.setResourceId(10L);
        ownership.setRelationType(ResourceArchiveConstants.RELATION_MANAGEMENT);
        ownership.setOwnerType(ResourceArchiveConstants.OWNER_DEPARTMENT);
        ownership.setDeptId(3L);
        ownership.setIsCurrent(1);
        when(ownershipMapper.selectList(any())).thenReturn(List.of(ownership));

        List<ResourceOwnershipVO> rows = service.ownership(1L, 10L);

        assertEquals(1, rows.size());
        assertEquals("DEPARTMENT", rows.get(0).getOwnerType());
        assertEquals("3", rows.get(0).getDeptId());
        assertEquals(1, rows.get(0).getIsCurrent());
    }

    @Test
    void lists_handleNullMapperResults() {
        when(archiveMapper.selectById(10L)).thenReturn(currentAvailable(10L));
        when(versionMapper.selectList(any())).thenReturn(null);
        when(attributeValueMapper.selectList(any())).thenReturn(null);
        when(sourceMapper.selectList(any())).thenReturn(null);
        when(locationHistoryMapper.selectList(any())).thenReturn(null);
        when(ownershipMapper.selectList(any())).thenReturn(null);
        when(statusHistoryMapper.selectList(any())).thenReturn(null);

        assertTrue(service.versions(1L, 10L).isEmpty());
        assertTrue(service.statusHistory(1L, 10L).isEmpty());
        assertTrue(service.sources(1L, 10L).isEmpty());
        assertTrue(service.locationHistory(1L, 10L).isEmpty());
        assertTrue(service.ownership(1L, 10L).isEmpty());
        assertFalse(service.detail(1L, 10L).getAttributeValues() == null);
    }
}
