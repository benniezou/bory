package com.bory.web.controller.system.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Collections;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.IConfigService;
import com.bory.system.service.IDeptService;
import com.bory.system.service.IRoleService;
import com.bory.system.service.IUserService;

/**
 * BORY-12-0070：新增用户与管理员重置密码必须先过密码强度校验，弱口令不得落库、不得吊销会话。
 */
class UserControllerPasswordPolicyTest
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
    void addingUserWithWeakPasswordIsRejectedBeforeInsert()
    {
        User user = new User();
        user.setUserName("newbie");
        user.setPassword("12345678");

        AjaxResult result = controller.add(user);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        verifyNoInteractions(userService);
    }

    @Test
    void addingUserWithCompliantPasswordProceeds()
    {
        User user = new User();
        user.setUserName("newbie");
        user.setPassword("Abcdef12");
        when(userService.checkUserNameUnique(any())).thenReturn(true);
        when(userService.insertUser(any())).thenReturn(1);

        AjaxResult result = controller.add(user);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(userService).insertUser(user);
    }

    @Test
    void resettingToWeakPasswordIsRejectedWithoutRevokingSessions()
    {
        User user = new User();
        user.setUserId(2L);
        user.setPassword("12345678");

        AjaxResult result = controller.resetPwd(user);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        verify(tokenService, never()).delLoginUserByUserId(anyLong());
        verify(userService, never()).resetPwd(any());
    }

    @Test
    void resettingToCompliantPasswordRevokesSessionsAndUpdates()
    {
        User user = new User();
        user.setUserId(2L);
        user.setPassword("Abcdef12");
        when(userService.resetPwd(any())).thenReturn(1);

        AjaxResult result = controller.resetPwd(user);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(tokenService).delLoginUserByUserId(2L);
        verify(userService).resetPwd(user);
    }

    @Test
    void resettingToRecentHistoryPasswordIsRejectedBeforeRevocation()
    {
        User user = new User();
        user.setUserId(2L);
        user.setPassword("Abcdef12");
        when(userService.checkPasswordHistory(2L, "Abcdef12")).thenReturn("新密码不能与最近5次使用过的密码相同");

        AjaxResult result = controller.resetPwd(user);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        verify(tokenService, never()).delLoginUserByUserId(anyLong());
        verify(userService, never()).resetPwd(any());
        verify(userService, never()).recordPasswordHistory(anyLong(), anyString());
    }

    @Test
    void resettingToCompliantPasswordRecordsHistoryAfterUpdate()
    {
        User user = new User();
        user.setUserId(2L);
        user.setPassword("Abcdef12");
        when(userService.resetPwd(any())).thenReturn(1);

        AjaxResult result = controller.resetPwd(user);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        // 记录的是加密后的散列
        verify(userService).recordPasswordHistory(eq(2L), eq(user.getPassword()));
    }

    @Test
    void editEndpointStripsClientSuppliedPasswordSoItCannotBypassPolicy()
    {
        User user = new User();
        user.setUserId(2L);
        user.setUserName("target");
        user.setPassword("12345");
        when(userService.checkUserNameUnique(any())).thenReturn(true);
        when(userService.updateUser(any())).thenReturn(1);

        AjaxResult result = controller.edit(user);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        assertNull(user.getPassword(), "修改接口不得携带口令落库");
        verify(userService).updateUser(user);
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
