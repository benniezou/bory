package com.bory.gad.resource.category;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryLifecycle;
import com.bory.gad.resource.category.domain.ResourceCategoryVersion;
import com.bory.gad.resource.category.dto.ResourceCategoryQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryRollbackRequest;
import com.bory.gad.resource.category.dto.ResourceCategoryUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.mapper.ResourceCategoryLifecycleMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryVersionMapper;
import com.bory.gad.resource.category.service.impl.ResourceCategoryServiceImpl;
import com.bory.gad.resource.category.service.impl.ResourceCategoryTxService;
import com.bory.gad.resource.category.vo.ResourceCategoryLifecycleVO;
import com.bory.gad.resource.category.vo.ResourceCategoryVO;
import com.bory.gad.resource.category.vo.ResourceCategoryVersionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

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
 * 办公资源分类配置守卫：范围/公司校验、编码唯一、层级上限、父级成环与子公司一致性、
 * 启停状态机、版本快照与回退、幂等重放与查询装配。
 */
class ResourceCategoryGuardTest extends ResourceCategoryGuardTestBase {

    private ResourceCategoryTxService txService;

    private ResourceCategoryMapper categoryMapper;

    private ResourceCategoryVersionMapper versionMapper;

    private ResourceCategoryLifecycleMapper lifecycleMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceCategoryServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceCategoryTxService.class);
        categoryMapper = mock(ResourceCategoryMapper.class);
        versionMapper = mock(ResourceCategoryVersionMapper.class);
        lifecycleMapper = mock(ResourceCategoryLifecycleMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceCategoryServiceImpl(txService, categoryMapper, versionMapper,
                lifecycleMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceCategoryUpsertRequest createRequest() {
        ResourceCategoryUpsertRequest request = new ResourceCategoryUpsertRequest();
        request.setCategoryCode("OFFICE_CHAIR");
        request.setCategoryName("办公椅");
        request.setManagementModes(List.of("INDIVIDUAL", "BATCH"));
        request.setDefaultMode("INDIVIDUAL");
        return request;
    }

    private ResourceCategory category(long id, Long companyId, Long parentId, int level, String path,
                                      String status, int versionNo) {
        ResourceCategory category = new ResourceCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setParentId(parentId);
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("分类" + id);
        category.setCategoryLevel(level);
        category.setCategoryPath(path);
        category.setManagementModes("[\"INDIVIDUAL\",\"BATCH\"]");
        category.setDefaultMode("INDIVIDUAL");
        category.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        category.setStatus(status);
        category.setVersionNo(versionNo);
        category.setSortOrder(1);
        category.setCreatedBy(9L);
        category.setUpdatedBy(9L);
        return category;
    }

    private ResourceStatusRequest statusRequest(String target) {
        ResourceStatusRequest request = new ResourceStatusRequest();
        request.setTargetStatus(target);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsEmptyManagementModes() {
        ResourceCategoryUpsertRequest request = createRequest();
        request.setManagementModes(List.of());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("管理形态不能为空"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsInvalidManagementMode() {
        ResourceCategoryUpsertRequest request = createRequest();
        request.setManagementModes(List.of("INDIVIDUAL", "BAD"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("管理形态不正确：BAD"));
    }

    @Test
    void create_rejectsDefaultModeOutsideModes() {
        ResourceCategoryUpsertRequest request = createRequest();
        request.setDefaultMode("SHARED");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("默认管理形态必须包含在允许形态中"));
    }

    @Test
    void create_rejectsCompanyScopeWithoutCompanyId() {
        ResourceCategoryUpsertRequest request = createRequest();
        request.setScopeType("COMPANY");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("公司级分类必须指定公司ID"));
    }

    @Test
    void create_rejectsDuplicateCode() {
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("分类编码已存在"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_buildsRootCategoryVersionAndLifecycle() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(), any(), any(), eq(operator), eq("k"), anyString())).thenReturn(88L);

        String result = service.create(createRequest(), "k");

        assertEquals("88", result);
        ArgumentCaptor<ResourceCategory> categoryCaptor = ArgumentCaptor.forClass(ResourceCategory.class);
        ArgumentCaptor<ResourceCategoryVersion> versionCaptor = ArgumentCaptor.forClass(ResourceCategoryVersion.class);
        ArgumentCaptor<ResourceCategoryLifecycle> lifecycleCaptor =
                ArgumentCaptor.forClass(ResourceCategoryLifecycle.class);
        verify(txService).create(categoryCaptor.capture(), versionCaptor.capture(),
                lifecycleCaptor.capture(), eq(operator), eq("k"), anyString());

        ResourceCategory saved = categoryCaptor.getValue();
        assertNull(saved.getParentId());
        assertEquals("OFFICE_CHAIR", saved.getCategoryCode());
        assertEquals("办公椅", saved.getCategoryName());
        assertEquals(1, saved.getCategoryLevel());
        assertEquals("/OFFICE_CHAIR", saved.getCategoryPath());
        assertEquals("[\"INDIVIDUAL\",\"BATCH\"]", saved.getManagementModes());
        assertEquals("INDIVIDUAL", saved.getDefaultMode());
        assertEquals(ResourceCategoryConstants.SCOPE_GROUP, saved.getScopeType());
        assertNull(saved.getCompanyId());
        assertEquals(ResourceCategoryConstants.STATUS_DRAFT, saved.getStatus());
        assertEquals(1, saved.getVersionNo());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(2L, saved.getUpdatedBy());

        ResourceCategoryVersion version = versionCaptor.getValue();
        assertEquals(1, version.getVersionNo());
        assertEquals("创建分类", version.getChangeReason());
        assertTrue(version.getConfigSnapshot().contains("\"categoryCode\":\"OFFICE_CHAIR\""));

        ResourceCategoryLifecycle lifecycle = lifecycleCaptor.getValue();
        assertEquals(ResourceCategoryConstants.ACTION_CREATE, lifecycle.getActionType());
        assertNull(lifecycle.getBeforeStatus());
        assertEquals(ResourceCategoryConstants.STATUS_DRAFT, lifecycle.getAfterStatus());
        assertEquals("创建分类", lifecycle.getActionReason());
    }

    @Test
    void create_withParentComputesLevelAndPath() {
        ResourceCategory parent = category(5L, null, null, 2, "/FURNITURE/CHAIR",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(categoryMapper.selectById(5L)).thenReturn(parent);
        when(txService.create(any(), any(), any(), eq(operator), eq("k"), anyString())).thenReturn(99L);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setParentId(5L);

        assertEquals("99", service.create(request, "k"));

        ArgumentCaptor<ResourceCategory> captor = ArgumentCaptor.forClass(ResourceCategory.class);
        verify(txService).create(captor.capture(), any(), any(), eq(operator), eq("k"), anyString());
        assertEquals(3, captor.getValue().getCategoryLevel());
        assertEquals("/FURNITURE/CHAIR/OFFICE_CHAIR", captor.getValue().getCategoryPath());
        assertEquals(5L, captor.getValue().getParentId());
    }

    @Test
    void create_companyScopeChecksWritableAndStoresCompany() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(), any(), any(), eq(operator), eq("k"), anyString())).thenReturn(7L);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setScopeType("company");
        request.setCompanyId(3L);

        assertEquals("7", service.create(request, "k"));

        verify(companyScopeResolver).assertWritable(2L, 3L);
        ArgumentCaptor<ResourceCategory> captor = ArgumentCaptor.forClass(ResourceCategory.class);
        verify(txService).create(captor.capture(), any(), any(), eq(operator), eq("k"), anyString());
        assertEquals(ResourceCategoryConstants.SCOPE_COMPANY, captor.getValue().getScopeType());
        assertEquals(3L, captor.getValue().getCompanyId());
    }

    @Test
    void create_rejectsMissingParent() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setParentId(77L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("父分类不存在"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsLevelExceeded() {
        ResourceCategory parent = category(5L, null, null, 5, "/A/B/C/D/E",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(categoryMapper.selectById(5L)).thenReturn(parent);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setParentId(5L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("分类层级不能超过5级"));
    }

    @Test
    void create_rejectsChildCompanyMismatchWithParent() {
        ResourceCategory parent = category(5L, 8L, null, 1, "/P",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        when(categoryMapper.selectById(5L)).thenReturn(parent);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setParentId(5L);
        request.setScopeType("COMPANY");
        request.setCompanyId(9L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("子分类所属公司必须与父分类一致"));
    }

    @Test
    void create_replaysIdempotentResultBeforeDbLookups() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(77L);

        String result = service.create(createRequest(), "k");

        assertEquals("77", result);
        verify(categoryMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsMissingCategory() {
        ResourceCategoryUpsertRequest request = createRequest();
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("资源分类不存在或无权访问"));
    }

    @Test
    void update_rejectsDisabledCategory() {
        ResourceCategory current = category(10L, null, null, 1, "/CAT-10",
                ResourceCategoryConstants.STATUS_DISABLED, 2);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("已停用的资源分类不可修改，当前状态：DISABLED"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsCompanyChange() {
        ResourceCategory current = category(10L, 1L, null, 1, "/CAT-10",
                ResourceCategoryConstants.STATUS_ACTIVE, 2);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setId(10L);
        request.setScopeType("COMPANY");
        request.setCompanyId(2L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("资源分类所属公司不允许修改"));
    }

    @Test
    void update_rejectsChangingParentWhenChildrenExist() {
        ResourceCategory current = category(10L, null, 5L, 2, "/CAT-5/CAT-10",
                ResourceCategoryConstants.STATUS_ACTIVE, 2);
        when(categoryMapper.selectById(10L)).thenReturn(current);
        when(categoryMapper.selectCount(any())).thenReturn(2L);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setId(10L);
        request.setParentId(6L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("存在子分类不允许调整上级"));
    }

    @Test
    void update_rejectsSelfAsParent() {
        ResourceCategory current = category(20L, null, null, 1, "/CAT-20",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectById(20L)).thenReturn(current);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setId(20L);
        request.setParentId(20L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("父分类不能是当前分类自身"));
    }

    @Test
    void update_rejectsParentCycle() {
        ResourceCategory current = category(20L, null, null, 1, "/CAT-20",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        ResourceCategory parent = category(30L, null, 20L, 2, "/CAT-20/CAT-30",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectById(20L)).thenReturn(current);
        when(categoryMapper.selectById(30L)).thenReturn(parent);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setId(20L);
        request.setParentId(30L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("父分类不能是当前分类的下级分类"));
    }

    @Test
    void update_incrementsVersionAndRecomputesPath() {
        ResourceCategory current = category(20L, null, null, 1, "/CAT-20",
                ResourceCategoryConstants.STATUS_ACTIVE, 2);
        current.setCategoryCode("OLD_CODE");
        ResourceCategory parent = category(5L, null, null, 2, "/ROOT/PARENT",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectById(20L)).thenReturn(current);
        when(categoryMapper.selectById(5L)).thenReturn(parent);
        when(categoryMapper.selectCount(any())).thenReturn(0L);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setId(20L);
        request.setParentId(5L);
        request.setCategoryCode("NEW_CODE");
        request.setCategoryName("新分类名称");

        service.update(request, "k");

        ArgumentCaptor<ResourceCategory> patchCaptor = ArgumentCaptor.forClass(ResourceCategory.class);
        ArgumentCaptor<ResourceCategoryVersion> versionCaptor = ArgumentCaptor.forClass(ResourceCategoryVersion.class);
        verify(txService).update(eq(current), patchCaptor.capture(), versionCaptor.capture(),
                eq(operator), eq("k"), anyString());
        ResourceCategory patch = patchCaptor.getValue();
        assertEquals(20L, patch.getId());
        assertEquals(5L, patch.getParentId());
        assertEquals("NEW_CODE", patch.getCategoryCode());
        assertEquals("新分类名称", patch.getCategoryName());
        assertEquals(3, patch.getCategoryLevel());
        assertEquals("/ROOT/PARENT/NEW_CODE", patch.getCategoryPath());
        assertEquals(3, patch.getVersionNo());
        assertEquals(ResourceCategoryConstants.STATUS_ACTIVE, patch.getStatus());
        assertEquals(2L, patch.getUpdatedBy());

        ResourceCategoryVersion version = versionCaptor.getValue();
        assertEquals(3, version.getVersionNo());
        assertEquals("修改分类配置", version.getChangeReason());
        assertTrue(version.getConfigSnapshot().contains("\"categoryName\":\"新分类名称\""));
    }

    @Test
    void update_replaysIdempotentResultWithoutDbLookups() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(5L);
        ResourceCategoryUpsertRequest request = createRequest();
        request.setId(10L);

        service.update(request, "k");

        verify(categoryMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void changeStatus_rejectsSameStatus() {
        ResourceCategory current = category(31L, null, null, 1, "/CAT-31",
                ResourceCategoryConstants.STATUS_DRAFT, 1);
        when(categoryMapper.selectById(31L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 31L, statusRequest("DRAFT"), "k"));

        assertTrue(ex.getMessage().contains("资源分类状态不能从 DRAFT 变更为 DRAFT"));
    }

    @Test
    void changeStatus_rejectsIllegalTransition() {
        ResourceCategory current = category(31L, null, null, 1, "/CAT-31",
                ResourceCategoryConstants.STATUS_DRAFT, 1);
        when(categoryMapper.selectById(31L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 31L, statusRequest("DISABLED"), "k"));

        assertTrue(ex.getMessage().contains("资源分类状态不允许从 DRAFT 变更为 DISABLED"));
        verify(txService, never()).transition(any(), any(), any(), any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void changeStatus_activatesDraftWithVersionAndLifecycle() {
        ResourceCategory current = category(32L, null, null, 1, "/CAT-32",
                ResourceCategoryConstants.STATUS_DRAFT, 1);
        when(categoryMapper.selectById(32L)).thenReturn(current);

        service.changeStatus(null, 32L, statusRequest("ACTIVE"), "k");

        ArgumentCaptor<ResourceCategory> patchCaptor = ArgumentCaptor.forClass(ResourceCategory.class);
        ArgumentCaptor<ResourceCategoryVersion> versionCaptor = ArgumentCaptor.forClass(ResourceCategoryVersion.class);
        ArgumentCaptor<ResourceCategoryLifecycle> lifecycleCaptor =
                ArgumentCaptor.forClass(ResourceCategoryLifecycle.class);
        verify(txService).transition(eq(current), patchCaptor.capture(), versionCaptor.capture(),
                lifecycleCaptor.capture(), eq(ResourceCategoryConstants.ACTION_ACTIVATE), eq(operator),
                eq("k"), anyString());
        assertEquals(ResourceCategoryConstants.STATUS_ACTIVE, patchCaptor.getValue().getStatus());
        assertEquals(2, patchCaptor.getValue().getVersionNo());
        assertEquals(2, versionCaptor.getValue().getVersionNo());
        assertEquals("启用分类", versionCaptor.getValue().getChangeReason());
        ResourceCategoryLifecycle lifecycle = lifecycleCaptor.getValue();
        assertEquals(ResourceCategoryConstants.ACTION_ACTIVATE, lifecycle.getActionType());
        assertEquals(ResourceCategoryConstants.STATUS_DRAFT, lifecycle.getBeforeStatus());
        assertEquals(ResourceCategoryConstants.STATUS_ACTIVE, lifecycle.getAfterStatus());
        assertEquals("启用分类", lifecycle.getActionReason());
    }

    @Test
    void changeStatus_disablesActiveWithCustomReasonAndImpactSnapshot() {
        ResourceCategory current = category(33L, null, null, 1, "/CAT-33",
                ResourceCategoryConstants.STATUS_ACTIVE, 2);
        when(categoryMapper.selectById(33L)).thenReturn(current);
        ResourceStatusRequest request = statusRequest("disabled");
        request.setChangeReason("盘点停用");
        request.setImpactSnapshot("{\"activeResources\":1}");

        service.changeStatus(null, 33L, request, "k");

        ArgumentCaptor<ResourceCategoryLifecycle> lifecycleCaptor =
                ArgumentCaptor.forClass(ResourceCategoryLifecycle.class);
        verify(txService).transition(eq(current), any(), any(), lifecycleCaptor.capture(),
                eq(ResourceCategoryConstants.ACTION_DISABLE), eq(operator), eq("k"), anyString());
        assertEquals(ResourceCategoryConstants.STATUS_DISABLED, lifecycleCaptor.getValue().getAfterStatus());
        assertEquals("盘点停用", lifecycleCaptor.getValue().getActionReason());
        assertEquals("{\"activeResources\":1}", lifecycleCaptor.getValue().getImpactSnapshot());
    }

    @Test
    void changeStatus_reactivatesDisabled() {
        ResourceCategory current = category(34L, null, null, 1, "/CAT-34",
                ResourceCategoryConstants.STATUS_DISABLED, 2);
        when(categoryMapper.selectById(34L)).thenReturn(current);

        service.changeStatus(null, 34L, statusRequest("ACTIVE"), "k");

        ArgumentCaptor<ResourceCategoryLifecycle> lifecycleCaptor =
                ArgumentCaptor.forClass(ResourceCategoryLifecycle.class);
        verify(txService).transition(eq(current), any(), any(), lifecycleCaptor.capture(),
                eq(ResourceCategoryConstants.ACTION_REACTIVATE), eq(operator), eq("k"), anyString());
        assertEquals(ResourceCategoryConstants.STATUS_DISABLED, lifecycleCaptor.getValue().getBeforeStatus());
        assertEquals("重新启用分类", lifecycleCaptor.getValue().getActionReason());
    }

    @Test
    void changeStatus_rejectsCompanyCategoryWithoutCompanyId() {
        ResourceCategory current = category(35L, 1L, null, 1, "/CAT-35",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectById(35L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(null, 35L, statusRequest("DISABLED"), "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void changeStatus_rejectsCompanyMismatch() {
        ResourceCategory current = category(36L, 1L, null, 1, "/CAT-36",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectById(36L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(9L, 36L, statusRequest("DISABLED"), "k"));

        assertTrue(ex.getMessage().contains("资源分类不存在或无权访问"));
    }

    @Test
    void changeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        service.changeStatus(null, 36L, statusRequest("ACTIVE"), "k");

        verify(categoryMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), any(), any(), any(), anyString(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 版本回退

    private ResourceCategoryRollbackRequest rollbackRequest(Integer targetVersionNo) {
        ResourceCategoryRollbackRequest request = new ResourceCategoryRollbackRequest();
        request.setTargetVersionNo(targetVersionNo);
        request.setActionReason("回退到初始配置");
        return request;
    }

    @Test
    void rollback_rejectsCurrentVersion() {
        ResourceCategory current = category(40L, null, null, 1, "/CAT-40",
                ResourceCategoryConstants.STATUS_ACTIVE, 3);
        when(categoryMapper.selectById(40L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.rollback(null, 40L, rollbackRequest(3), "k"));

        assertTrue(ex.getMessage().contains("回退目标版本不能是当前版本"));
    }

    @Test
    void rollback_rejectsFutureVersion() {
        ResourceCategory current = category(40L, null, null, 1, "/CAT-40",
                ResourceCategoryConstants.STATUS_ACTIVE, 3);
        when(categoryMapper.selectById(40L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.rollback(null, 40L, rollbackRequest(5), "k"));

        assertTrue(ex.getMessage().contains("回退目标版本不存在"));
    }

    @Test
    void rollback_rejectsMissingVersionRow() {
        ResourceCategory current = category(40L, null, null, 1, "/CAT-40",
                ResourceCategoryConstants.STATUS_ACTIVE, 3);
        when(categoryMapper.selectById(40L)).thenReturn(current);
        when(versionMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.rollback(null, 40L, rollbackRequest(1), "k"));

        assertTrue(ex.getMessage().contains("分类版本不存在或无权访问"));
    }

    @Test
    void rollback_rejectsInvalidSnapshotJson() {
        ResourceCategory current = category(40L, null, null, 1, "/CAT-40",
                ResourceCategoryConstants.STATUS_ACTIVE, 3);
        ResourceCategoryVersion target = new ResourceCategoryVersion();
        target.setVersionNo(1);
        target.setConfigSnapshot("not-json");
        when(categoryMapper.selectById(40L)).thenReturn(current);
        when(versionMapper.selectOne(any())).thenReturn(target);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.rollback(null, 40L, rollbackRequest(1), "k"));

        assertTrue(ex.getMessage().contains("分类版本快照格式不正确"));
    }

    @Test
    void rollback_rejectsSnapshotDefaultModeNotAllowed() {
        ResourceCategory current = category(40L, null, null, 1, "/CAT-40",
                ResourceCategoryConstants.STATUS_ACTIVE, 3);
        ResourceCategoryVersion target = new ResourceCategoryVersion();
        target.setVersionNo(1);
        target.setConfigSnapshot("{\"categoryName\":\"旧名称\",\"managementModes\":[\"INDIVIDUAL\"],"
                + "\"defaultMode\":\"BATCH\",\"scopeType\":\"GROUP\"}");
        when(categoryMapper.selectById(40L)).thenReturn(current);
        when(versionMapper.selectOne(any())).thenReturn(target);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.rollback(null, 40L, rollbackRequest(1), "k"));

        assertTrue(ex.getMessage().contains("回退快照中的默认管理形态必须包含在允许形态中"));
    }

    @Test
    void rollback_rejectsCompanySnapshotMissingCompanyId() {
        ResourceCategory current = category(41L, 1L, null, 1, "/CAT-41",
                ResourceCategoryConstants.STATUS_ACTIVE, 3);
        ResourceCategoryVersion target = new ResourceCategoryVersion();
        target.setVersionNo(1);
        target.setConfigSnapshot("{\"categoryName\":\"旧名称\",\"managementModes\":[\"INDIVIDUAL\"],"
                + "\"defaultMode\":\"INDIVIDUAL\",\"scopeType\":\"COMPANY\"}");
        when(categoryMapper.selectById(41L)).thenReturn(current);
        when(versionMapper.selectOne(any())).thenReturn(target);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.rollback(1L, 41L, rollbackRequest(1), "k"));

        assertTrue(ex.getMessage().contains("回退快照中的公司级分类缺少公司ID"));
    }

    @Test
    void rollback_restoresSnapshotWithNewVersionAndLifecycle() {
        ResourceCategory current = category(42L, null, null, 1, "/OLD",
                ResourceCategoryConstants.STATUS_ACTIVE, 2);
        current.setCategoryName("当前名称");
        current.setCategoryCode("OLD");
        current.setDefaultMode("BATCH");
        current.setSortOrder(1);
        ResourceCategoryVersion target = new ResourceCategoryVersion();
        target.setVersionNo(1);
        target.setConfigSnapshot("{\"categoryName\":\"旧名称\",\"managementModes\":[\"INDIVIDUAL\",\"SHARED\"],"
                + "\"defaultMode\":\"SHARED\",\"description\":\"旧说明\",\"scopeType\":\"GROUP\","
                + "\"companyId\":null,\"sortOrder\":4}");
        when(categoryMapper.selectById(42L)).thenReturn(current);
        when(versionMapper.selectOne(any())).thenReturn(target);

        service.rollback(null, 42L, rollbackRequest(1), "k");

        ArgumentCaptor<ResourceCategory> patchCaptor = ArgumentCaptor.forClass(ResourceCategory.class);
        ArgumentCaptor<ResourceCategoryVersion> versionCaptor = ArgumentCaptor.forClass(ResourceCategoryVersion.class);
        ArgumentCaptor<ResourceCategoryLifecycle> lifecycleCaptor =
                ArgumentCaptor.forClass(ResourceCategoryLifecycle.class);
        verify(txService).rollback(eq(current), patchCaptor.capture(), versionCaptor.capture(),
                lifecycleCaptor.capture(), eq(operator), eq("k"), anyString());

        ResourceCategory patch = patchCaptor.getValue();
        assertEquals("旧名称", patch.getCategoryName());
        assertEquals("[\"INDIVIDUAL\",\"SHARED\"]", patch.getManagementModes());
        assertEquals("SHARED", patch.getDefaultMode());
        assertEquals("旧说明", patch.getDescription());
        assertEquals(ResourceCategoryConstants.SCOPE_GROUP, patch.getScopeType());
        assertNull(patch.getCompanyId());
        assertEquals(4, patch.getSortOrder());
        assertEquals(ResourceCategoryConstants.STATUS_ACTIVE, patch.getStatus());
        assertEquals(3, patch.getVersionNo());
        assertEquals(2L, patch.getUpdatedBy());

        assertEquals(3, versionCaptor.getValue().getVersionNo());
        assertEquals("回退到初始配置", versionCaptor.getValue().getChangeReason());
        ResourceCategoryLifecycle lifecycle = lifecycleCaptor.getValue();
        assertEquals(ResourceCategoryConstants.ACTION_ROLLBACK, lifecycle.getActionType());
        assertEquals(ResourceCategoryConstants.STATUS_ACTIVE, lifecycle.getBeforeStatus());
        assertEquals(ResourceCategoryConstants.STATUS_ACTIVE, lifecycle.getAfterStatus());
        assertEquals("回退到初始配置", lifecycle.getActionReason());
    }

    @Test
    void rollback_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        service.rollback(null, 42L, rollbackRequest(1), "k");

        verify(categoryMapper, never()).selectById(any());
        verify(txService, never()).rollback(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_mapsRecordsToVo() {
        ResourceCategory row = category(50L, null, null, 1, "/CAT-50",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        row.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        Page<ResourceCategory> source = new Page<>(1, 10);
        source.setRecords(List.of(row));
        source.setTotal(1L);
        when(categoryMapper.selectPage(any(Page.class), any())).thenReturn(source);
        ResourceCategoryQuery query = new ResourceCategoryQuery();
        query.setCompanyId(3L);
        query.setKeyword("分类");

        var result = service.page(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        ResourceCategoryVO vo = result.getRecords().get(0);
        assertEquals("50", vo.getId());
        assertEquals("CAT-50", vo.getCategoryCode());
        assertEquals("2026-01-02 03:04:05", vo.getCreatedAt());
        assertNull(vo.getCompanyId());
    }

    @Test
    void detail_rejectsMissingCategory() {
        when(categoryMapper.selectById(60L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(null, 60L));

        assertTrue(ex.getMessage().contains("资源分类不存在或无权访问"));
    }

    @Test
    void detail_mapsCategoryFields() {
        ResourceCategory current = category(61L, 2L, 5L, 2, "/ROOT/CAT-61",
                ResourceCategoryConstants.STATUS_ACTIVE, 4);
        current.setUpdatedAt(LocalDateTime.of(2026, 5, 6, 7, 8, 9));
        when(categoryMapper.selectById(61L)).thenReturn(current);

        ResourceCategoryVO vo = service.detail(2L, 61L);

        assertEquals("61", vo.getId());
        assertEquals("5", vo.getParentId());
        assertEquals("2", vo.getCompanyId());
        assertEquals(2, vo.getCategoryLevel());
        assertEquals("/ROOT/CAT-61", vo.getCategoryPath());
        assertEquals("2026-05-06 07:08:09", vo.getUpdatedAt());
        assertEquals("9", vo.getCreatedBy());
    }

    @Test
    void versions_returnsVersionRowsDescending() {
        ResourceCategory current = category(62L, null, null, 1, "/CAT-62",
                ResourceCategoryConstants.STATUS_ACTIVE, 2);
        ResourceCategoryVersion version = new ResourceCategoryVersion();
        version.setId(1001L);
        version.setCategoryId(62L);
        version.setVersionNo(2);
        version.setConfigSnapshot("{\"categoryName\":\"分类62\"}");
        version.setChangeReason("修改分类配置");
        version.setOperatorId(2L);
        version.setOperatedAt(LocalDateTime.of(2026, 2, 3, 4, 5, 6));
        when(categoryMapper.selectById(62L)).thenReturn(current);
        when(versionMapper.selectList(any())).thenReturn(List.of(version));

        List<ResourceCategoryVersionVO> result = service.versions(null, 62L);

        assertEquals(1, result.size());
        ResourceCategoryVersionVO vo = result.get(0);
        assertEquals("1001", vo.getId());
        assertEquals("62", vo.getCategoryId());
        assertEquals(2, vo.getVersionNo());
        assertEquals("2026-02-03 04:05:06", vo.getOperatedAt());
        assertNotNull(vo.getConfigSnapshot());
    }

    @Test
    void versions_handlesNullMapperResult() {
        ResourceCategory current = category(63L, null, null, 1, "/CAT-63",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectById(63L)).thenReturn(current);
        when(versionMapper.selectList(any())).thenReturn(null);

        assertTrue(service.versions(null, 63L).isEmpty());
    }

    @Test
    void lifecycle_returnsLifecycleRows() {
        ResourceCategory current = category(64L, null, null, 1, "/CAT-64",
                ResourceCategoryConstants.STATUS_ACTIVE, 2);
        ResourceCategoryLifecycle lifecycle = new ResourceCategoryLifecycle();
        lifecycle.setId(2001L);
        lifecycle.setCategoryId(64L);
        lifecycle.setVersionNo(2);
        lifecycle.setActionType(ResourceCategoryConstants.ACTION_DISABLE);
        lifecycle.setBeforeStatus(ResourceCategoryConstants.STATUS_ACTIVE);
        lifecycle.setAfterStatus(ResourceCategoryConstants.STATUS_DISABLED);
        lifecycle.setActionReason("停用分类");
        lifecycle.setOperatorId(2L);
        lifecycle.setCreatedAt(LocalDateTime.of(2026, 3, 4, 5, 6, 7));
        when(categoryMapper.selectById(64L)).thenReturn(current);
        when(lifecycleMapper.selectList(any())).thenReturn(List.of(lifecycle));

        List<ResourceCategoryLifecycleVO> result = service.lifecycle(null, 64L);

        assertEquals(1, result.size());
        ResourceCategoryLifecycleVO vo = result.get(0);
        assertEquals("2001", vo.getId());
        assertEquals("64", vo.getCategoryId());
        assertEquals(2, vo.getVersionNo());
        assertEquals(ResourceCategoryConstants.ACTION_DISABLE, vo.getActionType());
        assertEquals("2026-03-04 05:06:07", vo.getCreatedAt());
    }

    @Test
    void lifecycle_handlesNullMapperResult() {
        ResourceCategory current = category(65L, null, null, 1, "/CAT-65",
                ResourceCategoryConstants.STATUS_ACTIVE, 1);
        when(categoryMapper.selectById(65L)).thenReturn(current);
        when(lifecycleMapper.selectList(any())).thenReturn(null);

        assertTrue(service.lifecycle(null, 65L).isEmpty());
    }
}
