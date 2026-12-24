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

import com.bory.common.core.domain.entity.Menu;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.UserPermissionService;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.IMenuService;

/**
 * P4-042：菜单权限串变更后必须立即重算在线会话权限。
 */
class MenuControllerPermissionRefreshTest
{
    private IMenuService menuService;

    private TokenService tokenService;

    private UserPermissionService permissionService;

    private MenuController controller;

    @BeforeEach
    void setUp()
    {
        menuService = mock(IMenuService.class);
        tokenService = mock(TokenService.class);
        permissionService = mock(UserPermissionService.class);
        controller = new MenuController();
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
        Menu menu = new Menu();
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
        Menu menu = new Menu();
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
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
