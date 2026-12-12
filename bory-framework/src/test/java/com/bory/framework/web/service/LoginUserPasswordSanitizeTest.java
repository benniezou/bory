package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.system.service.ISysUserService;

/**
 * S7112-001：认证阶段保留密码散列，认证成功后再清除，Redis 会话不得携带密码散列。
 */
class LoginUserPasswordSanitizeTest
{
    private static final String PASSWORD_HASH = "$2a$10$abcdefghijklmnopqrstuv";

    @Test
    void createLoginUserMustKeepPasswordForAuthentication()
    {
        LoginUser loginUser = createLoginUser();

        assertEquals(PASSWORD_HASH, loginUser.getPassword(), "认证前必须保留密码散列供 DaoAuthenticationProvider 校验");
        assertEquals(2L, loginUser.getUserId());
        assertEquals("tester", loginUser.getUsername());
    }

    @Test
    void authenticationSucceedsWhenPasswordHashIsKept()
    {
        String rawPassword = "valid1";
        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setUserName("tester");
        user.setPassword(new BCryptPasswordEncoder().encode(rawPassword));

        UserDetailsServiceImpl service = new UserDetailsServiceImpl();
        ReflectionTestUtils.setField(service, "permissionService", new StubPermissionService());
        ReflectionTestUtils.setField(service, "passwordService", new NoopPasswordService());
        ReflectionTestUtils.setField(service, "userService", userServiceReturning(user));

        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(service);
        provider.setPasswordEncoder(new BCryptPasswordEncoder());

        Authentication authentication = provider.authenticate(
                new UsernamePasswordAuthenticationToken("tester", rawPassword));

        assertTrue(authentication.isAuthenticated());
    }

    @Test
    void eraseCredentialsRemovesPasswordAfterAuthentication()
    {
        LoginUser loginUser = createLoginUser();

        loginUser.eraseCredentials();

        assertNull(loginUser.getUser().getPassword(), "认证成功后不得保留密码散列");
    }

    private LoginUser createLoginUser()
    {
        UserDetailsServiceImpl service = new UserDetailsServiceImpl();
        ReflectionTestUtils.setField(service, "permissionService", new StubPermissionService());

        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setUserName("tester");
        user.setPassword(PASSWORD_HASH);

        return (LoginUser) service.createLoginUser(user);
    }

    private static ISysUserService userServiceReturning(SysUser user)
    {
        return (ISysUserService) Proxy.newProxyInstance(
                ISysUserService.class.getClassLoader(),
                new Class<?>[] { ISysUserService.class },
                (proxy, method, args) -> "selectUserByUserName".equals(method.getName()) ? user : null);
    }

    private static class NoopPasswordService extends SysPasswordService
    {
        @Override
        public void validate(SysUser user)
        {
        }
    }

    private static class StubPermissionService extends SysPermissionService
    {
        @Override
        public Set<String> getMenuPermission(SysUser user)
        {
            return new HashSet<>();
        }
    }
}
