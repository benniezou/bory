package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.system.mapper.SysUserMapper;
import com.bory.system.mapper.SysUserPostMapper;
import com.bory.system.mapper.SysUserRoleMapper;

/**
 * P4-045：非管理员不得授予 role_id=1，且校验必须发生在删除旧角色/插入用户之前。
 */
class SysUserRoleAssignTest
{
    private SysUserServiceImpl service;

    private SysUserMapper userMapper;

    private SysUserRoleMapper userRoleMapper;

    private SysUserPostMapper userPostMapper;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysUserServiceImpl();
        userMapper = mock(SysUserMapper.class);
        userRoleMapper = mock(SysUserRoleMapper.class);
        userPostMapper = mock(SysUserPostMapper.class);
        inject("userMapper", userMapper);
        inject("userRoleMapper", userRoleMapper);
        inject("userPostMapper", userPostMapper);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysUserServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    @Test
    void nonAdminCannotGrantAdminRole()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            ServiceException e = assertThrows(ServiceException.class,
                    () -> service.insertUserRole(2L, new Long[] { 1L }));

            assertEquals(403, e.getCode());
            assertEquals("不允许分配超级管理员角色", e.getMessage());
            verify(userRoleMapper, never()).batchUserRole(anyList());
        }
    }

    @Test
    void nonAdminCanGrantNormalRole()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            when(userRoleMapper.batchUserRole(anyList())).thenReturn(1);

            service.insertUserRole(2L, new Long[] { 9L });

            verify(userRoleMapper).batchUserRole(anyList());
        }
    }

    @Test
    void adminCanGrantAdminRole()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            when(userRoleMapper.batchUserRole(anyList())).thenReturn(1);

            service.insertUserRole(2L, new Long[] { 1L });

            verify(userRoleMapper).batchUserRole(anyList());
        }
    }

    @Test
    void insertUserAuthRejectsAdminRoleBeforeDeletingExistingRoles()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThrows(ServiceException.class, () -> service.insertUserAuth(2L, new Long[] { 1L }));

            verify(userRoleMapper, never()).deleteUserRoleByUserId(2L);
            verify(userRoleMapper, never()).batchUserRole(anyList());
        }
    }

    @Test
    void updateUserRejectsAdminRoleBeforeDeletingExistingRoles()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            SysUser user = new SysUser();
            user.setUserId(2L);
            user.setRoleIds(new Long[] { 1L });

            assertThrows(ServiceException.class, () -> service.updateUser(user));

            verify(userRoleMapper, never()).deleteUserRoleByUserId(2L);
            verify(userMapper, never()).updateUser(user);
        }
    }

    @Test
    void insertUserRejectsAdminRoleBeforeInsert()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            SysUser user = new SysUser();
            user.setRoleIds(new Long[] { 1L });

            assertThrows(ServiceException.class, () -> service.insertUser(user));

            verify(userMapper, never()).insertUser(user);
            verify(userRoleMapper, never()).batchUserRole(anyList());
        }
    }

    @Test
    void normalRoleStillWorksWhenUserHasRoles()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            when(userRoleMapper.batchUserRole(anyList())).thenReturn(1);
            SysUser user = new SysUser();
            user.setUserId(2L);
            user.setRoleIds(new Long[] { 9L });
            when(userMapper.updateUser(user)).thenReturn(1);

            service.updateUser(user);

            verify(userRoleMapper).deleteUserRoleByUserId(2L);
            verify(userRoleMapper).batchUserRole(anyList());
        }
    }
}
