package com.bory.framework.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;

/**
 * S7112-001：写入 Redis 的会话不得携带密码散列。
 */
class LoginUserPasswordSanitizeTest
{
    @Test
    void cachedLoginUserMustNotCarryPasswordHash()
    {
        UserDetailsServiceImpl service = new UserDetailsServiceImpl();
        ReflectionTestUtils.setField(service, "permissionService", new StubPermissionService());

        SysUser user = new SysUser();
        user.setUserId(2L);
        user.setUserName("tester");
        user.setPassword("$2a$10$abcdefghijklmnopqrstuv");

        LoginUser loginUser = (LoginUser) service.createLoginUser(user);

        assertNull(loginUser.getUser().getPassword(), "缓存会话中的用户不得保留密码散列");
        assertEquals(2L, loginUser.getUserId());
        assertEquals("tester", loginUser.getUsername());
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
