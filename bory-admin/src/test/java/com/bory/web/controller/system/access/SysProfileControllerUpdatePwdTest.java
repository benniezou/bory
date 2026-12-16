package com.bory.web.controller.system.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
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
import org.mockito.InOrder;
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
 * S714-001 + S7112-001：自助改密须先吊销其它设备会话，且不得把新散列写回缓存会话。
 */
class SysProfileControllerUpdatePwdTest
{
    private ISysUserService userService;

    private TokenService tokenService;

    private SysProfileController controller;

    private LoginUser loginUser;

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
        cached.setPwdChangeRequired("1");
        loginUser = new LoginUser(5L, 100L, cached, Collections.emptySet());
        loginUser.setToken("current-token");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));

        SysUser dbUser = new SysUser();
        dbUser.setUserId(5L);
        dbUser.setPassword(SecurityUtils.encryptPassword("old-pass"));
        when(userService.selectUserById(5L)).thenReturn(dbUser);
        when(userService.resetUserPwd(eq(5L), anyString())).thenReturn(1);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void revokesOtherSessionsBeforePasswordChangeAndKeepsHashOutOfSession()
    {
        Map<String, String> params = Map.of("oldPassword", "old-pass", "newPassword", "new-pass");

        AjaxResult result = controller.updatePwd(params);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        InOrder order = inOrder(tokenService, userService);
        order.verify(tokenService).delLoginUserByUserId(5L, "current-token");
        order.verify(userService).resetUserPwd(eq(5L), anyString());
        assertNull(loginUser.getUser().getPassword(), "缓存会话不得写回新密码散列");
        assertNotNull(loginUser.getUser().getPwdUpdateDate());
        assertEquals("0", loginUser.getUser().getPwdChangeRequired(), "改密后必须清除首次改密标记");
        verify(tokenService).setLoginUser(loginUser);
    }

    @Test
    void wrongOldPasswordRevokesNothing()
    {
        Map<String, String> params = Map.of("oldPassword", "wrong-pass", "newPassword", "new-pass");

        controller.updatePwd(params);

        verifyNoInteractions(tokenService);
        verify(userService, never()).resetUserPwd(anyLong(), anyString());
    }
}
