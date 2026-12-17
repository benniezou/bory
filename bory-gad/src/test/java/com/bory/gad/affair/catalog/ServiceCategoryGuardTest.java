package com.bory.gad.affair.catalog;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.AffairTestSupport;
import com.bory.gad.affair.catalog.constants.ServiceCatalogConstants;
import com.bory.gad.affair.catalog.domain.ServiceCategory;
import com.bory.gad.affair.catalog.dto.ServiceCategoryUpsertRequest;
import com.bory.gad.affair.catalog.mapper.ServiceCategoryMapper;
import com.bory.gad.affair.catalog.service.impl.ServiceCategoryServiceImpl;
import com.bory.gad.affair.catalog.service.impl.ServiceCategoryTxService;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政服务分类：编码唯一、路径由服务端生成、上级不可选自己/不可成环、
 * 启停 CAS 与同状态拦截。
 */
class ServiceCategoryGuardTest extends BaseGuardTestBase {

    private ServiceCategoryTxService txService;

    private ServiceCategoryMapper categoryMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ServiceCategoryServiceImpl service;

    @BeforeAll
    static void initTables() {
        AffairTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(ServiceCategoryTxService.class);
        categoryMapper = mock(ServiceCategoryMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ServiceCategoryServiceImpl(txService, categoryMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private ServiceCategoryUpsertRequest createRequest() {
        ServiceCategoryUpsertRequest request = new ServiceCategoryUpsertRequest();
        request.setCompanyId(1L);
        request.setCategoryCode("ADMIN_SERVICE");
        request.setCategoryName("行政服务");
        return request;
    }

    private ServiceCategory category(long id, Long parentId, String path, String status) {
        ServiceCategory category = new ServiceCategory();
        category.setId(id);
        category.setCompanyId(1L);
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("分类" + id);
        category.setParentId(parentId);
        category.setCategoryPath(path);
        category.setStatus(status);
        return category;
    }

    @Test
    void create_rejectsDuplicateCode() {
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("分类编码已存在"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesRootPathAndDelegates() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(ServiceCategory.class), eq(operator), eq("k"), anyString())).thenReturn(42L);

        String result = service.create(createRequest(), "k");

        assertEquals("42", result);
        ArgumentCaptor<ServiceCategory> captor = ArgumentCaptor.forClass(ServiceCategory.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ServiceCategory saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("ADMIN_SERVICE", saved.getCategoryCode());
        assertEquals(ServiceCatalogConstants.STATUS_ACTIVE, saved.getStatus());
        assertEquals(0, saved.getSortOrder());
        assertNotNull(saved.getId());
        assertEquals("/" + saved.getId(), saved.getCategoryPath());
    }

    @Test
    void update_rejectsSelfAsParent() {
        ServiceCategory current = category(10L, null, "/10", ServiceCatalogConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 10L)).thenReturn(current);
        ServiceCategoryUpsertRequest request = createRequest();
        request.setId(10L);
        request.setParentId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("上级分类不能选择自己"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsParentCycle() {
        ServiceCategory current = category(20L, null, "/20", ServiceCatalogConstants.STATUS_ACTIVE);
        ServiceCategory parent = category(30L, 20L, "/30", ServiceCatalogConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);
        when(txService.selectInCompany(1L, 30L)).thenReturn(parent);
        ServiceCategoryUpsertRequest request = createRequest();
        request.setId(20L);
        request.setParentId(30L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("上级分类不能形成循环"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_recomputesPathAndKeepsStatus() {
        ServiceCategory current = category(20L, null, "/20", ServiceCatalogConstants.STATUS_ACTIVE);
        ServiceCategory parent = category(5L, 100L, "/100/5", ServiceCatalogConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);
        when(txService.selectInCompany(1L, 5L)).thenReturn(parent);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        ServiceCategoryUpsertRequest request = createRequest();
        request.setId(20L);
        request.setParentId(5L);
        request.setCategoryCode("NEW_CODE");
        request.setCategoryName("新分类名称");
        request.setStatus(ServiceCatalogConstants.STATUS_INACTIVE);

        service.update(request, "k");

        ArgumentCaptor<ServiceCategory> patchCaptor = ArgumentCaptor.forClass(ServiceCategory.class);
        verify(txService).update(eq(1L), eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        ServiceCategory patch = patchCaptor.getValue();
        assertEquals("NEW_CODE", patch.getCategoryCode());
        assertEquals("新分类名称", patch.getCategoryName());
        assertEquals(5L, patch.getParentId());
        assertEquals("/100/5/20", patch.getCategoryPath());
        assertNull(patch.getStatus());
        assertNotNull(patch.getUpdatedAt());
    }

    @Test
    void enable_rejectsSameStatusAndToggles() {
        ServiceCategory active = category(31L, null, "/31", ServiceCatalogConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 31L)).thenReturn(active);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.enable(1L, 31L, "恢复", "k"));
        assertTrue(ex.getMessage().contains("分类已处于启用状态"));
        verify(txService, never()).toggle(any(), any(), any(), anyString(), any(), any(), anyString(), anyString());

        ServiceCategory activeForDisable = category(32L, null, "/32", ServiceCatalogConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 32L)).thenReturn(activeForDisable);

        service.disable(1L, 32L, "业务调整", "k");

        ArgumentCaptor<ServiceCategory> patchCaptor = ArgumentCaptor.forClass(ServiceCategory.class);
        verify(txService).toggle(eq(1L), eq(activeForDisable), patchCaptor.capture(),
                eq(ServiceCatalogConstants.ACTION_DISABLE), eq("业务调整"), eq(operator), eq("k"), anyString());
        assertEquals(ServiceCatalogConstants.STATUS_INACTIVE, patchCaptor.getValue().getStatus());
        assertNotNull(patchCaptor.getValue().getUpdatedAt());
    }
}
