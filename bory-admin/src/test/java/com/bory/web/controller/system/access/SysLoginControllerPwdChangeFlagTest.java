package com.bory.web.controller.system.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collections;

import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginBody;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.SysLoginService;
import com.bory.framework.web.service.SysPermissionService;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysMenuService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * P4-046：登录响应携带首次改密标记，便于前端提示。
 */
class SysLoginControllerPwdChangeFlagTest
{
    private SysLoginController controller(TokenService tokenService)
    {
        SysLoginController controller = new SysLoginController();
        ReflectionTestUtils.setField(controller, "loginService", mock(SysLoginService.class));
        ReflectionTestUtils.setField(controller, "menuService", mock(ISysMenuService.class));
        ReflectionTestUtils.setField(controller, "permissionService", mock(SysPermissionService.class));
        ReflectionTestUtils.setField(controller, "tokenService", tokenService);
        ReflectionTestUtils.setField(controller, "configService", mock(ISysConfigService.class));
        SysLoginService loginService = (SysLoginService) ReflectionTestUtils.getField(controller, "loginService");
        when(loginService.login(anyString(), anyString(), any(), any())).thenReturn("tok-123");
        return controller;
    }

    private LoginUser loginUser(String pwdChangeRequired)
    {
        SysUser user = new SysUser();
        user.setUserId(5L);
        user.setPwdChangeRequired(pwdChangeRequired);
        return new LoginUser(5L, 100L, user, Collections.emptySet());
    }

    @Test
    void loginResponseMarksRequiredPasswordChange()
    {
        TokenService tokenService = mock(TokenService.class);
        when(tokenService.getLoginUser("tok-123")).thenReturn(loginUser("1"));

        LoginBody body = new LoginBody();
        body.setUsername("newbie");
        body.setPassword("Passw0rd!");
        AjaxResult result = controller(tokenService).login(body);

        assertEquals("tok-123", result.get("token"));
        assertEquals(Boolean.TRUE, result.get("pwdChangeRequired"));
    }

    @Test
    void loginResponseMarksNormalUser()
    {
        TokenService tokenService = mock(TokenService.class);
        when(tokenService.getLoginUser("tok-123")).thenReturn(loginUser("0"));

        LoginBody body = new LoginBody();
        body.setUsername("normal");
        body.setPassword("Passw0rd!");
        AjaxResult result = controller(tokenService).login(body);

        assertEquals(Boolean.FALSE, result.get("pwdChangeRequired"));
    }
}
