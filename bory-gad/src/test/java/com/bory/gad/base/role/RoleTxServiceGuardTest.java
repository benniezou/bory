package com.bory.gad.base.role;

import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.BaseTestSupport;
import com.bory.gad.base.role.constants.RoleConstants;
import com.bory.gad.base.role.domain.GadRole;
import com.bory.gad.base.role.domain.GadRoleDataScope;
import com.bory.gad.base.role.domain.GadRolePermission;
import com.bory.gad.base.role.mapper.GadRoleDataScopeMapper;
import com.bory.gad.base.role.mapper.GadRoleMapper;
import com.bory.gad.base.role.mapper.GadRolePermissionMapper;
import com.bory.gad.base.role.service.impl.RoleTxService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 角色写事务：权限整单替换（先删后插）与逐行审计、状态 CAS 成功/冲突、数据范围 CAS 更新。
 */
class RoleTxServiceGuardTest extends BaseGuardTestBase {

    private GadRoleMapper roleMapper;

    private GadRolePermissionMapper permissionMapper;

    private GadRoleDataScopeMapper dataScopeMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private RoleTxService txService;

    @BeforeAll
    static void initTables() {
        BaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        roleMapper = mock(GadRoleMapper.class);
        permissionMapper = mock(GadRolePermissionMapper.class);
        dataScopeMapper = mock(GadRoleDataScopeMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new RoleTxService(roleMapper, permissionMapper, dataScopeMapper, auditTrail,
                idempotencyGuard);
    }

    private GadRolePermission permission(String code) {
        GadRolePermission permission = new GadRolePermission();
        permission.setPermissionCode(code);
        permission.setDomainCode("base");
        permission.setFunctionCode("role");
        permission.setActionCode("list");
        return permission;
    }

    @Test
    void assignPermissions_replacesExistingRows() {
        List<GadRolePermission> rows = Arrays.asList(permission("gad:base:role:list"),
                permission("gad:base:role:query"), permission("gad:base:role:add"));

        int count = txService.assignPermissions(1L, 20L, rows, operator, "k", "fp");

        assertEquals(3, count);
        InOrder order = inOrder(permissionMapper);
        order.verify(permissionMapper).delete(any());
        order.verify(permissionMapper, times(3)).insert(any(GadRolePermission.class));
        for (GadRolePermission row : rows) {
            assertEquals(20L, row.getRoleId());
            assertEquals(2L, row.getCreatedBy());
            assertNotNull(row.getCreatedAt());
        }
        verify(auditTrail).logStatus(1L, RoleConstants.BIZ_TYPE, 20L, StatusLog.DIM_BUSINESS, null, null,
                RoleConstants.ACTION_ASSIGN_PERMISSION, operator, null);
        verify(idempotencyGuard).record(RoleConstants.BIZ_TYPE, "k", "fp", 3L, 1L, 2L);
    }

    @Test
    void toggle_usesCasAndWritesAuditAndIdempotency() {
        GadRole current = new GadRole();
        current.setId(20L);
        current.setStatus(RoleConstants.STATUS_ACTIVE);
        current.setIsSystem(0);
        GadRole patch = new GadRole();
        patch.setStatus(RoleConstants.STATUS_DISABLED);
        when(roleMapper.update(any(GadRole.class), any())).thenReturn(1);

        txService.toggle(1L, current, patch, RoleConstants.ACTION_DISABLE, "调整岗位", operator, "k", "fp");

        ArgumentCaptor<GadRole> patchCaptor = ArgumentCaptor.forClass(GadRole.class);
        verify(roleMapper).update(patchCaptor.capture(), any());
        assertEquals(RoleConstants.STATUS_DISABLED, patchCaptor.getValue().getStatus());
        verify(auditTrail).logStatus(1L, RoleConstants.BIZ_TYPE, 20L, StatusLog.DIM_BUSINESS,
                RoleConstants.STATUS_ACTIVE, RoleConstants.STATUS_DISABLED, RoleConstants.ACTION_DISABLE,
                operator, "调整岗位");
        verify(idempotencyGuard).record(RoleConstants.BIZ_TYPE, "k", "fp", 20L, 1L, 2L);
    }

    @Test
    void toggle_throwsConflictWhenCasMisses() {
        GadRole current = new GadRole();
        current.setId(20L);
        current.setStatus(RoleConstants.STATUS_ACTIVE);
        GadRole patch = new GadRole();
        patch.setStatus(RoleConstants.STATUS_DISABLED);
        when(roleMapper.update(any(GadRole.class), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.toggle(1L, current, patch, RoleConstants.ACTION_DISABLE, null, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD角色已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(), anyString(),
                any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void setDataScope_updatesExistingWithCas() {
        GadRoleDataScope existing = new GadRoleDataScope();
        existing.setId(300L);
        existing.setRoleId(20L);
        existing.setDomainCode("base");
        GadRoleDataScope scope = new GadRoleDataScope();
        scope.setDomainCode("base");
        scope.setScopeLevel("L2");
        scope.setScopeMode("SELF");
        scope.setScopeConfig("{}");
        when(dataScopeMapper.update(any(GadRoleDataScope.class), any())).thenReturn(1);

        txService.setDataScope(1L, 20L, existing, scope, operator, "k", "fp");

        ArgumentCaptor<GadRoleDataScope> captor = ArgumentCaptor.forClass(GadRoleDataScope.class);
        verify(dataScopeMapper).update(captor.capture(), any());
        GadRoleDataScope saved = captor.getValue();
        assertEquals(300L, saved.getId());
        assertEquals(20L, saved.getRoleId());
        assertEquals("L2", saved.getScopeLevel());
        assertEquals(2L, saved.getUpdatedBy());
        assertNotNull(saved.getUpdatedAt());
        verify(dataScopeMapper, never()).insert(any(GadRoleDataScope.class));
        verify(auditTrail).logStatus(1L, RoleConstants.BIZ_TYPE, 20L, StatusLog.DIM_BUSINESS, null, null,
                RoleConstants.ACTION_SET_DATA_SCOPE, operator, null);
        verify(idempotencyGuard).record(RoleConstants.BIZ_TYPE, "k", "fp", 300L, 1L, 2L);
    }
}
