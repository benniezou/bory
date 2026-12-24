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

import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.UserPermissionService;
import com.bory.framework.web.service.TokenService;
import com.bory.system.domain.UserRole;
import com.bory.system.service.IDeptService;
import com.bory.system.service.IRoleService;
import com.bory.system.service.IUserService;

/**
 * P4-042：角色状态/标识/数据范围/成员变更必须立即失效相关会话；仅菜单权限变化可原位刷新。
 */
class RoleControllerSessionRevocationTest
{
    private IRoleService roleService;

    private TokenService tokenService;

    private UserPermissionService permissionService;

    private RoleController controller;

    @BeforeEach
    void setUp()
    {
        roleService = mock(IRoleService.class);
        tokenService = mock(TokenService.class);
        permissionService = mock(UserPermissionService.class);
        controller = new RoleController();
        ReflectionTestUtils.setField(controller, "roleService", roleService);
        ReflectionTestUtils.setField(controller, "tokenService", tokenService);
        ReflectionTestUtils.setField(controller, "permissionService", permissionService);
        ReflectionTestUtils.setField(controller, "userService", mock(IUserService.class));
        ReflectionTestUtils.setField(controller, "deptService", mock(IDeptService.class));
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
        Role oldRole = role(9L, "common", "0");
        when(roleService.selectRoleById(9L)).thenReturn(oldRole);
        Role role = role(9L, "common", "0");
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
        Role role = role(9L, "common", "1");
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
        Role role = role(9L, "auditor", "0");
        when(roleService.checkRoleNameUnique(role)).thenReturn(true);
        when(roleService.checkRoleKeyUnique(role)).thenReturn(true);
        when(roleService.updateRole(role)).thenReturn(1);

        controller.edit(role);

        verify(tokenService).delLoginUsersByRoleId(9L);
    }

    @Test
    void dataScopeChangeRevokesRoleSessions()
    {
        Role role = role(9L, "common", "0");
        when(roleService.authDataScope(role)).thenReturn(1);

        controller.dataScope(role);

        verify(tokenService).delLoginUsersByRoleId(9L);
    }

    @Test
    void unchangedDataScopeKeepsRoleSessions()
    {
        Role role = role(9L, "common", "0");
        when(roleService.authDataScope(role)).thenReturn(0);

        controller.dataScope(role);

        verify(tokenService, never()).delLoginUsersByRoleId(anyLong());
    }

    @Test
    void roleStatusEndpointRevokesRoleSessions()
    {
        Role role = role(9L, "common", "1");
        when(roleService.updateRoleStatus(role)).thenReturn(1);

        controller.changeStatus(role);

        verify(tokenService).delLoginUsersByRoleId(9L);
    }

    @Test
    void cancelSingleAuthRevokesTargetUser()
    {
        UserRole userRole = new UserRole();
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

    private static Role role(Long roleId, String roleKey, String status)
    {
        Role role = new Role();
        role.setRoleId(roleId);
        role.setRoleName("role" + roleId);
        role.setRoleKey(roleKey);
        role.setStatus(status);
        return role;
    }

    private void loginAs(long userId)
    {
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
