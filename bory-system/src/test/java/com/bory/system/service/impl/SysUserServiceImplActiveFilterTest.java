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
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.system.mapper.SysUserMapper;

/**
 * 规则1：用户查询默认只看正常状态，显式 status 可查停用，内部数据权限校验不被默认过滤误伤。
 */
class SysUserServiceImplActiveFilterTest
{
    private SysUserMapper userMapper;

    private SysUserServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysUserServiceImpl();
        userMapper = mock(SysUserMapper.class);
        inject("userMapper", userMapper);
    }

    @Test
    void listQueriesDefaultToActiveStatus()
    {
        SysUser[] captured = new SysUser[3];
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

        service.selectUserList(new SysUser());
        service.selectAllocatedList(new SysUser());
        service.selectUnallocatedList(new SysUser());

        assertEquals("0", captured[0].getStatus());
        assertEquals("0", captured[1].getStatus());
        assertEquals("0", captured[2].getStatus());
    }

    @Test
    void pageQueriesDefaultToActiveStatus()
    {
        SysUser[] captured = new SysUser[3];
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

        service.selectUserPage(new Page<SysUser>(1, 10), new SysUser());
        service.selectAllocatedPage(new Page<SysUser>(1, 10), new SysUser());
        service.selectUnallocatedPage(new Page<SysUser>(1, 10), new SysUser());

        assertEquals("0", captured[0].getStatus());
        assertEquals("0", captured[1].getStatus());
        assertEquals("0", captured[2].getStatus());
    }

    @Test
    void explicitDisabledStatusIsPreserved()
    {
        SysUser[] captured = new SysUser[2];
        when(userMapper.selectUserList(any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(0);
            return Collections.emptyList();
        });
        when(userMapper.selectAllocatedPage(any(), any())).thenAnswer(inv -> {
            captured[1] = inv.getArgument(1);
            return Collections.emptyList();
        });
        SysUser query = new SysUser();
        query.setStatus("1");

        service.selectUserList(query);
        service.selectAllocatedPage(new Page<SysUser>(1, 10), query);

        assertEquals("1", captured[0].getStatus());
        assertEquals("1", captured[1].getStatus());
    }

    @Test
    void dataScopeCheckCanStillSeeDisabledUser()
    {
        SysUser[] captured = new SysUser[1];
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             MockedStatic<SpringUtils> spring = mockStatic(SpringUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            spring.when(() -> SpringUtils.getAopProxy(service)).thenReturn(service);
            when(userMapper.selectUserList(any())).thenAnswer(inv -> {
                captured[0] = inv.getArgument(0);
                return List.of(new SysUser());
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
        Field f = SysUserServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }
}
