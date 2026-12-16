package com.bory.web.controller.system.access;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.SysPermissionService;
import com.bory.framework.web.service.TokenService;
import com.bory.system.domain.SysUserRole;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;

/**
 * P4-042：角色状态/标识/数据范围/成员变更必须立即失效相关会话；仅菜单权限变化可原位刷新。
 */
class SysRoleControllerSessionRevocationTest
{
    private ISysRoleService roleService;

    private TokenService tokenService;

    private SysPermissionService permissionService;

    private SysRoleController controller;

    @BeforeEach
    void setUp()
    {
        roleService = mock(ISysRoleService.class);
        tokenService = mock(TokenService.class);
        permissionService = mock(SysPermissionService.class);
        controller = new SysRoleController();
        ReflectionTestUtils.setField(controller, "roleService", roleService);
        ReflectionTestUtils.setField(controller, "tokenService", tokenService);
        ReflectionTestUtils.setField(controller, "permissionService", permissionService);
        ReflectionTestUtils.setField(controller, "userService", mock(ISysUserService.class));
        ReflectionTestUtils.setField(controller, "deptService", mock(ISysDeptService.class));
        loginAs(99L);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void menuOnlyEditRefreshesRolePermissions()
    {
        SysRole oldRole = role(9L, "common", "0");
        when(roleService.selectRoleById(9L)).thenReturn(oldRole);
        SysRole role = role(9L, "common", "0");
        role.setMenuIds(new Long[] { 100L });
        when(roleService.checkRoleNameUnique(role)).thenReturn(true);
        when(roleService.checkRoleKeyUnique(role)).thenReturn(true);
        when(roleService.updateRole(role)).thenReturn(1);

        controller.edit(role);

        verify(tokenService).refreshPermissionByRoleId(9L, permissionService);
        verify(tokenService, never()).delLoginUsersByRoleId(anyLong());
    }

    @Test
    void roleStatusChangeRevokesRoleSessions()
    {
        when(roleService.selectRoleById(9L)).thenReturn(role(9L, "common", "0"));
        SysRole role = role(9L, "common", "1");
        when(roleService.checkRoleNameUnique(role)).thenReturn(true);
        when(roleService.checkRoleKeyUnique(role)).thenReturn(true);
        when(roleService.updateRole(role)).thenReturn(1);

        controller.edit(role);

        verify(tokenService).delLoginUsersByRoleId(9L);
        verify(tokenService, never()).refreshPermissionByRoleId(anyLong(), any());
    }

    @Test
    void roleKeyChangeRevokesRoleSessions()
    {
        when(roleService.selectRoleById(9L)).thenReturn(role(9L, "common", "0"));
        SysRole role = role(9L, "auditor", "0");
        when(roleService.checkRoleNameUnique(role)).thenReturn(true);
        when(roleService.checkRoleKeyUnique(role)).thenReturn(true);
        when(roleService.updateRole(role)).thenReturn(1);

        controller.edit(role);

        verify(tokenService).delLoginUsersByRoleId(9L);
    }

    @Test
    void dataScopeChangeRevokesRoleSessions()
    {
        SysRole role = role(9L, "common", "0");
        when(roleService.authDataScope(role)).thenReturn(1);

        controller.dataScope(role);

        verify(tokenService).delLoginUsersByRoleId(9L);
    }

    @Test
    void unchangedDataScopeKeepsRoleSessions()
    {
        SysRole role = role(9L, "common", "0");
        when(roleService.authDataScope(role)).thenReturn(0);

        controller.dataScope(role);

        verify(tokenService, never()).delLoginUsersByRoleId(anyLong());
    }

    @Test
    void roleStatusEndpointRevokesRoleSessions()
    {
        SysRole role = role(9L, "common", "1");
        when(roleService.updateRoleStatus(role)).thenReturn(1);

        controller.changeStatus(role);

        verify(tokenService).delLoginUsersByRoleId(9L);
    }

    @Test
    void cancelSingleAuthRevokesTargetUser()
    {
        SysUserRole userRole = new SysUserRole();
        userRole.setUserId(2L);
        userRole.setRoleId(9L);
        when(roleService.deleteAuthUser(userRole)).thenReturn(1);

        controller.cancelAuthUser(userRole);

        verify(tokenService).delLoginUserByUserId(2L);
    }

    @Test
    void cancelAllAuthRevokesEveryUser()
    {
        when(roleService.deleteAuthUsers(eq(9L), any(Long[].class))).thenReturn(2);

        controller.cancelAuthUserAll(9L, new Long[] { 2L, 3L });

        verify(tokenService).delLoginUserByUserId(2L);
        verify(tokenService).delLoginUserByUserId(3L);
    }

    @Test
    void grantAllAuthRevokesEveryUser()
    {
        when(roleService.insertAuthUsers(eq(9L), any(Long[].class))).thenReturn(2);

        controller.selectAuthUserAll(9L, new Long[] { 2L, 3L });

        verify(tokenService).delLoginUserByUserId(2L);
        verify(tokenService).delLoginUserByUserId(3L);
    }

    private static SysRole role(Long roleId, String roleKey, String status)
    {
        SysRole role = new SysRole();
        role.setRoleId(roleId);
        role.setRoleName("role" + roleId);
        role.setRoleKey(roleKey);
        role.setStatus(status);
        return role;
    }

    private void loginAs(long userId)
    {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
