package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.exception.ServiceException;
import com.bory.system.mapper.SysRoleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * P4-027：/system/role/changeStatus 为动作端点，目标状态必须收敛在 0/1，
 * 非法值或缺失不得直写库。
 */
class SysRoleServiceImplStatusWhitelistTest
{
    private SysRoleMapper roleMapper;

    private SysRoleServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysRoleServiceImpl();
        roleMapper = mock(SysRoleMapper.class);
        inject("roleMapper", roleMapper);
    }

    @Test
    void rejectsIllegalStatus()
    {
        SysRole role = new SysRole();
        role.setRoleId(7L);
        role.setStatus("9");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateRoleStatus(role));
        assertTrue(e.getMessage().contains("角色状态"));
    }

    @Test
    void rejectsMissingStatus()
    {
        SysRole role = new SysRole();
        role.setRoleId(7L);

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateRoleStatus(role));
        assertTrue(e.getMessage().contains("角色状态"));
    }

    @Test
    void acceptsNormalStatus()
    {
        SysRole role = new SysRole();
        role.setRoleId(7L);
        role.setStatus("0");
        when(roleMapper.updateRole(any(SysRole.class))).thenReturn(1);

        assertEquals(1, service.updateRoleStatus(role));
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysRoleServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }
}
