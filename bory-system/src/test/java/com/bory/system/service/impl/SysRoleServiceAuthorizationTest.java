package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.system.domain.SysUserRole;
import com.bory.system.mapper.SysUserRoleMapper;
import com.bory.system.service.ISysUserService;

/**
 * P4-045/P4-051：角色授权/取消必须拒绝非管理员操作超级管理员角色，并逐用户校验数据范围。
 */
class SysRoleServiceAuthorizationTest
{
    private SysRoleServiceImpl service;

    private SysUserRoleMapper userRoleMapper;

    private ISysUserService userService;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysRoleServiceImpl();
        userRoleMapper = mock(SysUserRoleMapper.class);
        userService = mock(ISysUserService.class);
        inject("userRoleMapper", userRoleMapper);
        inject("userService", userService);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysRoleServiceImpl.class.getDeclaredField(field);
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
                    () -> service.insertAuthUsers(1L, new Long[] { 2L }));

            assertEquals(403, e.getCode());
            assertEquals("不允许操作超级管理员角色", e.getMessage());
            verify(userRoleMapper, never()).batchUserRole(anyList());
            verifyNoInteractions(userService);
        }
    }

    @Test
    void nonAdminCannotCancelAdminRole()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            SysUserRole userRole = new SysUserRole();
            userRole.setRoleId(1L);
            userRole.setUserId(2L);

            ServiceException e = assertThrows(ServiceException.class,
                    () -> service.deleteAuthUser(userRole));

            assertEquals(403, e.getCode());
            verify(userRoleMapper, never()).deleteUserRoleInfo(any());
            verifyNoInteractions(userService);
        }
    }

    @Test
    void adminCanGrantAdminRole()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            when(userRoleMapper.batchUserRole(anyList())).thenReturn(1);

            int rows = service.insertAuthUsers(1L, new Long[] { 2L });

            assertEquals(1, rows);
            verify(userService).checkUserAllowed(any(SysUser.class));
            verify(userService).checkUserDataScope(2L);
            verify(userRoleMapper).batchUserRole(anyList());
        }
    }

    @Test
    void grantChecksEveryUserScope()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            doThrow(new ServiceException("没有权限访问用户数据！"))
                    .when(userService).checkUserDataScope(3L);

            assertThrows(ServiceException.class,
                    () -> service.insertAuthUsers(9L, new Long[] { 2L, 3L }));

            verify(userService).checkUserDataScope(2L);
            verify(userService).checkUserDataScope(3L);
            verify(userRoleMapper, never()).batchUserRole(anyList());
        }
    }

    @Test
    void cancelSingleChecksUserScope()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            when(userRoleMapper.deleteUserRoleInfo(any(SysUserRole.class))).thenReturn(1);
            SysUserRole userRole = new SysUserRole();
            userRole.setRoleId(9L);
            userRole.setUserId(2L);

            assertEquals(1, service.deleteAuthUser(userRole));

            verify(userService).checkUserAllowed(any(SysUser.class));
            verify(userService).checkUserDataScope(2L);
            verify(userRoleMapper).deleteUserRoleInfo(userRole);
        }
    }

    @Test
    void cancelAllChecksEveryUserScope()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            when(userRoleMapper.deleteUserRoleInfos(eq(9L), any(Long[].class))).thenReturn(2);

            assertEquals(2, service.deleteAuthUsers(9L, new Long[] { 2L, 3L }));

            verify(userService).checkUserDataScope(2L);
            verify(userService).checkUserDataScope(3L);
        }
    }

    @Test
    void blankUserIdsAreSkipped()
    {
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            when(userRoleMapper.deleteUserRoleInfos(eq(9L), any(Long[].class))).thenReturn(1);

            assertEquals(1, service.deleteAuthUsers(9L, new Long[] { null }));

            verify(userService, never()).checkUserDataScope(anyLong());
        }
    }
}
