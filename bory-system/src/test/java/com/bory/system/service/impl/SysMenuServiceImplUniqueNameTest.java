package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.bory.common.core.domain.entity.SysMenu;
import com.bory.system.mapper.SysMenuMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * P4-034：菜单名称唯一校验必须在 SQL 侧排除自身（menu_id 占位 -1L），
 * 否则同父同名历史数据存在时编辑任一菜单都会被 limit 1 的旧记录误判。
 */
class SysMenuServiceImplUniqueNameTest
{
    private SysMenuServiceImpl service;

    private SysMenuMapper menuMapper;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysMenuServiceImpl();
        menuMapper = mock(SysMenuMapper.class);
        Field f = SysMenuServiceImpl.class.getDeclaredField("menuMapper");
        f.setAccessible(true);
        f.set(service, menuMapper);
    }

    @Test
    void addMenuPassesSentinelMenuId()
    {
        SysMenu menu = new SysMenu();
        menu.setMenuName("项目详情");
        menu.setParentId(3761L);
        when(menuMapper.checkMenuNameUnique("项目详情", 3761L, -1L)).thenReturn(null);

        assertTrue(service.checkMenuNameUnique(menu));
        verify(menuMapper).checkMenuNameUnique("项目详情", 3761L, -1L);
    }

    @Test
    void editMenuExcludesOwnId()
    {
        SysMenu menu = new SysMenu();
        menu.setMenuId(3960L);
        menu.setMenuName("项目详情");
        menu.setParentId(3761L);
        when(menuMapper.checkMenuNameUnique("项目详情", 3761L, 3960L)).thenReturn(null);

        assertTrue(service.checkMenuNameUnique(menu));
        verify(menuMapper).checkMenuNameUnique("项目详情", 3761L, 3960L);
    }

    @Test
    void editMenuRejectsAnotherMenuWithSameName()
    {
        SysMenu menu = new SysMenu();
        menu.setMenuId(3960L);
        menu.setMenuName("项目详情");
        menu.setParentId(3761L);
        SysMenu other = new SysMenu();
        other.setMenuId(3860L);
        when(menuMapper.checkMenuNameUnique("项目详情", 3761L, 3960L)).thenReturn(other);

        assertFalse(service.checkMenuNameUnique(menu));
    }
}
