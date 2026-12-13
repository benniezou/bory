package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.system.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * P4-027：/system/user/changeStatus 为动作端点，目标状态必须收敛在 0/1，
 * 非法值或缺失不得直写库。
 */
class SysUserServiceImplStatusWhitelistTest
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
    void rejectsIllegalStatus()
    {
        SysUser user = new SysUser();
        user.setUserId(7L);
        user.setStatus("9");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateUserStatus(user));
        assertTrue(e.getMessage().contains("用户状态"));
    }

    @Test
    void rejectsMissingStatus()
    {
        SysUser user = new SysUser();
        user.setUserId(7L);

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateUserStatus(user));
        assertTrue(e.getMessage().contains("用户状态"));
    }

    @Test
    void acceptsDisableStatus()
    {
        SysUser user = new SysUser();
        user.setUserId(7L);
        user.setStatus("1");
        when(userMapper.updateUserStatus(7L, "1")).thenReturn(1);

        assertEquals(1, service.updateUserStatus(user));
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysUserServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }
}
