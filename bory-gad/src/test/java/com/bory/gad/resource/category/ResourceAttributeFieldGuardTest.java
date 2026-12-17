package com.bory.gad.resource.category;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.category.constants.ResourceAttributeConstants;
import com.bory.gad.resource.category.domain.ResourceAttributeField;
import com.bory.gad.resource.category.domain.ResourceAttributeTemplate;
import com.bory.gad.resource.category.dto.ResourceAttributeFieldQuery;
import com.bory.gad.resource.category.dto.ResourceAttributeFieldUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceAttributeFieldMapper;
import com.bory.gad.resource.category.mapper.ResourceAttributeTemplateMapper;
import com.bory.gad.resource.category.service.impl.ResourceAttributeFieldServiceImpl;
import com.bory.gad.resource.category.service.impl.ResourceAttributeFieldTxService;
import com.bory.gad.resource.category.vo.ResourceAttributeFieldVO;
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
 * 属性字段守卫：枚举必填选项、标记位校验、模板范围校验、归属模板不可改、
 * 状态 ACTIVE/DISABLED 切换、幂等重放与 VO 装配。
 */
class ResourceAttributeFieldGuardTest extends ResourceCategoryGuardTestBase {

    private ResourceAttributeFieldTxService txService;

    private ResourceAttributeFieldMapper fieldMapper;

    private ResourceAttributeTemplateMapper templateMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceAttributeFieldServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceAttributeFieldTxService.class);
        fieldMapper = mock(ResourceAttributeFieldMapper.class);
        templateMapper = mock(ResourceAttributeTemplateMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceAttributeFieldServiceImpl(txService, fieldMapper, templateMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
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

    private ResourceAttributeField field(long id, long templateId, String status) {
        ResourceAttributeField field = new ResourceAttributeField();
        field.setId(id);
        field.setTemplateId(templateId);
        field.setFieldCode("CODE-" + id);
        field.setFieldName("字段" + id);
        field.setFieldType(ResourceAttributeConstants.FIELD_TYPE_TEXT);
        field.setIsRequired(0);
        field.setIsSearchable(0);
        field.setIsVisible(1);
        field.setSortOrder(1);
        field.setStatus(status);
        return field;
    }

    private ResourceAttributeFieldUpsertRequest createRequest(long templateId) {
        ResourceAttributeFieldUpsertRequest request = new ResourceAttributeFieldUpsertRequest();
        request.setTemplateId(templateId);
        request.setFieldCode("CAPACITY");
        request.setFieldName("容量");
        request.setFieldType("integer");
        return request;
    }

    private ResourceStatusRequest statusRequest(String target) {
        ResourceStatusRequest request = new ResourceStatusRequest();
        request.setTargetStatus(target);
        return request;
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingTemplateId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ResourceAttributeFieldQuery()));
        assertTrue(ex.getMessage().contains("属性模板ID不能为空"));
    }

    @Test
    void page_rejectsMissingTemplate() {
        ResourceAttributeFieldQuery query = new ResourceAttributeFieldQuery();
        query.setTemplateId(5L);
        when(templateMapper.selectById(5L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("属性模板不存在"));
    }

    @Test
    void page_rejectsCompanyMismatch() {
        ResourceAttributeFieldQuery query = new ResourceAttributeFieldQuery();
        query.setTemplateId(5L);
        query.setCompanyId(2L);
        when(templateMapper.selectById(5L)).thenReturn(template(5L, 1L));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("属性模板不存在或无权访问"));
    }

    @Test
    void detail_rejectsMissingField() {
        when(fieldMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(10L));

        assertTrue(ex.getMessage().contains("属性字段不存在或无权访问"));
    }

    @Test
    void detail_mapsFieldFields() {
        ResourceAttributeField field = field(11L, 5L, ResourceAttributeConstants.STATUS_ACTIVE);
        field.setFieldCode("CAPACITY");
        field.setFieldName("容量");
        field.setFieldType(ResourceAttributeConstants.FIELD_TYPE_INTEGER);
        field.setUnitCode("pcs");
        field.setOptionConfig("[\"A\"]");
        field.setValidationConfig("{\"min\":0}");
        field.setDefaultValue("10");
        field.setIsRequired(1);
        field.setIsSearchable(1);
        field.setIsVisible(0);
        field.setSortOrder(7);
        field.setCreatedAt(LocalDateTime.of(2026, 7, 8, 9, 10, 11));
        when(fieldMapper.selectById(11L)).thenReturn(field);

        ResourceAttributeFieldVO vo = service.detail(11L);

        assertEquals("11", vo.getId());
        assertEquals("5", vo.getTemplateId());
        assertEquals("CAPACITY", vo.getFieldCode());
        assertEquals("容量", vo.getFieldName());
        assertEquals(ResourceAttributeConstants.FIELD_TYPE_INTEGER, vo.getFieldType());
        assertEquals("pcs", vo.getUnitCode());
        assertEquals("[\"A\"]", vo.getOptionConfig());
        assertEquals(1, vo.getIsRequired());
        assertEquals(1, vo.getIsSearchable());
        assertEquals(0, vo.getIsVisible());
        assertEquals(7, vo.getSortOrder());
        assertEquals("2026-07-08 09:10:11", vo.getCreatedAt());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsMissingTemplate() {
        when(templateMapper.selectById(5L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(5L), "k"));

        assertTrue(ex.getMessage().contains("属性模板不存在"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsEnumWithoutOptions() {
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));
        ResourceAttributeFieldUpsertRequest request = createRequest(5L);
        request.setFieldType("ENUM");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("枚举类型字段必须配置枚举选项"));
    }

    @Test
    void create_rejectsInvalidFieldType() {
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));
        ResourceAttributeFieldUpsertRequest request = createRequest(5L);
        request.setFieldType("MONEY");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("属性类型不正确：MONEY"));
    }

    @Test
    void create_rejectsInvalidFlag() {
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));
        ResourceAttributeFieldUpsertRequest request = createRequest(5L);
        request.setIsRequired(2);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("是否必填只能为 0 或 1"));
    }

    @Test
    void create_rejectsInvalidValidationJson() {
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));
        ResourceAttributeFieldUpsertRequest request = createRequest(5L);
        request.setValidationConfig("{bad");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("校验配置必须是合法的 JSON"));
    }

    @Test
    void create_rejectsDuplicateCode() {
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));
        when(fieldMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(5L), "k"));

        assertTrue(ex.getMessage().contains("属性编码已存在"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_buildsActiveFieldWithDefaultsAndDelegates() {
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));
        when(fieldMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(isNull(), any(), eq(operator), eq("k"), anyString())).thenReturn(77L);
        ResourceAttributeFieldUpsertRequest request = createRequest(5L);
        request.setFieldCode("  CAPACITY  ");
        request.setFieldName("  容量  ");
        request.setUnitCode(" pcs ");
        request.setValidationConfig("{\"min\":0}");
        request.setDefaultValue(" 10 ");
        request.setIsRequired(1);
        request.setIsSearchable(1);
        request.setIsVisible(null);
        request.setSortOrder(3);

        String result = service.create(request, "k");

        assertEquals("77", result);
        verify(companyScopeResolver, never()).assertWritable(any(Long.class), any(Long.class));
        ArgumentCaptor<ResourceAttributeField> captor = ArgumentCaptor.forClass(ResourceAttributeField.class);
        verify(txService).create(isNull(), captor.capture(), eq(operator), eq("k"), anyString());
        ResourceAttributeField saved = captor.getValue();
        assertEquals(5L, saved.getTemplateId());
        assertEquals("CAPACITY", saved.getFieldCode());
        assertEquals("容量", saved.getFieldName());
        assertEquals(ResourceAttributeConstants.FIELD_TYPE_INTEGER, saved.getFieldType());
        assertEquals("pcs", saved.getUnitCode());
        assertEquals("{\"min\":0}", saved.getValidationConfig());
        assertEquals("10", saved.getDefaultValue());
        assertEquals(1, saved.getIsRequired());
        assertEquals(1, saved.getIsSearchable());
        assertEquals(1, saved.getIsVisible());
        assertEquals(3, saved.getSortOrder());
        assertEquals(ResourceAttributeConstants.STATUS_ACTIVE, saved.getStatus());
    }

    @Test
    void create_companyTemplateChecksWritableAndPassesCompanyToTx() {
        when(templateMapper.selectById(6L)).thenReturn(template(6L, 4L));
        when(fieldMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(eq(4L), any(), eq(operator), eq("k"), anyString())).thenReturn(12L);

        String result = service.create(createRequest(6L), "k");

        assertEquals("12", result);
        verify(companyScopeResolver).assertWritable(2L, 4L);
        verify(txService).create(eq(4L), any(), eq(operator), eq("k"), anyString());
    }

    @Test
    void create_replaysIdempotentResultBeforeCodeCheck() {
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);

        assertEquals("88", service.create(createRequest(5L), "k"));
        verify(fieldMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsChangingTemplate() {
        ResourceAttributeField current = field(20L, 5L, ResourceAttributeConstants.STATUS_ACTIVE);
        when(fieldMapper.selectById(20L)).thenReturn(current);
        ResourceAttributeFieldUpsertRequest request = createRequest(99L);
        request.setId(20L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("属性字段所属模板不允许修改"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_updatesFieldsAndPreservesStatus() {
        ResourceAttributeField current = field(21L, 5L, ResourceAttributeConstants.STATUS_DISABLED);
        when(fieldMapper.selectById(21L)).thenReturn(current);
        when(templateMapper.selectById(5L)).thenReturn(template(5L, 4L));
        when(fieldMapper.selectCount(any())).thenReturn(0L);
        ResourceAttributeFieldUpsertRequest request = createRequest(5L);
        request.setId(21L);
        request.setFieldCode("WEIGHT");
        request.setFieldName("重量");
        request.setFieldType("DECIMAL");
        request.setIsRequired(1);
        request.setSortOrder(9);

        service.update(request, "k");

        verify(companyScopeResolver).assertWritable(2L, 4L);
        ArgumentCaptor<ResourceAttributeField> patchCaptor = ArgumentCaptor.forClass(ResourceAttributeField.class);
        verify(txService).update(eq(4L), eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceAttributeField patch = patchCaptor.getValue();
        assertEquals(21L, patch.getId());
        assertEquals(5L, patch.getTemplateId());
        assertEquals("WEIGHT", patch.getFieldCode());
        assertEquals("重量", patch.getFieldName());
        assertEquals(ResourceAttributeConstants.FIELD_TYPE_DECIMAL, patch.getFieldType());
        assertEquals(1, patch.getIsRequired());
        assertEquals(1, patch.getIsVisible());
        assertEquals(9, patch.getSortOrder());
        assertEquals(ResourceAttributeConstants.STATUS_DISABLED, patch.getStatus());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);
        ResourceAttributeFieldUpsertRequest request = createRequest(5L);
        request.setId(21L);

        service.update(request, "k");

        verify(fieldMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 状态切换

    @Test
    void changeStatus_rejectsSameStatus() {
        ResourceAttributeField current = field(30L, 5L, ResourceAttributeConstants.STATUS_ACTIVE);
        when(fieldMapper.selectById(30L)).thenReturn(current);
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(30L, statusRequest("ACTIVE"), "k"));

        assertTrue(ex.getMessage().contains("属性字段状态不能从 ACTIVE 变更为 ACTIVE"));
    }

    @Test
    void changeStatus_rejectsUnsupportedTargetStatus() {
        when(fieldMapper.selectById(30L)).thenReturn(field(30L, 5L, ResourceAttributeConstants.STATUS_ACTIVE));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(30L, statusRequest("DRAFT"), "k"));

        assertTrue(ex.getMessage().contains("属性字段目标状态不正确：DRAFT"));
    }

    @Test
    void changeStatus_disablesActiveField() {
        ResourceAttributeField current = field(31L, 5L, ResourceAttributeConstants.STATUS_ACTIVE);
        when(fieldMapper.selectById(31L)).thenReturn(current);
        when(templateMapper.selectById(5L)).thenReturn(template(5L, null));
        ResourceStatusRequest request = statusRequest("DISABLED");
        request.setChangeReason("停用字段");

        service.changeStatus(31L, request, "k");

        ArgumentCaptor<ResourceAttributeField> patchCaptor = ArgumentCaptor.forClass(ResourceAttributeField.class);
        verify(txService).transition(isNull(), eq(current), patchCaptor.capture(), eq("停用字段"),
                eq(operator), eq("k"), anyString());
        assertEquals(ResourceAttributeConstants.STATUS_DISABLED, patchCaptor.getValue().getStatus());
        assertEquals(31L, patchCaptor.getValue().getId());
    }

    @Test
    void changeStatus_reactivatesCompanyFieldAfterWritableCheck() {
        ResourceAttributeField current = field(32L, 6L, ResourceAttributeConstants.STATUS_DISABLED);
        when(fieldMapper.selectById(32L)).thenReturn(current);
        when(templateMapper.selectById(6L)).thenReturn(template(6L, 4L));

        service.changeStatus(32L, statusRequest("ACTIVE"), "k");

        verify(companyScopeResolver).assertWritable(2L, 4L);
        verify(txService).transition(eq(4L), eq(current), any(), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        service.changeStatus(32L, statusRequest("DISABLED"), "k");

        verify(fieldMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), any(), any(), any(), any(), anyString(), anyString());
    }
}
