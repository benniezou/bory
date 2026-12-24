package com.bory.pm.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.utils.SecurityUtils;
import com.bory.material.service.IMaterialService;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.Project;
import com.bory.pm.domain.ProjectMember;
import com.bory.pm.domain.ProjectStatusLog;
import com.bory.pm.domain.dto.ProjectStatusDTO;
import com.bory.pm.mapper.ProjectBudgetMapper;
import com.bory.pm.mapper.ProjectCostRecordMapper;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.mapper.ProjectIssueMapper;
import com.bory.pm.mapper.ProjectMapper;
import com.bory.pm.mapper.ProjectMemberMapper;
import com.bory.pm.mapper.ProjectStatusLogMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.service.CustomerLookup;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IRoleService;
import com.bory.system.service.IUserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0331：项目域写端点归属守卫。
 * <p>
 * 跨项目越权改/删/状态流转必须 403 拒绝（负责人 / ACTIVE 成员 / 管理员或全量数据权限放行），
 * 下游任务、预算、成本、阶段、结项、变更、研发等域统一经 requireEditableProject 收敛。
 */
class ProjectWriteAccessGuardTest
{
    private static final Long OUTSIDER = 999L;
    private static final Long OWNER = 111L;
    private static final Long MEMBER = 222L;
    private static final Long PROJECT_ID = 7L;

    private ProjectMapper projectMapper;
    private ProjectMemberMapper memberMapper;
    private IRoleService roleService;
    private ProjectStatusLogMapper statusLogMapper;
    private ProjectServiceImpl service;

    /** 模拟 HTTP 请求线程上 TraceIdFilter 已写入的 traceId */
    private static final String TRACE_ID = "req-trace-n181";

    @BeforeEach
    void setUp()
    {
        // 守卫内的 LambdaQueryWrapper 依赖已注册的表元数据
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Project.class);
        TableInfoHelper.initTableInfo(assistant, ProjectMember.class);

        projectMapper = mock(ProjectMapper.class);
        memberMapper = mock(ProjectMemberMapper.class);
        roleService = mock(IRoleService.class);
        statusLogMapper = mock(ProjectStatusLogMapper.class);
        service = new ProjectServiceImpl(
                projectMapper,
                statusLogMapper,
                mock(ProjectTaskMapper.class),
                memberMapper,
                mock(ProjectIssueMapper.class),
                mock(ProjectDeliverableMapper.class),
                mock(ProjectCostRecordMapper.class),
                mock(ProjectBudgetMapper.class),
                mock(CustomerLookup.class),
                mock(IMaterialService.class),
                mock(IUserService.class),
                roleService,
                mock(BusinessNumberService.class));
        MDC.put(TraceIdFilter.TRACE_ID_KEY, TRACE_ID);
    }

    @AfterEach
    void clearTrace()
    {
        MDC.remove(TraceIdFilter.TRACE_ID_KEY);
    }

    private static Project project(String status, Long ownerUserId)
    {
        Project project = new Project();
        project.setId(PROJECT_ID);
        project.setProjectNo("PRJ-0007");
        project.setProjectName("越权测试项目");
        project.setStatus(status);
        project.setOwnerUserId(ownerUserId);
        project.setVersion(1);
        return project;
    }

    /** 当前登录人非管理员、无全量数据权限 */
    private static void stubOrdinaryUser(MockedStatic<SecurityUtils> mocked, Long userId)
    {
        mocked.when(SecurityUtils::getUserId).thenReturn(userId);
        mocked.when(() -> SecurityUtils.isAdmin(anyLong())).thenAnswer(inv ->
                Long.valueOf(1L).equals(inv.getArgument(0)));
    }

    private void stubNoRoles()
    {
        when(roleService.selectRoleListByUserId(anyLong())).thenReturn(List.of());
    }

    @Test
    void updateProject_outsiderForbidden()
    {
        when(projectMapper.selectById(PROJECT_ID))
                .thenReturn(project(ProjectConstants.PROJECT_ACTIVE, OWNER));
        stubNoRoles();
        when(memberMapper.selectCount(any(Wrapper.class))).thenReturn(0L);

        Project input = project(ProjectConstants.PROJECT_ACTIVE, OWNER);
        input.setProjectName("改名");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            stubOrdinaryUser(mocked, OUTSIDER);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.updateProject(input));
            assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
        }
        verify(projectMapper, never()).updateById(any(Project.class));
    }

    @Test
    void deleteProjects_outsiderForbiddenAndBlocksWholeBatch()
    {
        // ids = [本项目草稿, 他人项目草稿]：预校验阶段即拒绝，且不得删除任何一条
        Project foreign = project(ProjectConstants.PROJECT_DRAFT, OWNER);
        foreign.setId(8L);
        when(projectMapper.selectById(PROJECT_ID))
                .thenReturn(project(ProjectConstants.PROJECT_DRAFT, OUTSIDER));
        when(projectMapper.selectById(8L)).thenReturn(foreign);
        stubNoRoles();
        when(memberMapper.selectCount(any(Wrapper.class))).thenReturn(0L);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            stubOrdinaryUser(mocked, OUTSIDER);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.deleteProjects(new Long[]{PROJECT_ID, 8L}));
            assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
        }
        verify(projectMapper, never()).deleteById(anyLong());
    }

    @Test
    void changeStatus_outsiderForbiddenBeforeStateMachine()
    {
        when(projectMapper.selectById(PROJECT_ID))
                .thenReturn(project(ProjectConstants.PROJECT_DRAFT, OWNER));
        stubNoRoles();
        when(memberMapper.selectCount(any(Wrapper.class))).thenReturn(0L);

        ProjectStatusDTO dto = new ProjectStatusDTO();
        dto.setAction(ProjectConstants.ACTION_SUBMIT);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            stubOrdinaryUser(mocked, OUTSIDER);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.changeStatus(PROJECT_ID, dto));
            assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
        }
        verify(projectMapper, never()).update(any(), any());
    }

    @Test
    void requireEditableProject_outsiderForbidden()
    {
        // 下游任务/预算/成本/阶段/结项/变更/研发各域写路径统一收敛于此
        when(projectMapper.selectById(PROJECT_ID))
                .thenReturn(project(ProjectConstants.PROJECT_ACTIVE, OWNER));
        stubNoRoles();
        when(memberMapper.selectCount(any(Wrapper.class))).thenReturn(0L);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            stubOrdinaryUser(mocked, OUTSIDER);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.requireEditableProject(PROJECT_ID));
            assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
        }
    }

    @Test
    void requireProjectWriteAccess_outsiderForbidden()
    {
        when(projectMapper.selectById(PROJECT_ID))
                .thenReturn(project(ProjectConstants.PROJECT_ACTIVE, OWNER));
        stubNoRoles();
        when(memberMapper.selectCount(any(Wrapper.class))).thenReturn(0L);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            stubOrdinaryUser(mocked, OUTSIDER);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.requireProjectWriteAccess(PROJECT_ID));
            assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
            assertTrue(ex.getMessage().contains("无权操作"));
        }
    }

    @Test
    void updateProject_ownerAllowed()
    {
        when(projectMapper.selectById(PROJECT_ID))
                .thenReturn(project(ProjectConstants.PROJECT_ACTIVE, OWNER));
        when(projectMapper.updateById(any(Project.class))).thenReturn(1);
        stubNoRoles();

        Project input = project(ProjectConstants.PROJECT_ACTIVE, OWNER);
        input.setProjectName("改名");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            stubOrdinaryUser(mocked, OWNER);
            assertTrue(service.updateProject(input));
        }
    }

    @Test
    void updateProject_activeMemberAllowed()
    {
        when(projectMapper.selectById(PROJECT_ID))
                .thenReturn(project(ProjectConstants.PROJECT_ACTIVE, OWNER));
        when(projectMapper.updateById(any(Project.class))).thenReturn(1);
        stubNoRoles();
        when(memberMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        Project input = project(ProjectConstants.PROJECT_ACTIVE, OWNER);
        input.setProjectName("改名");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            stubOrdinaryUser(mocked, MEMBER);
            assertTrue(service.updateProject(input));
        }
    }

    @Test
    void requireEditableProject_adminAllowed()
    {
        when(projectMapper.selectById(PROJECT_ID))
                .thenReturn(project(ProjectConstants.PROJECT_ACTIVE, OWNER));
        stubNoRoles();

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(1L);
            mocked.when(() -> SecurityUtils.isAdmin(anyLong())).thenReturn(true);
            assertEquals(ProjectConstants.PROJECT_ACTIVE, service.requireEditableProject(PROJECT_ID).getStatus());
        }
        verify(memberMapper, never()).selectCount(any(Wrapper.class));
    }

    @Test
    void changeStatus_ownerAllowed()
    {
        Project draft = project(ProjectConstants.PROJECT_DRAFT, OWNER);
        draft.setPlanStartDate(java.time.LocalDate.now().minusDays(1));
        draft.setPlanEndDate(java.time.LocalDate.now().plusDays(30));
        when(projectMapper.selectById(PROJECT_ID)).thenReturn(draft);
        when(projectMapper.update(any(), any())).thenReturn(1);
        stubNoRoles();

        ProjectStatusDTO dto = new ProjectStatusDTO();
        dto.setAction(ProjectConstants.ACTION_SUBMIT);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            stubOrdinaryUser(mocked, OWNER);
            assertTrue(service.changeStatus(PROJECT_ID, dto));
        }
        verify(projectMapper).update(any(), any());
        ArgumentCaptor<ProjectStatusLog> captor = ArgumentCaptor.forClass(ProjectStatusLog.class);
        verify(statusLogMapper).insert(captor.capture());
        assertEquals(TRACE_ID, captor.getValue().getTraceId());
    }
}
