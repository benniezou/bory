package com.bory.web.controller.system.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.utils.SecurityUtils;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysUserService;

/**
 * BORY-12-0070：自助改密弱口令拦截，且拦截发生在吊销会话/写入散列之前。
 */
class SysProfileControllerPasswordPolicyTest
{
    private ISysUserService userService;

    private TokenService tokenService;

    private SysProfileController controller;

    @BeforeEach
    void setUp()
    {
        userService = mock(ISysUserService.class);
        tokenService = mock(TokenService.class);
        ISysConfigService configService = mock(ISysConfigService.class);
        when(configService.selectPasswordComplexityEnabled()).thenReturn(true);
        controller = new SysProfileController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "configService", configService);
        ReflectionTestUtils.setField(controller, "tokenService", tokenService);

        SysUser cached = new SysUser();
        cached.setUserId(5L);
        cached.setUserName("tester");
        LoginUser loginUser = new LoginUser(5L, 100L, cached, Collections.emptySet());
        loginUser.setToken("current-token");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));

        SysUser dbUser = new SysUser();
        dbUser.setUserId(5L);
        dbUser.setPassword(SecurityUtils.encryptPassword("old-pass"));
        when(userService.selectUserById(5L)).thenReturn(dbUser);
        when(userService.resetUserPwd(anyLong(), anyString())).thenReturn(1);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void weakNewPasswordIsRejectedBeforeRevocation()
    {
        Map<String, String> params = Map.of("oldPassword", "old-pass", "newPassword", "12345678");

        AjaxResult result = controller.updatePwd(params);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        verifyNoInteractions(tokenService);
        verify(userService, never()).resetUserPwd(anyLong(), anyString());
    }

    @Test
    void compliantNewPasswordIsAccepted()
    {
        Map<String, String> params = Map.of("oldPassword", "old-pass", "newPassword", "New-pass1");

        AjaxResult result = controller.updatePwd(params);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(tokenService).delLoginUserByUserId(5L, "current-token");
        verify(userService).resetUserPwd(anyLong(), anyString());
    }

    @Test
    void historyPasswordIsRejectedBeforeRevocation()
    {
        when(userService.checkPasswordHistory(5L, "New-pass1")).thenReturn("新密码不能与最近3次使用过的密码相同");
        Map<String, String> params = Map.of("oldPassword", "old-pass", "newPassword", "New-pass1");

        AjaxResult result = controller.updatePwd(params);

        assertEquals(500, result.get(AjaxResult.CODE_TAG));
        verifyNoInteractions(tokenService);
        verify(userService, never()).resetUserPwd(anyLong(), anyString());
        verify(userService, never()).recordPasswordHistory(anyLong(), anyString());
    }

    @Test
    void compliantChangeRecordsHistoryAfterUpdate()
    {
        Map<String, String> params = Map.of("oldPassword", "old-pass", "newPassword", "New-pass1");

        AjaxResult result = controller.updatePwd(params);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(userService).recordPasswordHistory(eq(5L), anyString());
    }
}
