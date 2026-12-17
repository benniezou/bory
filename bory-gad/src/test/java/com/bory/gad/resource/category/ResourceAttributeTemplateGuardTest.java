package com.bory.gad.resource.category;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceAttributeTemplate;
import com.bory.gad.resource.category.dto.ResourceAttributeTemplateUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceAttributeTemplateMapper;
import com.bory.gad.resource.category.service.impl.ResourceAttributeTemplateServiceImpl;
import com.bory.gad.resource.category.service.impl.ResourceAttributeTemplateTxService;
import com.bory.gad.resource.category.vo.ResourceAttributeTemplateVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * 属性模板守卫：编码唯一、范围/公司可写校验、停用不可改、状态机、幂等重放与 VO 装配。
 */
class ResourceAttributeTemplateGuardTest extends ResourceCategoryGuardTestBase {

    private ResourceAttributeTemplateTxService txService;

    private ResourceAttributeTemplateMapper templateMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceAttributeTemplateServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceAttributeTemplateTxService.class);
        templateMapper = mock(ResourceAttributeTemplateMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceAttributeTemplateServiceImpl(txService, templateMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private ResourceAttributeTemplateUpsertRequest createRequest() {
        ResourceAttributeTemplateUpsertRequest request = new ResourceAttributeTemplateUpsertRequest();
        request.setTemplateCode("TPL_OFFICE");
        request.setTemplateName("办公资源模板");
        request.setDescription("  基础属性模板  ");
        return request;
    }

    private ResourceAttributeTemplate template(long id, Long companyId, String status, int versionNo) {
        ResourceAttributeTemplate template = new ResourceAttributeTemplate();
        template.setId(id);
        template.setTemplateCode("TPL-" + id);
        template.setTemplateName("模板" + id);
        template.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        template.setCompanyId(companyId);
        template.setStatus(status);
        template.setVersionNo(versionNo);
        template.setCreatedBy(9L);
        template.setUpdatedBy(9L);
        return template;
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
    void create_rejectsInvalidScopeType() {
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setScopeType("REGION");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("适用范围不正确：REGION"));
    }

    @Test
    void create_rejectsBlankTemplateCode() {
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setTemplateCode("   ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("模板编码不能为空"));
    }

    @Test
    void create_rejectsCompanyScopeWithoutCompanyId() {
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setScopeType("COMPANY");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("公司级属性模板必须指定公司ID"));
    }

    @Test
    void create_rejectsDuplicateCode() {
        when(templateMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("模板编码已存在"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_buildsGroupDraftTemplateAndDelegates() {
        when(templateMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(), eq(operator), eq("k"), anyString())).thenReturn(42L);

        String result = service.create(createRequest(), "k");

        assertEquals("42", result);
        ArgumentCaptor<ResourceAttributeTemplate> captor = ArgumentCaptor.forClass(ResourceAttributeTemplate.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ResourceAttributeTemplate saved = captor.getValue();
        assertEquals("TPL_OFFICE", saved.getTemplateCode());
        assertEquals("办公资源模板", saved.getTemplateName());
        assertEquals("基础属性模板", saved.getDescription());
        assertEquals(ResourceAttributeConstants.SCOPE_GROUP, saved.getScopeType());
        assertNull(saved.getCompanyId());
        assertEquals(ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT, saved.getStatus());
        assertEquals(1, saved.getVersionNo());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(2L, saved.getUpdatedBy());
    }

    @Test
    void create_companyScopeChecksWritableAndStoresCompany() {
        when(templateMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(), eq(operator), eq("k"), anyString())).thenReturn(8L);
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setScopeType("company");
        request.setCompanyId(5L);

        assertEquals("8", service.create(request, "k"));

        verify(companyScopeResolver).assertWritable(2L, 5L);
        ArgumentCaptor<ResourceAttributeTemplate> captor = ArgumentCaptor.forClass(ResourceAttributeTemplate.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(ResourceAttributeConstants.SCOPE_COMPANY, captor.getValue().getScopeType());
        assertEquals(5L, captor.getValue().getCompanyId());
    }

    @Test
    void create_replaysIdempotentResultBeforeDbLookups() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(9L);

        assertEquals("9", service.create(createRequest(), "k"));
        verify(templateMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsMissingTemplate() {
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setId(10L);
        when(templateMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("属性模板不存在或无权访问"));
    }

    @Test
    void update_rejectsDisabledTemplate() {
        ResourceAttributeTemplate current = template(10L, null,
                ResourceAttributeConstants.TEMPLATE_STATUS_DISABLED, 2);
        when(templateMapper.selectById(10L)).thenReturn(current);
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("已停用的属性模板不可修改，当前状态：DISABLED"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsCompanyChange() {
        ResourceAttributeTemplate current = template(10L, 1L, ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE, 2);
        when(templateMapper.selectById(10L)).thenReturn(current);
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setId(10L);
        request.setScopeType("COMPANY");
        request.setCompanyId(2L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("属性模板所属公司不允许修改"));
    }

    @Test
    void update_incrementsVersionAndDelegates() {
        ResourceAttributeTemplate current = template(10L, null, ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE, 2);
        when(templateMapper.selectById(10L)).thenReturn(current);
        when(templateMapper.selectCount(any())).thenReturn(0L);
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setId(10L);
        request.setTemplateCode("TPL_NEW");
        request.setTemplateName("新模板名称");
        request.setDescription("新说明");

        service.update(request, "k");

        ArgumentCaptor<ResourceAttributeTemplate> patchCaptor =
                ArgumentCaptor.forClass(ResourceAttributeTemplate.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceAttributeTemplate patch = patchCaptor.getValue();
        assertEquals(10L, patch.getId());
        assertEquals("TPL_NEW", patch.getTemplateCode());
        assertEquals("新模板名称", patch.getTemplateName());
        assertEquals("新说明", patch.getDescription());
        assertEquals(3, patch.getVersionNo());
        assertEquals(ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE, patch.getStatus());
        assertEquals(2L, patch.getUpdatedBy());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(3L);
        ResourceAttributeTemplateUpsertRequest request = createRequest();
        request.setId(10L);

        service.update(request, "k");

        verify(templateMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_rejectsSameStatus() {
        ResourceAttributeTemplate current = template(20L, null, ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT, 1);
        when(templateMapper.selectById(20L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 20L, statusRequest("DRAFT"), "k"));

        assertTrue(ex.getMessage().contains("属性模板状态不能从 DRAFT 变更为 DRAFT"));
    }

    @Test
    void changeStatus_rejectsIllegalTransition() {
        ResourceAttributeTemplate current = template(20L, null, ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT, 1);
        when(templateMapper.selectById(20L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 20L, statusRequest("DISABLED"), "k"));

        assertTrue(ex.getMessage().contains("属性模板状态不允许从 DRAFT 变更为 DISABLED"));
        verify(txService, never()).transition(any(), any(), any(), anyString(), any(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_activatesGroupTemplate() {
        ResourceAttributeTemplate current = template(21L, null, ResourceAttributeConstants.TEMPLATE_STATUS_DRAFT, 1);
        when(templateMapper.selectById(21L)).thenReturn(current);
        ResourceStatusRequest request = statusRequest("ACTIVE");
        request.setChangeReason("启用模板");

        service.changeStatus(null, 21L, request, "k");

        ArgumentCaptor<ResourceAttributeTemplate> patchCaptor =
                ArgumentCaptor.forClass(ResourceAttributeTemplate.class);
        verify(txService).transition(isNull(), eq(current), patchCaptor.capture(),
                eq(ResourceAttributeConstants.ACTION_ACTIVATE), eq("启用模板"), eq(operator), eq("k"), anyString());
        assertEquals(ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE, patchCaptor.getValue().getStatus());
        assertEquals(2L, patchCaptor.getValue().getUpdatedBy());
    }

    @Test
    void changeStatus_disablesCompanyTemplateAfterWritableCheck() {
        ResourceAttributeTemplate current = template(22L, 1L, ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE, 2);
        when(templateMapper.selectById(22L)).thenReturn(current);

        service.changeStatus(1L, 22L, statusRequest("DISABLED"), "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).transition(eq(1L), eq(current), any(),
                eq(ResourceAttributeConstants.ACTION_DISABLE), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void changeStatus_rejectsCompanyCategoryWithoutCompanyId() {
        ResourceAttributeTemplate current = template(23L, 1L, ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE, 1);
        when(templateMapper.selectById(23L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 23L, statusRequest("DISABLED"), "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void changeStatus_rejectsCompanyMismatch() {
        ResourceAttributeTemplate current = template(24L, 1L, ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE, 1);
        when(templateMapper.selectById(24L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(2L, 24L, statusRequest("DISABLED"), "k"));

        assertTrue(ex.getMessage().contains("属性模板不存在或无权访问"));
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        service.changeStatus(null, 24L, statusRequest("ACTIVE"), "k");

        verify(templateMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), any(), any(), anyString(), any(), any(), anyString(), anyString());
    }

    @Test
    void detail_mapsTemplateFieldsAndEnforcesCompanyScope() {
        ResourceAttributeTemplate current = template(30L, 4L, ResourceAttributeConstants.TEMPLATE_STATUS_ACTIVE, 1);
        current.setTemplateCode("TPL_30");
        current.setTemplateName("模板三十");
        current.setCreatedAt(LocalDateTime.of(2026, 6, 1, 8, 0, 0));
        when(templateMapper.selectById(30L)).thenReturn(current);

        ResourceAttributeTemplateVO vo = service.detail(4L, 30L);

        assertEquals("30", vo.getId());
        assertEquals("TPL_30", vo.getTemplateCode());
        assertEquals("模板三十", vo.getTemplateName());
        assertEquals("4", vo.getCompanyId());
        assertEquals("2026-06-01 08:00:00", vo.getCreatedAt());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(5L, 30L));
        assertTrue(ex.getMessage().contains("属性模板不存在或无权访问"));
    }
}
