package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.system.mapper.SysDeptMapper;

/**
 * 规则1：部门查询默认只看正常状态，显式 status 可查停用，内部数据权限校验不被默认过滤误伤。
 */
class SysDeptServiceImplActiveFilterTest
{
    private SysDeptMapper deptMapper;

    private SysDeptServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysDeptServiceImpl();
        deptMapper = mock(SysDeptMapper.class);
        inject("deptMapper", deptMapper);
    }

    @Test
    void listDefaultsToActiveStatus()
    {
        SysDept[] captured = new SysDept[1];
        when(deptMapper.selectDeptList(any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(0);
            return Collections.emptyList();
        });

        service.selectDeptList(new SysDept());

        assertEquals("0", captured[0].getStatus());
        assertEquals(1L, captured[0].getParams().get("companyId"));
    }

    @Test
    void listKeepsExplicitDisabledStatus()
    {
        SysDept[] captured = new SysDept[1];
        when(deptMapper.selectDeptList(any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(0);
            return Collections.emptyList();
        });
        SysDept query = new SysDept();
        query.setStatus("1");

        service.selectDeptList(query);

        assertEquals("1", captured[0].getStatus());
    }

    @Test
    void listSkipsFilterWhenIncludeDisabledFlagSet()
    {
        SysDept[] captured = new SysDept[1];
        when(deptMapper.selectDeptList(any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(0);
            return Collections.emptyList();
        });
        SysDept query = new SysDept();
        query.getParams().put("includeDisabled", Boolean.TRUE);

        service.selectDeptList(query);

        assertNull(captured[0].getStatus());
    }

    @Test
    void pageDefaultsToActiveStatus()
    {
        SysDept[] captured = new SysDept[1];
        when(deptMapper.selectDeptPage(any(), any())).thenAnswer(inv -> {
            captured[0] = inv.getArgument(1);
            return Collections.emptyList();
        });

        service.selectDeptPage(new Page<SysDept>(1, 10), new SysDept());

        assertEquals("0", captured[0].getStatus());
    }

    @Test
    void dataScopeCheckCanStillSeeDisabledDept()
    {
        SysDept[] captured = new SysDept[1];
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class);
             MockedStatic<SpringUtils> spring = mockStatic(SpringUtils.class))
        {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            spring.when(() -> SpringUtils.getAopProxy(service)).thenReturn(service);
            when(deptMapper.selectDeptList(any())).thenAnswer(inv -> {
                captured[0] = inv.getArgument(0);
                return List.of(new SysDept());
            });

            service.checkDeptDataScope(100L);
        }

        assertNull(captured[0].getStatus());
        assertEquals(Boolean.TRUE, captured[0].getParams().get("includeDisabled"));
        assertEquals(100L, captured[0].getDeptId());
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysDeptServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }
}
