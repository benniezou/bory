package com.bory.web.controller.system.access;

import static org.mockito.ArgumentMatchers.any;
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

import com.bory.common.core.domain.entity.SysMenu;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.SysPermissionService;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.ISysMenuService;

/**
 * P4-042：菜单权限串变更后必须立即重算在线会话权限。
 */
class SysMenuControllerPermissionRefreshTest
{
    private ISysMenuService menuService;

    private TokenService tokenService;

    private SysPermissionService permissionService;

    private SysMenuController controller;

    @BeforeEach
    void setUp()
    {
        menuService = mock(ISysMenuService.class);
        tokenService = mock(TokenService.class);
        permissionService = mock(SysPermissionService.class);
        controller = new SysMenuController();
        ReflectionTestUtils.setField(controller, "menuService", menuService);
        ReflectionTestUtils.setField(controller, "tokenService", tokenService);
        ReflectionTestUtils.setField(controller, "permissionService", permissionService);
        loginAs(99L);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void menuEditRefreshesOnlinePermissions()
    {
        SysMenu menu = new SysMenu();
        menu.setMenuId(9L);
        menu.setMenuName("用户管理");
        when(menuService.checkMenuNameUnique(menu)).thenReturn(true);
        when(menuService.checkParentCycle(menu)).thenReturn(false);
        when(menuService.checkRouteConfigUnique(menu)).thenReturn(true);
        when(menuService.updateMenu(menu)).thenReturn(1);

        controller.edit(menu);

        verify(tokenService).refreshAllPermissions(permissionService);
    }

    @Test
    void unchangedMenuDoesNotRefreshPermissions()
    {
        SysMenu menu = new SysMenu();
        menu.setMenuId(9L);
        menu.setMenuName("用户管理");
        when(menuService.checkMenuNameUnique(menu)).thenReturn(true);
        when(menuService.checkParentCycle(menu)).thenReturn(false);
        when(menuService.checkRouteConfigUnique(menu)).thenReturn(true);
        when(menuService.updateMenu(menu)).thenReturn(0);

        controller.edit(menu);

        verify(tokenService, never()).refreshAllPermissions(any());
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
