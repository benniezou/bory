package com.bory.web.controller.system.access;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.enums.UserStatus;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * S714-001：停用/删除/重置密码必须先吊销目标用户会话，再改库。
 */
class SysUserControllerSessionRevocationTest
{
    private ISysUserService userService;

    private TokenService tokenService;

    private SysUserController controller;

    @BeforeEach
    void setUp()
    {
        userService = mock(ISysUserService.class);
        tokenService = mock(TokenService.class);
        ISysConfigService configService = mock(ISysConfigService.class);
        when(configService.selectPasswordComplexityEnabled()).thenReturn(true);
        controller = new SysUserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "tokenService", tokenService);
        ReflectionTestUtils.setField(controller, "configService", configService);
        ReflectionTestUtils.setField(controller, "deptService", mock(ISysDeptService.class));
        ReflectionTestUtils.setField(controller, "roleService", mock(ISysRoleService.class));
        loginAs(99L);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void disablingUserRevokesSessionsBeforeStatusChange()
    {
        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setStatus(UserStatus.DISABLE.getCode());

        controller.changeStatus(user);

        InOrder order = inOrder(tokenService, userService);
        order.verify(tokenService).delLoginUserByUserId(2L);
        order.verify(userService).updateUserStatus(user);
    }

    @Test
    void enablingUserKeepsSessions()
    {
        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setStatus(UserStatus.OK.getCode());

        controller.changeStatus(user);

        verify(tokenService, never()).delLoginUserByUserId(any());
        verify(userService).updateUserStatus(user);
    }

    @Test
    void removingUsersRevokesEverySessionBeforeDeletion()
    {
        controller.remove(new Long[] { 2L, 3L });

        InOrder order = inOrder(tokenService, userService);
        order.verify(tokenService).delLoginUserByUserId(2L);
        order.verify(tokenService).delLoginUserByUserId(3L);
        order.verify(userService).deleteUserByIds(any());
    }

    @Test
    void resettingPasswordRevokesSessionsBeforeUpdate()
    {
        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setPassword("raw-password");

        controller.resetPwd(user);

        InOrder order = inOrder(tokenService, userService);
        order.verify(tokenService).delLoginUserByUserId(2L);
        order.verify(userService).resetPwd(user);
    }

    @Test
    void editWithDisableStatusRevokesSessionsBeforeUpdate()
    {
        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setStatus(UserStatus.DISABLE.getCode());
        when(userService.checkUserNameUnique(user)).thenReturn(true);

        controller.edit(user);

        InOrder order = inOrder(tokenService, userService);
        order.verify(tokenService).delLoginUserByUserId(2L);
        order.verify(userService).updateUser(user);
    }

    @Test
    void editWithoutDisableStatusKeepsSessions()
    {
        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setStatus(UserStatus.OK.getCode());
        when(userService.checkUserNameUnique(user)).thenReturn(true);

        controller.edit(user);

        verify(tokenService, never()).delLoginUserByUserId(anyLong());
        verify(userService).updateUser(user);
    }

    @Test
    void editWithRoleChangeRevokesSessionsBeforeUpdate()
    {
        SysUser existing = new SysUser();
        existing.setUserId(2L);
        SysRole oldRole = new SysRole();
        oldRole.setRoleId(9L);
        existing.setRoles(List.of(oldRole));
        when(userService.selectUserById(2L)).thenReturn(existing);

        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setStatus(UserStatus.OK.getCode());
        user.setRoleIds(new Long[] { 10L });
        when(userService.checkUserNameUnique(user)).thenReturn(true);

        controller.edit(user);

        InOrder order = inOrder(tokenService, userService);
        order.verify(tokenService).delLoginUserByUserId(2L);
        order.verify(userService).updateUser(user);
    }

    @Test
    void editWithUnchangedRolesKeepsSessions()
    {
        SysUser existing = new SysUser();
        existing.setUserId(2L);
        SysRole oldRole = new SysRole();
        oldRole.setRoleId(9L);
        existing.setRoles(List.of(oldRole));
        when(userService.selectUserById(2L)).thenReturn(existing);

        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setStatus(UserStatus.OK.getCode());
        user.setRoleIds(new Long[] { 9L });
        when(userService.checkUserNameUnique(user)).thenReturn(true);

        controller.edit(user);

        verify(tokenService, never()).delLoginUserByUserId(anyLong());
        verify(userService).updateUser(user);
    }

    @Test
    void editWithDeptChangeRevokesSessions()
    {
        SysUser existing = new SysUser();
        existing.setUserId(2L);
        existing.setDeptId(100L);
        when(userService.selectUserById(2L)).thenReturn(existing);

        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setStatus(UserStatus.OK.getCode());
        user.setDeptId(200L);
        when(userService.checkUserNameUnique(user)).thenReturn(true);

        controller.edit(user);

        verify(tokenService).delLoginUserByUserId(2L);
    }

    @Test
    void grantingRolesRevokesTargetUserSessions()
    {
        controller.insertAuthRole(2L, new Long[] { 9L });

        verify(tokenService).delLoginUserByUserId(2L);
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
