package com.bory.gad.resource.category;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceAttributeTemplate;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryTemplate;
import com.bory.gad.resource.category.dto.ResourceCategoryTemplateUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceAttributeTemplateMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryTemplateMapper;
import com.bory.gad.resource.category.service.impl.ResourceCategoryTemplateServiceImpl;
import com.bory.gad.resource.category.service.impl.ResourceCategoryTemplateTxService;
import com.bory.gad.resource.category.vo.ResourceCategoryTemplateVO;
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
 * 分类模板绑定守卫：公司一致性、绑定唯一、范围枚举与生效区间、状态切换、幂等重放与 VO 装配。
 */
class ResourceCategoryTemplateGuardTest extends ResourceCategoryGuardTestBase {

    private ResourceCategoryTemplateTxService txService;

    private ResourceCategoryTemplateMapper bindingMapper;

    private ResourceCategoryMapper categoryMapper;

    private ResourceAttributeTemplateMapper templateMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceCategoryTemplateServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceCategoryTemplateTxService.class);
        bindingMapper = mock(ResourceCategoryTemplateMapper.class);
        categoryMapper = mock(ResourceCategoryMapper.class);
        templateMapper = mock(ResourceAttributeTemplateMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceCategoryTemplateServiceImpl(txService, bindingMapper, categoryMapper,
                templateMapper, idempotencyGuard, companyScopeResolver);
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

    private ResourceAttributeTemplate template(long id, Long companyId) {
        ResourceAttributeTemplate template = new ResourceAttributeTemplate();
        template.setId(id);
        template.setTemplateCode("TPL-" + id);
        template.setTemplateName("模板" + id);
        template.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        template.setCompanyId(companyId);
        template.setStatus(ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE);
        template.setVersionNo(1);
        return template;
    }

    private ResourceCategoryTemplate binding(long id, long categoryId, long templateId, String status) {
        ResourceCategoryTemplate binding = new ResourceCategoryTemplate();
        binding.setId(id);
        binding.setCategoryId(categoryId);
        binding.setTemplateId(templateId);
        binding.setBindingScope(ResourceAttributeConstants.BINDING_SCOPE_DEFAULT);
        binding.setSortOrder(1);
        binding.setStatus(status);
        return binding;
    }

    private ResourceCategoryTemplateUpsertRequest createRequest(long categoryId, long templateId) {
        ResourceCategoryTemplateUpsertRequest request = new ResourceCategoryTemplateUpsertRequest();
        request.setCategoryId(categoryId);
        request.setTemplateId(templateId);
        return request;
    }

    private ResourceStatusRequest statusRequest(String target) {
        ResourceStatusRequest request = new ResourceStatusRequest();
        request.setTargetStatus(target);
        return request;
    }

    @Test
    void create_rejectsMissingCategory() {
        when(categoryMapper.selectById(5L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(5L, 6L), "k"));

        assertTrue(ex.getMessage().contains("资源分类不存在"));
    }

    @Test
    void create_rejectsMissingTemplate() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(templateMapper.selectById(6L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(5L, 6L), "k"));

        assertTrue(ex.getMessage().contains("属性模板不存在"));
    }

    @Test
    void create_rejectsCompanyMismatch() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 1L));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, 2L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(5L, 6L), "k"));

        assertTrue(ex.getMessage().contains("分类与属性模板所属公司不一致"));
        verify(bindingMapper, never()).selectCount(any());
    }

    @Test
    void create_rejectsInvalidBindingScope() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, null));
        ResourceCategoryTemplateUpsertRequest request = createRequest(5L, 6L);
        request.setBindingScope("GLOBAL");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("绑定范围不正确：GLOBAL"));
    }

    @Test
    void create_rejectsReversedEffectiveRange() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, null));
        ResourceCategoryTemplateUpsertRequest request = createRequest(5L, 6L);
        request.setEffectiveFrom(LocalDateTime.of(2026, 2, 1, 0, 0));
        request.setEffectiveTo(LocalDateTime.of(2026, 1, 1, 0, 0));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("生效时间不能晚于失效时间"));
    }

    @Test
    void create_rejectsDuplicateBinding() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, null));
        when(bindingMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(createRequest(5L, 6L), "k"));

        assertTrue(ex.getMessage().contains("该分类已绑定该属性模板"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_defaultsBindingScopeAndDelegates() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, null));
        when(bindingMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(isNull(), any(), eq(operator), eq("k"), anyString())).thenReturn(55L);
        ResourceCategoryTemplateUpsertRequest request = createRequest(5L, 6L);
        request.setSortOrder(null);

        String result = service.create(request, "k");

        assertEquals("55", result);
        ArgumentCaptor<ResourceCategoryTemplate> captor = ArgumentCaptor.forClass(ResourceCategoryTemplate.class);
        verify(txService).create(isNull(), captor.capture(), eq(operator), eq("k"), anyString());
        ResourceCategoryTemplate saved = captor.getValue();
        assertEquals(5L, saved.getCategoryId());
        assertEquals(6L, saved.getTemplateId());
        assertEquals(ResourceAttributeConstants.DEFAULT_BINDING_SCOPE, saved.getBindingScope());
        assertEquals(0, saved.getSortOrder());
        assertEquals(ResourceAttributeConstants.STATUS_ACTIVE, saved.getStatus());
    }

    @Test
    void create_companyCategoryChecksWritableAndPassesCompanyToTx() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 1L));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, null));
        when(bindingMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(eq(1L), any(), eq(operator), eq("k"), anyString())).thenReturn(56L);
        ResourceCategoryTemplateUpsertRequest request = createRequest(5L, 6L);
        request.setBindingScope("mandatory");

        assertEquals("56", service.create(request, "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceCategoryTemplate> captor = ArgumentCaptor.forClass(ResourceCategoryTemplate.class);
        verify(txService).create(eq(1L), captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(ResourceAttributeConstants.BINDING_SCOPE_MANDATORY, captor.getValue().getBindingScope());
    }

    @Test
    void create_replaysIdempotentResultBeforeUniquenessCheck() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, null));
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(5L);

        assertEquals("5", service.create(createRequest(5L, 6L), "k"));
        verify(bindingMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsDuplicateBindingWhenKeyChanges() {
        ResourceCategoryTemplate current = binding(10L, 5L, 6L, ResourceAttributeConstants.STATUS_ACTIVE);
        when(bindingMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, null));
        when(categoryMapper.selectById(7L)).thenReturn(category(7L, null));
        when(templateMapper.selectById(8L)).thenReturn(template(8L, null));
        when(bindingMapper.selectCount(any())).thenReturn(1L);
        ResourceCategoryTemplateUpsertRequest request = createRequest(7L, 8L);
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("该分类已绑定该属性模板"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_updatesBindingAndPreservesStatus() {
        ResourceCategoryTemplate current = binding(10L, 5L, 6L, ResourceAttributeConstants.STATUS_DISABLED);
        when(bindingMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        when(templateMapper.selectById(6L)).thenReturn(template(6L, null));
        ResourceCategoryTemplateUpsertRequest request = createRequest(5L, 6L);
        request.setId(10L);
        request.setBindingScope("COMPANY");
        request.setSortOrder(5);
        request.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0));
        request.setEffectiveTo(LocalDateTime.of(2026, 12, 31, 0, 0));

        service.update(request, "k");

        verify(bindingMapper, never()).selectCount(any());
        ArgumentCaptor<ResourceCategoryTemplate> patchCaptor =
                ArgumentCaptor.forClass(ResourceCategoryTemplate.class);
        verify(txService).update(isNull(), eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceCategoryTemplate patch = patchCaptor.getValue();
        assertEquals(10L, patch.getId());
        assertEquals(5L, patch.getCategoryId());
        assertEquals(6L, patch.getTemplateId());
        assertEquals(ResourceAttributeConstants.BINDING_SCOPE_COMPANY, patch.getBindingScope());
        assertEquals(5, patch.getSortOrder());
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), patch.getEffectiveFrom());
        assertEquals(ResourceAttributeConstants.STATUS_DISABLED, patch.getStatus());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);
        ResourceCategoryTemplateUpsertRequest request = createRequest(5L, 6L);
        request.setId(10L);

        service.update(request, "k");

        verify(bindingMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        ResourceCategoryTemplate current = binding(20L, 5L, 6L, ResourceAttributeConstants.STATUS_ACTIVE);
        when(bindingMapper.selectById(20L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(20L, statusRequest("ACTIVE"), "k"));

        assertTrue(ex.getMessage().contains("分类模板绑定状态不能从 ACTIVE 变更为 ACTIVE"));
    }

    @Test
    void changeStatus_rejectsUnsupportedTargetStatus() {
        when(bindingMapper.selectById(20L)).thenReturn(
                binding(20L, 5L, 6L, ResourceAttributeConstants.STATUS_ACTIVE));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(20L, statusRequest("DRAFT"), "k"));

        assertTrue(ex.getMessage().contains("分类模板绑定目标状态不正确：DRAFT"));
    }

    @Test
    void changeStatus_disablesGroupBinding() {
        ResourceCategoryTemplate current = binding(21L, 5L, 6L, ResourceAttributeConstants.STATUS_ACTIVE);
        when(bindingMapper.selectById(21L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, null));
        ResourceStatusRequest request = statusRequest("DISABLED");
        request.setChangeReason("停用绑定");

        service.changeStatus(21L, request, "k");

        ArgumentCaptor<ResourceCategoryTemplate> patchCaptor =
                ArgumentCaptor.forClass(ResourceCategoryTemplate.class);
        verify(txService).transition(isNull(), eq(current), patchCaptor.capture(), eq("停用绑定"),
                eq(operator), eq("k"), anyString());
        assertEquals(ResourceAttributeConstants.STATUS_DISABLED, patchCaptor.getValue().getStatus());
    }

    @Test
    void changeStatus_companyCategoryChecksWritable() {
        ResourceCategoryTemplate current = binding(22L, 5L, 6L, ResourceAttributeConstants.STATUS_DISABLED);
        when(bindingMapper.selectById(22L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(category(5L, 1L));

        service.changeStatus(22L, statusRequest("ACTIVE"), "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).transition(eq(1L), eq(current), any(), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        service.changeStatus(22L, statusRequest("DISABLED"), "k");

        verify(bindingMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void detail_rejectsMissingBinding() {
        when(bindingMapper.selectById(30L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(30L));

        assertTrue(ex.getMessage().contains("分类模板绑定不存在或无权访问"));
    }

    @Test
    void detail_mapsBindingFields() {
        ResourceCategoryTemplate current = binding(31L, 5L, 6L, ResourceAttributeConstants.STATUS_ACTIVE);
        current.setBindingScope(ResourceAttributeConstants.BINDING_SCOPE_MANDATORY);
        current.setSortOrder(3);
        current.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 8, 0, 0));
        current.setEffectiveTo(LocalDateTime.of(2026, 12, 31, 18, 0, 0));
        current.setCreatedAt(LocalDateTime.of(2026, 1, 1, 7, 0, 0));
        when(bindingMapper.selectById(31L)).thenReturn(current);

        ResourceCategoryTemplateVO vo = service.detail(31L);

        assertEquals("31", vo.getId());
        assertEquals("5", vo.getCategoryId());
        assertEquals("6", vo.getTemplateId());
        assertEquals(ResourceAttributeConstants.BINDING_SCOPE_MANDATORY, vo.getBindingScope());
        assertEquals(3, vo.getSortOrder());
        assertEquals("2026-01-01 08:00:00", vo.getEffectiveFrom());
        assertEquals("2026-12-31 18:00:00", vo.getEffectiveTo());
        assertEquals("2026-01-01 07:00:00", vo.getCreatedAt());
        assertEquals(ResourceAttributeConstants.STATUS_ACTIVE, vo.getStatus());
    }
}
