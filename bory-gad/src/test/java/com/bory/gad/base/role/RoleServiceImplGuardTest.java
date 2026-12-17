package com.bory.gad.base.role;

import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.BaseTestSupport;
import com.bory.gad.base.role.constants.RoleConstants;
import com.bory.gad.base.role.domain.GadRole;
import com.bory.gad.base.role.domain.GadRoleDataScope;
import com.bory.gad.base.role.domain.GadRolePermission;
import com.bory.gad.base.role.dto.RoleDataScopeRequest;
import com.bory.gad.base.role.dto.RolePermissionAssignRequest;
import com.bory.gad.base.role.dto.RolePermissionItem;
import com.bory.gad.base.role.dto.RoleUpsertRequest;
import com.bory.gad.base.role.mapper.GadRoleDataScopeMapper;
import com.bory.gad.base.role.mapper.GadRoleMapper;
import com.bory.gad.base.role.mapper.GadRolePermissionMapper;
import com.bory.gad.base.role.service.impl.GadRoleServiceImpl;
import com.bory.gad.base.role.service.impl.RoleTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * GAD 角色：编码唯一、角色编码不可修改、系统预置角色仅可改名称与说明且不可停用、
 * 权限编码格式校验与按 permissionCode 去重、数据范围级别/模式白名单与 upsert。
 */
class RoleServiceImplGuardTest extends BaseGuardTestBase {

    private RoleTxService txService;

    private GadRoleMapper roleMapper;

    private GadRolePermissionMapper permissionMapper;

    private GadRoleDataScopeMapper dataScopeMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private GadRoleServiceImpl service;

    @BeforeAll
    static void initTables() {
        BaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(RoleTxService.class);
        roleMapper = mock(GadRoleMapper.class);
        permissionMapper = mock(GadRolePermissionMapper.class);
        dataScopeMapper = mock(GadRoleDataScopeMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new GadRoleServiceImpl(txService, roleMapper, permissionMapper, dataScopeMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private GadRole role(long id, String status, int isSystem) {
        GadRole role = new GadRole();
        role.setId(id);
        role.setRoleCode("GAD_ADMIN");
        role.setRoleName("行政管理员");
        role.setRoleCategory("ADMIN");
        role.setDescription("原说明");
        role.setSourceType(RoleConstants.SOURCE_GAD);
        role.setIsSystem(isSystem);
        role.setStatus(status);
        return role;
    }

    private RoleUpsertRequest createRequest() {
        RoleUpsertRequest request = new RoleUpsertRequest();
        request.setCompanyId(1L);
        request.setRoleCode("DISPATCHER");
        request.setRoleName("调度员");
        request.setRoleCategory("OPERATION");
        request.setDescription("行政调度角色");
        return request;
    }

    private RolePermissionItem item(String permissionCode, String domain, String function, String action) {
        RolePermissionItem item = new RolePermissionItem();
        item.setPermissionCode(permissionCode);
        item.setDomainCode(domain);
        item.setFunctionCode(function);
        item.setActionCode(action);
        item.setPermissionName(permissionCode);
        return item;
    }

    private RoleDataScopeRequest scopeRequest(String domain, String level, String mode) {
        RoleDataScopeRequest request = new RoleDataScopeRequest();
        request.setDomainCode(domain);
        request.setScopeLevel(level);
        request.setScopeMode(mode);
        request.setScopeConfig("{\"deptIds\":[1,2]}");
        return request;
    }

    @Test
    void create_rejectsDuplicateRoleCode() {
        when(roleMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("GAD角色编码已存在"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsBlankRoleCode() {
        RoleUpsertRequest request = createRequest();
        request.setRoleCode("   ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("角色编码不能为空"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_createsActiveRoleWithDefaults() {
        when(roleMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(eq(1L), any(GadRole.class), eq(operator), eq("k"), anyString())).thenReturn(66L);

        String result = service.create(createRequest(), "k");

        assertEquals("66", result);
        ArgumentCaptor<GadRole> captor = ArgumentCaptor.forClass(GadRole.class);
        verify(txService).create(eq(1L), captor.capture(), eq(operator), eq("k"), anyString());
        GadRole saved = captor.getValue();
        assertEquals("DISPATCHER", saved.getRoleCode());
        assertEquals("调度员", saved.getRoleName());
        assertEquals(RoleConstants.SOURCE_GAD, saved.getSourceType());
        assertEquals(0, saved.getIsSystem());
        assertEquals(RoleConstants.STATUS_ACTIVE, saved.getStatus());
    }

    @Test
    void update_rejectsRoleCodeChange() {
        when(txService.selectById(20L)).thenReturn(role(20L, RoleConstants.STATUS_ACTIVE, 0));
        RoleUpsertRequest request = createRequest();
        request.setId(20L);
        request.setRoleCode("NEW_CODE");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("角色编码不可修改"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_systemRoleRejectsCategoryChangeAndKeepsCategory() {
        GadRole current = role(20L, RoleConstants.STATUS_ACTIVE, 1);
        when(txService.selectById(20L)).thenReturn(current);
        RoleUpsertRequest reject = createRequest();
        reject.setId(20L);
        reject.setRoleCode(current.getRoleCode());
        reject.setRoleCategory("OPERATION");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(reject, "k"));

        assertTrue(ex.getMessage().contains("系统预置角色只能修改角色名称和说明"));
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());

        RoleUpsertRequest ok = createRequest();
        ok.setId(20L);
        ok.setRoleCode(current.getRoleCode());
        ok.setRoleCategory("ADMIN");
        ok.setRoleName("行政管理员V2");
        ok.setDescription("新说明");

        service.update(ok, "k");

        ArgumentCaptor<GadRole> patchCaptor = ArgumentCaptor.forClass(GadRole.class);
        verify(txService).update(eq(1L), eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        GadRole patch = patchCaptor.getValue();
        assertEquals("行政管理员V2", patch.getRoleName());
        assertEquals("ADMIN", patch.getRoleCategory());
        assertEquals("新说明", patch.getDescription());
        assertEquals(2L, patch.getUpdatedBy());
        assertNotNull(patch.getUpdatedAt());
        assertNull(patch.getStatus());
    }

    @Test
    void disable_rejectsSystemRole() {
        when(txService.selectById(20L)).thenReturn(role(20L, RoleConstants.STATUS_ACTIVE, 1));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.disable(1L, 20L, "岗位撤销", "k"));

        assertTrue(ex.getMessage().contains("系统预置角色不能停用"));
        verify(txService, never()).toggle(any(), any(), any(), anyString(), any(), any(), anyString(), anyString());
    }

    @Test
    void enable_and_disable_toggleStatus() {
        GadRole disabled = role(21L, RoleConstants.STATUS_DISABLED, 0);
        when(txService.selectById(21L)).thenReturn(disabled);

        service.enable(1L, 21L, "恢复使用", "k");

        ArgumentCaptor<GadRole> enableCaptor = ArgumentCaptor.forClass(GadRole.class);
        verify(txService).toggle(eq(1L), eq(disabled), enableCaptor.capture(), eq(RoleConstants.ACTION_ENABLE),
                eq("恢复使用"), eq(operator), eq("k"), anyString());
        assertEquals(RoleConstants.STATUS_ACTIVE, enableCaptor.getValue().getStatus());
        assertEquals(2L, enableCaptor.getValue().getUpdatedBy());

        GadRole active = role(22L, RoleConstants.STATUS_ACTIVE, 0);
        when(txService.selectById(22L)).thenReturn(active);

        service.disable(1L, 22L, null, "k");

        ArgumentCaptor<GadRole> disableCaptor = ArgumentCaptor.forClass(GadRole.class);
        verify(txService).toggle(eq(1L), eq(active), disableCaptor.capture(), eq(RoleConstants.ACTION_DISABLE),
                isNull(), eq(operator), eq("k"), anyString());
        assertEquals(RoleConstants.STATUS_DISABLED, disableCaptor.getValue().getStatus());
    }

    @Test
    void assignPermissions_rejectsInvalidPermissionFormat() {
        when(txService.selectById(20L)).thenReturn(role(20L, RoleConstants.STATUS_ACTIVE, 0));
        RolePermissionAssignRequest request = new RolePermissionAssignRequest();
        request.setItems(List.of(item("Bad_Code", "base", "role", "list")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.assignPermissions(1L, 20L, request, "k"));

        assertTrue(ex.getMessage().contains("权限编码格式非法：Bad_Code"));
        verify(txService, never()).assignPermissions(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void assignPermissions_rejectsEmptyItems() {
        when(txService.selectById(20L)).thenReturn(role(20L, RoleConstants.STATUS_ACTIVE, 0));
        RolePermissionAssignRequest request = new RolePermissionAssignRequest();
        request.setItems(List.of());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.assignPermissions(1L, 20L, request, "k"));

        assertTrue(ex.getMessage().contains("请至少配置一项权限"));
        verify(txService, never()).assignPermissions(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void assignPermissions_dedupesAndDelegates() {
        when(txService.selectById(20L)).thenReturn(role(20L, RoleConstants.STATUS_ACTIVE, 0));
        RolePermissionAssignRequest request = new RolePermissionAssignRequest();
        request.setItems(List.of(
                item("gad:base:role:list", "base", "role", "list"),
                item("gad:base:role:list", "base", "role", "list"),
                item("gad:base:role:query", "base", "role", "query")));
        when(txService.assignPermissions(eq(1L), eq(20L), anyList(), eq(operator), eq("k"), anyString()))
                .thenReturn(2);

        Integer result = service.assignPermissions(1L, 20L, request, "k");

        assertEquals(2, result.intValue());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<GadRolePermission>> rowsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).assignPermissions(eq(1L), eq(20L), rowsCaptor.capture(), eq(operator), eq("k"),
                anyString());
        List<GadRolePermission> rows = rowsCaptor.getValue();
        assertEquals(2, rows.size());
        assertEquals("gad:base:role:list", rows.get(0).getPermissionCode());
        assertEquals("gad:base:role:query", rows.get(1).getPermissionCode());
        assertEquals(20L, rows.get(0).getRoleId());
        assertEquals("base", rows.get(0).getDomainCode());
    }

    @Test
    void setDataScope_rejectsInvalidLevelAndMode() {
        when(txService.selectById(20L)).thenReturn(role(20L, RoleConstants.STATUS_ACTIVE, 0));

        ServiceException exLevel = assertThrows(ServiceException.class,
                () -> service.setDataScope(1L, 20L, scopeRequest("base", "L9", "ALL"), "k"));
        assertTrue(exLevel.getMessage().contains("数据范围级别仅支持 L0/L1/L2/L3/L4"));

        ServiceException exMode = assertThrows(ServiceException.class,
                () -> service.setDataScope(1L, 20L, scopeRequest("base", "L1", "DEPT"), "k"));
        assertTrue(exMode.getMessage().contains("数据范围模式仅支持 ALL/ASSIGNED/SELF"));

        verify(txService, never()).setDataScope(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void setDataScope_upsertsNewAndExisting() {
        when(txService.selectById(20L)).thenReturn(role(20L, RoleConstants.STATUS_ACTIVE, 0));
        when(dataScopeMapper.selectOne(any())).thenReturn(null);

        service.setDataScope(1L, 20L, scopeRequest("base", "L2", "ASSIGNED"), "k");

        ArgumentCaptor<GadRoleDataScope> newCaptor = ArgumentCaptor.forClass(GadRoleDataScope.class);
        verify(txService).setDataScope(eq(1L), eq(20L), isNull(), newCaptor.capture(), eq(operator), eq("k"),
                anyString());
        GadRoleDataScope inserted = newCaptor.getValue();
        assertEquals("base", inserted.getDomainCode());
        assertEquals("L2", inserted.getScopeLevel());
        assertEquals("ASSIGNED", inserted.getScopeMode());
        assertEquals(1, inserted.getIsEnabled());
        assertNull(inserted.getId());

        GadRoleDataScope existing = new GadRoleDataScope();
        existing.setId(300L);
        existing.setRoleId(20L);
        existing.setDomainCode("base");
        existing.setScopeLevel("L1");
        existing.setScopeMode("ALL");
        when(dataScopeMapper.selectOne(any())).thenReturn(existing);

        service.setDataScope(1L, 20L, scopeRequest("base", "L3", "SELF"), "k");

        ArgumentCaptor<GadRoleDataScope> existCaptor = ArgumentCaptor.forClass(GadRoleDataScope.class);
        verify(txService).setDataScope(eq(1L), eq(20L), eq(existing), existCaptor.capture(), eq(operator),
                eq("k"), anyString());
        GadRoleDataScope patch = existCaptor.getValue();
        assertNull(patch.getIsEnabled());
        assertEquals("L3", patch.getScopeLevel());
        assertEquals("SELF", patch.getScopeMode());
    }
}
