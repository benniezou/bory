package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.bory.common.core.domain.entity.Role;
import com.bory.common.exception.ServiceException;
import com.bory.system.mapper.RoleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * P4-027：/system/role/changeStatus 为动作端点，目标状态必须收敛在 0/1，
 * 非法值或缺失不得直写库。
 */
class RoleServiceImplStatusWhitelistTest
{
    private RoleMapper roleMapper;

    private RoleServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new RoleServiceImpl();
        roleMapper = mock(RoleMapper.class);
        inject("roleMapper", roleMapper);
    }

    @Test
    void rejectsIllegalStatus()
    {
        Role role = new Role();
        role.setRoleId(7L);
        role.setStatus("9");

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateRoleStatus(role));
        assertTrue(e.getMessage().contains("角色状态"));
    }

    @Test
    void rejectsMissingStatus()
    {
        Role role = new Role();
        role.setRoleId(7L);

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateRoleStatus(role));
        assertTrue(e.getMessage().contains("角色状态"));
    }

    @Test
    void acceptsNormalStatus()
    {
        Role role = new Role();
        role.setRoleId(7L);
        role.setStatus("0");
        when(roleMapper.updateRole(any(Role.class))).thenReturn(1);

        assertEquals(1, service.updateRoleStatus(role));
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = RoleServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }
}
