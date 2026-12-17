package com.bory.gad.resource.category;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.category.constants.ResourceCategoryConstants;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryLifecycle;
import com.bory.gad.resource.category.domain.ResourceCategoryVersion;
import com.bory.gad.resource.category.mapper.ResourceCategoryLifecycleMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryVersionMapper;
import com.bory.gad.resource.category.service.impl.ResourceCategoryTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分类写事务守卫：主档/版本/生命周期/审计/幂等键同事务落库，唯一键冲突翻译与 CAS 失败拦截。
 */
class ResourceCategoryTxGuardTest extends ResourceCategoryGuardTestBase {

    private static final String BIZ = ResourceCategoryConstants.BIZ_CATEGORY;

    private ResourceCategoryMapper categoryMapper;

    private ResourceCategoryVersionMapper versionMapper;

    private ResourceCategoryLifecycleMapper lifecycleMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceCategoryTxService txService;

    @BeforeEach
    void setUp() {
        categoryMapper = mock(ResourceCategoryMapper.class);
        versionMapper = mock(ResourceCategoryVersionMapper.class);
        lifecycleMapper = mock(ResourceCategoryLifecycleMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceCategoryTxService(categoryMapper, versionMapper, lifecycleMapper,
                auditTrail, idempotencyGuard);
    }

    private ResourceCategory category(long id, Long companyId, String status, int versionNo) {
        ResourceCategory category = new ResourceCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setScopeType(companyId == null ? "GROUP" : "COMPANY");
        category.setStatus(status);
        category.setVersionNo(versionNo);
        return category;
    }

    private ResourceCategoryVersion version(int versionNo, String reason) {
        ResourceCategoryVersion version = new ResourceCategoryVersion();
        version.setVersionNo(versionNo);
        version.setConfigSnapshot("{\"categoryName\":\"分类\"}");
        version.setChangeReason(reason);
        return version;
    }

    private ResourceCategoryLifecycle lifecycle(String action, String before, String after, String reason) {
        ResourceCategoryLifecycle lifecycle = new ResourceCategoryLifecycle();
        lifecycle.setActionType(action);
        lifecycle.setBeforeStatus(before);
        lifecycle.setAfterStatus(after);
        lifecycle.setActionReason(reason);
        return lifecycle;
    }

    @Test
    void create_persistsVersionLifecycleAndIdempotencyForGroupCategory() {
        ResourceCategory category = category(100L, null, ResourceCategoryConstants.STATUS_DRAFT, 1);
        ResourceCategoryVersion version = version(1, ResourceCategoryConstants.DEFAULT_CREATE_REASON);
        ResourceCategoryLifecycle lifecycle = lifecycle(ResourceCategoryConstants.ACTION_CREATE, null,
                ResourceCategoryConstants.STATUS_DRAFT, ResourceCategoryConstants.DEFAULT_CREATE_REASON);

        Long result = txService.create(category, version, lifecycle, operator, "k", "fp");

        assertEquals(100L, result);
        verify(categoryMapper).insert(category);
        verify(versionMapper).insert(version);
        assertEquals(100L, version.getCategoryId());
        assertEquals(1, version.getVersionNo());
        assertEquals(2L, version.getOperatorId());
        assertNotNull(version.getOperatedAt());
        verify(lifecycleMapper).insert(lifecycle);
        assertEquals(100L, lifecycle.getCategoryId());
        assertEquals(1, lifecycle.getVersionNo());
        assertEquals(2L, lifecycle.getOperatorId());
        assertNotNull(lifecycle.getCreatedAt());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(100L), isNull(), eq(2L));
    }

    @Test
    void create_logsStatusAuditForCompanyCategory() {
        ResourceCategory category = category(101L, 3L, ResourceCategoryConstants.STATUS_DRAFT, 1);
        ResourceCategoryVersion version = version(1, ResourceCategoryConstants.DEFAULT_CREATE_REASON);
        ResourceCategoryLifecycle lifecycle = lifecycle(ResourceCategoryConstants.ACTION_CREATE, null,
                ResourceCategoryConstants.STATUS_DRAFT, ResourceCategoryConstants.DEFAULT_CREATE_REASON);

        txService.create(category, version, lifecycle, operator, "k", "fp");

        verify(auditTrail).logStatus(eq(3L), eq(BIZ), eq(101L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(ResourceCategoryConstants.STATUS_DRAFT), eq(ResourceCategoryConstants.ACTION_CREATE),
                eq(operator), eq(ResourceCategoryConstants.DEFAULT_CREATE_REASON));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(101L), eq(3L), eq(2L));
    }

    @Test
    void create_translatesDuplicateCodeException() {
        ResourceCategory category = category(102L, null, ResourceCategoryConstants.STATUS_DRAFT, 1);
        when(categoryMapper.insert(any(ResourceCategory.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(category, version(1, "创建分类"),
                        lifecycle(ResourceCategoryConstants.ACTION_CREATE, null,
                                ResourceCategoryConstants.STATUS_DRAFT, "创建分类"),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("分类编码已存在"));
        verify(versionMapper, never()).insert(any(ResourceCategoryVersion.class));
        verify(lifecycleMapper, never()).insert(any(ResourceCategoryLifecycle.class));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_rejectsStaleVersion() {
        ResourceCategory current = category(10L, 2L, ResourceCategoryConstants.STATUS_ACTIVE, 1);
        ResourceCategory patch = category(10L, 2L, ResourceCategoryConstants.STATUS_ACTIVE, 2);
        when(categoryMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, version(2, "修改分类配置"), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源分类已被他人修改或删除"));
        verify(versionMapper, never()).insert(any(ResourceCategoryVersion.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_persistsVersionAuditAndIdempotency() {
        ResourceCategory current = category(10L, 2L, ResourceCategoryConstants.STATUS_ACTIVE, 1);
        ResourceCategory patch = category(10L, 2L, ResourceCategoryConstants.STATUS_ACTIVE, 2);
        ResourceCategoryVersion version = version(2, ResourceCategoryConstants.DEFAULT_UPDATE_REASON);
        when(categoryMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, version, operator, "k", "fp");

        verify(versionMapper).insert(version);
        assertEquals(10L, version.getCategoryId());
        assertEquals(2, version.getVersionNo());
        verify(auditTrail).logStatus(eq(2L), eq(BIZ), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceCategoryConstants.STATUS_ACTIVE), eq(ResourceCategoryConstants.STATUS_ACTIVE),
                eq(ResourceCategoryConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(10L), eq(2L), eq(2L));
    }

    @Test
    void transition_rejectsStaleVersion() {
        ResourceCategory current = category(11L, null, ResourceCategoryConstants.STATUS_DRAFT, 1);
        ResourceCategory patch = category(11L, null, ResourceCategoryConstants.STATUS_ACTIVE, 2);
        when(categoryMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.transition(current, patch, version(2, "启用分类"),
                        lifecycle(ResourceCategoryConstants.ACTION_ACTIVATE, ResourceCategoryConstants.STATUS_DRAFT,
                                ResourceCategoryConstants.STATUS_ACTIVE, "启用分类"),
                        ResourceCategoryConstants.ACTION_ACTIVATE, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源分类已被他人修改或删除"));
        verify(versionMapper, never()).insert(any(ResourceCategoryVersion.class));
        verify(lifecycleMapper, never()).insert(any(ResourceCategoryLifecycle.class));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void transition_persistsVersionLifecycleAndIdempotency() {
        ResourceCategory current = category(11L, null, ResourceCategoryConstants.STATUS_DRAFT, 1);
        ResourceCategory patch = category(11L, null, ResourceCategoryConstants.STATUS_ACTIVE, 2);
        ResourceCategoryVersion version = version(2, "启用分类");
        ResourceCategoryLifecycle lifecycle = lifecycle(ResourceCategoryConstants.ACTION_ACTIVATE,
                ResourceCategoryConstants.STATUS_DRAFT, ResourceCategoryConstants.STATUS_ACTIVE, "启用分类");
        when(categoryMapper.update(any(), any())).thenReturn(1);

        txService.transition(current, patch, version, lifecycle, ResourceCategoryConstants.ACTION_ACTIVATE,
                operator, "k", "fp");

        verify(versionMapper).insert(version);
        verify(lifecycleMapper).insert(lifecycle);
        assertEquals(11L, lifecycle.getCategoryId());
        assertEquals(2, lifecycle.getVersionNo());
        assertEquals(2L, lifecycle.getOperatorId());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(11L), isNull(), eq(2L));
    }

    @Test
    void rollback_rejectsStaleVersion() {
        ResourceCategory current = category(12L, 2L, ResourceCategoryConstants.STATUS_ACTIVE, 2);
        ResourceCategory patch = category(12L, 2L, ResourceCategoryConstants.STATUS_ACTIVE, 3);
        when(categoryMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.rollback(current, patch, version(3, "回退"), lifecycle(
                        ResourceCategoryConstants.ACTION_ROLLBACK, ResourceCategoryConstants.STATUS_ACTIVE,
                        ResourceCategoryConstants.STATUS_ACTIVE, "回退"), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源分类已被他人修改或删除"));
        verify(versionMapper, never()).insert(any(ResourceCategoryVersion.class));
        verify(lifecycleMapper, never()).insert(any(ResourceCategoryLifecycle.class));
    }

    @Test
    void rollback_persistsVersionLifecycleAuditAndIdempotency() {
        ResourceCategory current = category(12L, 2L, ResourceCategoryConstants.STATUS_ACTIVE, 2);
        ResourceCategory patch = category(12L, 2L, ResourceCategoryConstants.STATUS_ACTIVE, 3);
        ResourceCategoryVersion version = version(3, "回退到初始配置");
        ResourceCategoryLifecycle lifecycle = lifecycle(ResourceCategoryConstants.ACTION_ROLLBACK,
                ResourceCategoryConstants.STATUS_ACTIVE, ResourceCategoryConstants.STATUS_ACTIVE, "回退到初始配置");
        when(categoryMapper.update(any(), any())).thenReturn(1);

        txService.rollback(current, patch, version, lifecycle, operator, "k", "fp");

        verify(versionMapper).insert(version);
        assertEquals(12L, version.getCategoryId());
        assertEquals(3, version.getVersionNo());
        verify(lifecycleMapper).insert(lifecycle);
        assertEquals(12L, lifecycle.getCategoryId());
        assertEquals(3, lifecycle.getVersionNo());
        verify(auditTrail).logStatus(eq(2L), eq(BIZ), eq(12L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceCategoryConstants.STATUS_ACTIVE), eq(ResourceCategoryConstants.STATUS_ACTIVE),
                eq(ResourceCategoryConstants.ACTION_ROLLBACK), eq(operator), eq("回退到初始配置"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(12L), eq(2L), eq(2L));
    }

    @Test
    void transition_truncatesLongAuditReason() {
        ResourceCategory current = category(13L, 5L, ResourceCategoryConstants.STATUS_ACTIVE, 1);
        ResourceCategory patch = category(13L, 5L, ResourceCategoryConstants.STATUS_DISABLED, 2);
        String longReason = "停用原因".repeat(200);
        ResourceCategoryLifecycle lifecycle = lifecycle(ResourceCategoryConstants.ACTION_DISABLE,
                ResourceCategoryConstants.STATUS_ACTIVE, ResourceCategoryConstants.STATUS_DISABLED, longReason);
        when(categoryMapper.update(any(), any())).thenReturn(1);

        txService.transition(current, patch, version(2, longReason), lifecycle,
                ResourceCategoryConstants.ACTION_DISABLE, operator, "k", "fp");

        org.mockito.ArgumentCaptor<String> reasonCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(5L), eq(BIZ), eq(13L), eq(StatusLog.DIM_BUSINESS),
                eq(ResourceCategoryConstants.STATUS_ACTIVE), eq(ResourceCategoryConstants.STATUS_DISABLED),
                eq(ResourceCategoryConstants.ACTION_DISABLE), eq(operator), reasonCaptor.capture());
        assertEquals(500, reasonCaptor.getValue().length());
    }
}
