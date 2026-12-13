package com.bory.system.service.impl;

import java.lang.reflect.Field;
import java.util.Collections;

import jakarta.validation.Validator;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.system.mapper.SysUserMapper;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysDeptService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * P4-030：并发/绕过预检时的数据库唯一键冲突必须映射为 409 友好提示，
 * 不能把 SQL 原文返回给前端。
 */
class SysUserServiceImplDuplicateUserNameTest
{
    private SysUserServiceImpl service;

    private SysUserMapper userMapper;

    private ISysConfigService configService;

    private ISysDeptService deptService;

    private Validator validator;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysUserServiceImpl();
        userMapper = mock(SysUserMapper.class);
        configService = mock(ISysConfigService.class);
        deptService = mock(ISysDeptService.class);
        validator = mock(Validator.class);
        inject("userMapper", userMapper);
        inject("configService", configService);
        inject("deptService", deptService);
        inject("validator", validator);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysUserServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private SysUser user(String userName)
    {
        SysUser user = new SysUser();
        user.setUserName(userName);
        user.setCnName(userName);
        return user;
    }

    @Test
    void insertUserMapsUserNameDuplicateTo409()
    {
        when(userMapper.insertUser(any(SysUser.class))).thenThrow(new DuplicateKeyException(
                "Duplicate entry 'admin' for key 'sys_user.uk_sys_user_user_name'"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertUser(user("admin")));

        assertEquals(409, e.getCode());
        assertEquals("登录账号已存在，请更换后重试", e.getMessage());
        assertFalse(e.getMessage().contains("Duplicate entry"));
        assertFalse(e.getMessage().contains("uk_sys_user_user_name"));
    }

    @Test
    void insertUserMapsJobCodeDuplicateToGenericConflict()
    {
        when(userMapper.insertUser(any(SysUser.class))).thenThrow(new DuplicateKeyException(
                "Duplicate entry 'J001' for key 'sys_user.uk_job_code'"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertUser(user("zhangsan")));

        assertEquals(409, e.getCode());
        assertEquals("用户数据唯一性冲突，请检查登录账号或工号", e.getMessage());
        assertFalse(e.getMessage().contains("uk_job_code"));
    }

    @Test
    void registerUserMapsUserNameDuplicateTo409()
    {
        when(userMapper.insertUser(any(SysUser.class))).thenThrow(new DuplicateKeyException(
                "Duplicate entry 'admin' for key 'sys_user.uk_sys_user_user_name'"));

        ServiceException e = assertThrows(ServiceException.class, () -> service.registerUser(user("admin")));

        assertEquals(409, e.getCode());
        assertEquals("登录账号已存在，请更换后重试", e.getMessage());
    }

    @Test
    void importUserDoesNotLeakSqlTextOnDuplicate()
    {
        when(userMapper.selectUserByUserName(anyString())).thenReturn(null);
        when(userMapper.insertUser(any(SysUser.class))).thenThrow(new DuplicateKeyException(
                "Duplicate entry 'admin' for key 'sys_user.uk_sys_user_user_name'"));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(() -> SecurityUtils.encryptPassword(anyString())).thenReturn("encoded");

            ServiceException e = assertThrows(ServiceException.class,
                    () -> service.importUser(Collections.singletonList(user("admin")), false, "tester"));

            assertTrue(e.getMessage().contains("登录账号已存在，请更换后重试"));
            assertTrue(e.getMessage().contains("数据处理失败"));
            assertFalse(e.getMessage().contains("Duplicate entry"));
            assertFalse(e.getMessage().contains("uk_sys_user_user_name"));
        }
    }
}
