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

import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.enums.UserStatus;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.IConfigService;
import com.bory.system.service.IDeptService;
import com.bory.system.service.IRoleService;
import com.bory.system.service.IUserService;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * S714-001：停用/删除/重置密码必须先吊销目标用户会话，再改库。
 */
class UserControllerSessionRevocationTest
{
    private IUserService userService;

    private TokenService tokenService;

    private UserController controller;

    @BeforeEach
    void setUp()
    {
        userService = mock(IUserService.class);
        tokenService = mock(TokenService.class);
        IConfigService configService = mock(IConfigService.class);
        when(configService.selectPasswordComplexityEnabled()).thenReturn(true);
        controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "tokenService", tokenService);
        ReflectionTestUtils.setField(controller, "configService", configService);
        ReflectionTestUtils.setField(controller, "deptService", mock(IDeptService.class));
        ReflectionTestUtils.setField(controller, "roleService", mock(IRoleService.class));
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
        User user = new User();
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
        User user = new User();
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
        User user = new User();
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
        User user = new User();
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
        User user = new User();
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
        User existing = new User();
        existing.setUserId(2L);
        Role oldRole = new Role();
        oldRole.setRoleId(9L);
        existing.setRoles(List.of(oldRole));
        when(userService.selectUserById(2L)).thenReturn(existing);

        User user = new User();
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
        User existing = new User();
        existing.setUserId(2L);
        Role oldRole = new Role();
        oldRole.setRoleId(9L);
        existing.setRoles(List.of(oldRole));
        when(userService.selectUserById(2L)).thenReturn(existing);

        User user = new User();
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
        User existing = new User();
        existing.setUserId(2L);
        existing.setDeptId(100L);
        when(userService.selectUserById(2L)).thenReturn(existing);

        User user = new User();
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
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
