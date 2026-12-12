package com.bory.pm.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.customer.service.ICustomerService;
import com.bory.material.service.IMaterialService;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProject;
import com.bory.pm.mapper.PmProjectBudgetMapper;
import com.bory.pm.mapper.PmProjectCostRecordMapper;
import com.bory.pm.mapper.PmProjectDeliverableMapper;
import com.bory.pm.mapper.PmProjectIssueMapper;
import com.bory.pm.mapper.PmProjectMapper;
import com.bory.pm.mapper.PmProjectMemberMapper;
import com.bory.pm.mapper.PmProjectStatusLogMapper;
import com.bory.pm.mapper.PmProjectTaskMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * 项目级读写权限（SM-5.9-005 / SM-5.12-016）：非成员读写项目及任务子资源一律 403，
 * 负责人可管理项目本体，在项成员可写子资源但不可管理项目本体。
 */
class PmProjectAccessControlTest
{
    private static final Long USER_ID = 9L;

    private PmProjectMapper projectMapper;
    private PmProjectMemberMapper memberMapper;
    private ISysRoleService roleService;
    private PmProjectServiceImpl service;
    private MockedStatic<SecurityUtils> security;

    @BeforeEach
    void setUp()
    {
        projectMapper = mock(PmProjectMapper.class);
        memberMapper = mock(PmProjectMemberMapper.class);
        roleService = mock(ISysRoleService.class);
        when(roleService.selectRoleListByUserId(USER_ID)).thenReturn(List.of());
        service = new PmProjectServiceImpl(projectMapper,
                mock(PmProjectStatusLogMapper.class),
                mock(PmProjectTaskMapper.class),
                memberMapper,
                mock(PmProjectIssueMapper.class),
                mock(PmProjectDeliverableMapper.class),
                mock(PmProjectCostRecordMapper.class),
                mock(PmProjectBudgetMapper.class),
                mock(ICustomerService.class),
                mock(IMaterialService.class),
                mock(ISysUserService.class),
                roleService,
                mock(BusinessNumberService.class));
        security = mockStatic(SecurityUtils.class);
        security.when(SecurityUtils::getUserId).thenReturn(USER_ID);
        security.when(() -> SecurityUtils.isAdmin(USER_ID)).thenReturn(false);
    }

    @AfterEach
    void tearDown()
    {
        security.close();
    }

    @Test
    void nonMemberCannotReadWriteOrAdminProject()
    {
        when(projectMapper.selectById(1L)).thenReturn(project(8L));
        when(memberMapper.selectCount(any())).thenReturn(0L);

        assertFalse(service.canReadProject(1L));
        assertFalse(service.canWriteProject(1L));
        assertFalse(service.canAdminProject(1L));
        assertThrows(ServiceException.class, () -> service.requireProjectReadAccess(1L));
        assertThrows(ServiceException.class, () -> service.requireProjectWriteAccess(1L));
        assertThrows(ServiceException.class, () -> service.requireEditableProject(1L));
        assertThrows(ServiceException.class, () -> service.requireProjectAdminAccess(1L));
    }

    @Test
    void ownerCanWriteAndAdminProject()
    {
        when(projectMapper.selectById(1L)).thenReturn(project(USER_ID));

        assertTrue(service.canWriteProject(1L));
        assertTrue(service.canAdminProject(1L));
        assertEquals(1L, service.requireEditableProject(1L).getId());
    }

    @Test
    void activeMemberCanWriteSubResourcesButCannotAdminProject()
    {
        when(projectMapper.selectById(1L)).thenReturn(project(8L));
        when(memberMapper.selectCount(any())).thenReturn(1L);

        assertTrue(service.canWriteProject(1L));
        assertFalse(service.canAdminProject(1L));
        service.requireProjectWriteAccess(1L);
        assertThrows(ServiceException.class, () -> service.requireProjectAdminAccess(1L));
    }

    @Test
    void allDataScopeUserBypassesMembership()
    {
        security.when(() -> SecurityUtils.isAdmin(USER_ID)).thenReturn(true);

        assertTrue(service.canWriteProject(1L));
        assertTrue(service.canAdminProject(1L));
    }

    private PmProject project(Long ownerUserId)
    {
        PmProject project = new PmProject();
        project.setId(1L);
        project.setProjectName("测试项目");
        project.setOwnerUserId(ownerUserId);
        project.setStatus(PmConstants.PROJECT_DRAFT);
        return project;
    }
}
