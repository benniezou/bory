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
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;

/**
 * BORY-12-0070：新增用户与管理员重置密码必须先过密码强度校验，弱口令不得落库、不得吊销会话。
 */
class SysUserControllerPasswordPolicyTest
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
    void addingUserWithWeakPasswordIsRejectedBeforeInsert()
    {
        SysUser user = new SysUser();
        user.setUserName("newbie");
        user.setPassword("12345678");

        AjaxResult result = controller.add(user);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        verifyNoInteractions(userService);
    }

    @Test
    void addingUserWithCompliantPasswordProceeds()
    {
        SysUser user = new SysUser();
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
        SysUser user = new SysUser();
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
        SysUser user = new SysUser();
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
        SysUser user = new SysUser();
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
        SysUser user = new SysUser();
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
        SysUser user = new SysUser();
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
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
