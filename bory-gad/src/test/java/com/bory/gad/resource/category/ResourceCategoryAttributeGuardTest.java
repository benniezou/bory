package com.bory.gad.resource.category;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryAttribute;
import com.bory.gad.resource.category.dto.ResourceCategoryAttributeUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceCategoryAttributeMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.service.impl.ResourceCategoryAttributeServiceImpl;
import com.bory.gad.resource.category.service.impl.ResourceCategoryAttributeTxService;
import com.bory.gad.resource.category.vo.ResourceCategoryAttributeVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * 分类专属属性守卫：分类下编码唯一、归属分类不可改、公司可写校验、优先级/标记位校验、
 * 版本推进、状态切换、幂等重放与 VO 装配。
 */
class ResourceCategoryAttributeGuardTest extends ResourceCategoryGuardTestBase {

    private ResourceCategoryAttributeTxService txService;

    private ResourceCategoryAttributeMapper attributeMapper;

    private ResourceCategoryMapper categoryMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceCategoryAttributeServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceCategoryAttributeTxService.class);
        attributeMapper = mock(ResourceCategoryAttributeMapper.class);
        categoryMapper = mock(ResourceCategoryMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceCategoryAttributeServiceImpl(txService, attributeMapper, categoryMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private ResourceCategory category(long id, Long companyId) {
        ResourceCategory category = new ResourceCategory();
        category.setId(id);
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("分类" + id);
        category.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        category.setCompanyId(companyId);
        category.setStatus("ACTIVE");
        category.setVersionNo(1);
        return category;
    }

    private ResourceCategoryAttribute attribute(long id, long categoryId, String status, int versionNo) {
        ResourceCategoryAttribute attribute = new ResourceCategoryAttribute();
        attribute.setId(id);
        attribute.setCategoryId(categoryId);
        attribute.setFieldCode("ATTR-" + id);
        attribute.setFieldName("属性" + id);
        attribute.setFieldType(ResourceAttributeConstants.FIELD_TYPE_TEXT);
        attribute.setIsRequired(0);
        attribute.setIsVisible(1);
        attribute.setPriorityLevel(ResourceAttributeConstants.DEFAULT_PRIORITY);
        attribute.setVersionNo(versionNo);
        attribute.setStatus(status);
        return attribute;
    }

    private ResourceCategoryAttributeUpsertRequest createRequest(long categoryId) {
        ResourceCategoryAttributeUpsertRequest request = new ResourceCategoryAttributeUpsertRequest();
        request.setCategoryId(categoryId);
        request.setFieldCode("SEAT_HEIGHT");
        request.setFieldName("座高");
        request.setFieldType("integer");
        return request;
    }

    private ResourceStatusRequest statusRequest(String target) {
        ResourceStatusRequest request = new ResourceStatusRequest();
        request.setTargetStatus(target);
        return request;
    }

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(5L), "k"));

        assertTrue(ex.getMessage().contains("资源分类不存在"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsInvalidFieldType() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        ResourceCategoryAttributeUpsertRequest request = createRequest(5L);
        request.setFieldType("BAD");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("属性类型不正确：BAD"));
    }

    @Test
    void create_rejectsInvalidPriorityLevel() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        ResourceCategoryAttributeUpsertRequest request = createRequest(5L);
        request.setPriorityLevel("LOW");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("优先级不正确：LOW"));
    }

    @Test
    void create_rejectsInvalidFlag() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        ResourceCategoryAttributeUpsertRequest request = createRequest(5L);
        request.setIsRequired(3);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("是否必填只能为 0 或 1"));
    }

    @Test
    void create_rejectsDuplicateCodeInCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(attributeMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(5L), "k"));

        assertTrue(ex.getMessage().contains("该分类下属性编码已存在"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_buildsActiveAttributeWithDefaultsAndDelegates() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(attributeMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(isNull(), any(), eq(operator), eq("k"), anyString())).thenReturn(33L);
        ResourceCategoryAttributeUpsertRequest request = createRequest(5L);
        request.setFieldCode("  SEAT_HEIGHT  ");
        request.setFieldName("  座高  ");
        request.setValidationConfig("{\"min\":30}");
        request.setDefaultValue(" 45 ");
        request.setPriorityLevel(null);
        request.setIsVisible(null);

        String result = service.create(request, "k");

        assertEquals("33", result);
        verify(companyScopeResolver, never()).assertWritable(any(Long.class), any(Long.class));
        ArgumentCaptor<ResourceCategoryAttribute> captor =
                ArgumentCaptor.forClass(ResourceCategoryAttribute.class);
        verify(txService).create(isNull(), captor.capture(), eq(operator), eq("k"), anyString());
        ResourceCategoryAttribute saved = captor.getValue();
        assertEquals(5L, saved.getCategoryId());
        assertEquals("SEAT_HEIGHT", saved.getFieldCode());
        assertEquals("座高", saved.getFieldName());
        assertEquals(ResourceAttributeConstants.FIELD_TYPE_INTEGER, saved.getFieldType());
        assertEquals(0, saved.getIsRequired());
        assertEquals(1, saved.getIsVisible());
        assertEquals("{\"min\":30}", saved.getValidationConfig());
        assertEquals("45", saved.getDefaultValue());
        assertEquals(ResourceAttributeConstants.DEFAULT_PRIORITY, saved.getPriorityLevel());
        assertEquals(1, saved.getVersionNo());
        assertEquals(ResourceAttributeConstants.STATUS_ACTIVE, saved.getStatus());
    }

    @Test
    void create_companyCategoryChecksWritableAndPassesCompanyToTx() {
        when(categoryMapper.selectById(6L)).thenReturn(category(6L, 3L));
        when(attributeMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(eq(3L), any(), eq(operator), eq("k"), anyString())).thenReturn(34L);

        assertEquals("34", service.create(createRequest(6L), "k"));

        verify(companyScopeResolver).assertWritable(2L, 3L);
        verify(txService).create(eq(3L), any(), eq(operator), eq("k"), anyString());
    }

    @Test
    void create_replaysIdempotentResultBeforeCodeCheck() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(66L);

        assertEquals("66", service.create(createRequest(5L), "k"));
        verify(attributeMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsChangingCategory() {
        ResourceCategoryAttribute current = attribute(10L, 5L, ResourceAttributeConstants.STATUS_ACTIVE, 1);
        when(attributeMapper.selectById(10L)).thenReturn(current);
        ResourceCategoryAttributeUpsertRequest request = createRequest(99L);
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("分类专属属性所属分类不允许修改"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_incrementsVersionAndPreservesStatus() {
        ResourceCategoryAttribute current = attribute(11L, 5L, ResourceAttributeConstants.STATUS_DISABLED, 2);
        when(attributeMapper.selectById(11L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 4L));
        when(attributeMapper.selectCount(any())).thenReturn(0L);
        ResourceCategoryAttributeUpsertRequest request = createRequest(5L);
        request.setId(11L);
        request.setFieldCode("WEIGHT");
        request.setFieldName("重量");
        request.setFieldType("DECIMAL");
        request.setIsRequired(1);
        request.setPriorityLevel("category_extra");

        service.update(request, "k");

        verify(companyScopeResolver).assertWritable(2L, 4L);
        ArgumentCaptor<ResourceCategoryAttribute> patchCaptor =
                ArgumentCaptor.forClass(ResourceCategoryAttribute.class);
        verify(txService).update(eq(4L), eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceCategoryAttribute patch = patchCaptor.getValue();
        assertEquals(11L, patch.getId());
        assertEquals(5L, patch.getCategoryId());
        assertEquals("WEIGHT", patch.getFieldCode());
        assertEquals("重量", patch.getFieldName());
        assertEquals(ResourceAttributeConstants.FIELD_TYPE_DECIMAL, patch.getFieldType());
        assertEquals(1, patch.getIsRequired());
        assertEquals(1, patch.getIsVisible());
        assertEquals(ResourceAttributeConstants.PRIORITY_CATEGORY_EXTRA, patch.getPriorityLevel());
        assertEquals(3, patch.getVersionNo());
        assertEquals(ResourceAttributeConstants.STATUS_DISABLED, patch.getStatus());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);
        ResourceCategoryAttributeUpsertRequest request = createRequest(5L);
        request.setId(11L);

        service.update(request, "k");

        verify(attributeMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        ResourceCategoryAttribute current = attribute(20L, 5L, ResourceAttributeConstants.STATUS_ACTIVE, 1);
        when(attributeMapper.selectById(20L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(20L, statusRequest("ACTIVE"), "k"));

        assertTrue(ex.getMessage().contains("分类专属属性状态不能从 ACTIVE 变更为 ACTIVE"));
    }

    @Test
    void changeStatus_rejectsUnsupportedTargetStatus() {
        when(attributeMapper.selectById(20L)).thenReturn(
                attribute(20L, 5L, ResourceAttributeConstants.STATUS_ACTIVE, 1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(20L, statusRequest("DRAFT"), "k"));

        assertTrue(ex.getMessage().contains("分类专属属性目标状态不正确：DRAFT"));
    }

    @Test
    void changeStatus_disablesGroupAttribute() {
        ResourceCategoryAttribute current = attribute(21L, 5L, ResourceAttributeConstants.STATUS_ACTIVE, 1);
        when(attributeMapper.selectById(21L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        ResourceStatusRequest request = statusRequest("DISABLED");
        request.setChangeReason("停用属性");

        service.changeStatus(21L, request, "k");

        ArgumentCaptor<ResourceCategoryAttribute> patchCaptor =
                ArgumentCaptor.forClass(ResourceCategoryAttribute.class);
        verify(txService).transition(isNull(), eq(current), patchCaptor.capture(), eq("停用属性"),
                eq(operator), eq("k"), anyString());
        assertEquals(ResourceAttributeConstants.STATUS_DISABLED, patchCaptor.getValue().getStatus());
        assertEquals(21L, patchCaptor.getValue().getId());
    }

    @Test
    void changeStatus_reactivatesCompanyAttributeAfterWritableCheck() {
        ResourceCategoryAttribute current = attribute(22L, 6L, ResourceAttributeConstants.STATUS_DISABLED, 2);
        when(attributeMapper.selectById(22L)).thenReturn(current);
        when(categoryMapper.selectById(6L)).thenReturn(category(6L, 2L));

        service.changeStatus(22L, statusRequest("ACTIVE"), "k");

        verify(companyScopeResolver).assertWritable(2L, 2L);
        verify(txService).transition(eq(2L), eq(current), any(), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        service.changeStatus(22L, statusRequest("DISABLED"), "k");

        verify(attributeMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void detail_rejectsMissingAttribute() {
        when(attributeMapper.selectById(40L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(40L));

        assertTrue(ex.getMessage().contains("分类专属属性不存在或无权访问"));
    }

    @Test
    void detail_mapsAttributeFields() {
        ResourceCategoryAttribute current = attribute(41L, 5L, ResourceAttributeConstants.STATUS_ACTIVE, 3);
        current.setFieldCode("SEAT_HEIGHT");
        current.setFieldName("座高");
        current.setFieldType(ResourceAttributeConstants.FIELD_TYPE_DECIMAL);
        current.setIsRequired(1);
        current.setIsVisible(0);
        current.setValidationConfig("{\"min\":30}");
        current.setDefaultValue("45");
        current.setPriorityLevel(ResourceAttributeConstants.PRIORITY_COMPANY_OVERRIDE);
        current.setCreatedAt(LocalDateTime.of(2026, 8, 9, 10, 11, 12));
        when(attributeMapper.selectById(41L)).thenReturn(current);

        ResourceCategoryAttributeVO vo = service.detail(41L);

        assertEquals("41", vo.getId());
        assertEquals("5", vo.getCategoryId());
        assertEquals("SEAT_HEIGHT", vo.getFieldCode());
        assertEquals("座高", vo.getFieldName());
        assertEquals(ResourceAttributeConstants.FIELD_TYPE_DECIMAL, vo.getFieldType());
        assertEquals(1, vo.getIsRequired());
        assertEquals(0, vo.getIsVisible());
        assertEquals("{\"min\":30}", vo.getValidationConfig());
        assertEquals("45", vo.getDefaultValue());
        assertEquals(ResourceAttributeConstants.PRIORITY_COMPANY_OVERRIDE, vo.getPriorityLevel());
        assertEquals(3, vo.getVersionNo());
        assertEquals("2026-08-09 10:11:12", vo.getCreatedAt());
    }
}
