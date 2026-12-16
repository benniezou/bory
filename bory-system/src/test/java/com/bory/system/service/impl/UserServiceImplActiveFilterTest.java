package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.User;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.system.mapper.UserMapper;

/**
 * 规则1：用户查询默认只看正常状态，显式 status 可查停用，内部数据权限校验不被默认过滤误伤。
 */
class UserServiceImplActiveFilterTest
{
    private UserMapper userMapper;

    private UserServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new UserServiceImpl();
        userMapper = mock(UserMapper.class);
        inject("userMapper", userMapper);
    }

    @Test
    void listQueriesDefaultToActiveStatus()
    {
        User[] captured = new User[3];
        when(userMapper.selectUserList(any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(0);
            return Collections.emptyList();
        });
        when(userMapper.selectAllocatedList(any())).thenAnswer(inv -> {
            captured[1] = inv.getArgument(0);
            return Collections.emptyList();
        });
        when(userMapper.selectUnallocatedList(any())).thenAnswer(inv -> {
            captured[2] = inv.getArgument(0);
            return Collections.emptyList();
        });

        service.selectUserList(new User());
        service.selectAllocatedList(new User());
        service.selectUnallocatedList(new User());

        assertEquals("0", captured[0].getStatus());
        assertEquals("0", captured[1].getStatus());
        assertEquals("0", captured[2].getStatus());
    }

    @Test
    void pageQueriesDefaultToActiveStatus()
    {
        User[] captured = new User[3];
        when(userMapper.selectUserPage(any(), any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(1);
            return Collections.emptyList();
        });
        when(userMapper.selectAllocatedPage(any(), any())).thenAnswer(inv -> {
            captured[1] = inv.getArgument(1);
            return Collections.emptyList();
        });
        when(userMapper.selectUnallocatedPage(any(), any())).thenAnswer(inv -> {
            captured[2] = inv.getArgument(1);
            return Collections.emptyList();
        });

        service.selectUserPage(new Page<User>(1, 10), new User());
        service.selectAllocatedPage(new Page<User>(1, 10), new User());
        service.selectUnallocatedPage(new Page<User>(1, 10), new User());

        assertEquals("0", captured[0].getStatus());
        assertEquals("0", captured[1].getStatus());
        assertEquals("0", captured[2].getStatus());
    }

    @Test
    void explicitDisabledStatusIsPreserved()
    {
        User[] captured = new User[2];
        when(userMapper.selectUserList(any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(0);
            return Collections.emptyList();
        });
        when(userMapper.selectAllocatedPage(any(), any())).thenAnswer(inv -> {
            captured[1] = inv.getArgument(1);
            return Collections.emptyList();
        });
        User query = new User();
        query.setStatus("1");

        service.selectUserList(query);
        service.selectAllocatedPage(new Page<User>(1, 10), query);

        assertEquals("1", captured[0].getStatus());
        assertEquals("1", captured[1].getStatus());
    }

    @Test
    void dataScopeCheckCanStillSeeDisabledUser()
    {
        User[] captured = new User[1];
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             MockedStatic<SpringUtils> spring = mockStatic(SpringUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            spring.when(() -> SpringUtils.getAopProxy(service)).thenReturn(service);
            when(userMapper.selectUserList(any())).thenAnswer(inv -> {
                captured[0] = inv.getArgument(0);
                return List.of(new User());
            });

            service.checkUserDataScope(200L);
        }

        assertNull(captured[0].getStatus());
        assertEquals(Boolean.TRUE, captured[0].getParams().get("includeDisabled"));
        assertEquals(200L, captured[0].getUserId());
    }

    @Test
    void dataScopeCheckStillRejectsUserOutsideScope()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             MockedStatic<SpringUtils> spring = mockStatic(SpringUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            spring.when(() -> SpringUtils.getAopProxy(service)).thenReturn(service);
            when(userMapper.selectUserList(any())).thenReturn(Collections.emptyList());

            ServiceException e = assertThrows(ServiceException.class,
                    () -> service.checkUserDataScope(200L));
            assertEquals("没有权限访问用户数据！", e.getMessage());
        }
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = UserServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }
}
