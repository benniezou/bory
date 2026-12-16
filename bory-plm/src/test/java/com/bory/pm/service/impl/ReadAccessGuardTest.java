package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.exchange.service.IExchangeRateService;
import com.bory.pm.domain.ProjectCostRecord;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.ProjectTaskDependency;
import com.bory.pm.domain.ProjectTaskLog;
import com.bory.pm.domain.ProjectTaskMember;
import com.bory.pm.domain.vo.TaskDetailVO;
import com.bory.pm.mapper.ProjectCostRecordMapper;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.mapper.ProjectTaskDependencyMapper;
import com.bory.pm.mapper.ProjectTaskLogMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.mapper.ProjectTaskMemberMapper;
import com.bory.pm.service.IProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IUserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * P4-048：任务/成本按 ID 读取必须走项目读权限，非成员不得查看任务详情或成本详情。
 */
class ReadAccessGuardTest
{
    private static final Long PROJECT_ID = 7L;

    private ProjectTaskMapper taskMapper;
    private ProjectCostRecordMapper costRecordMapper;
    private IProjectService projectService;
    private ProjectTaskServiceImpl taskService;
    private CostServiceImpl costService;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProjectTaskMember.class);
        TableInfoHelper.initTableInfo(assistant, ProjectTaskDependency.class);
        TableInfoHelper.initTableInfo(assistant, ProjectTaskLog.class);

        taskMapper = mock(ProjectTaskMapper.class);
        costRecordMapper = mock(ProjectCostRecordMapper.class);
        projectService = mock(IProjectService.class);
        taskService = new ProjectTaskServiceImpl(
                taskMapper,
                mock(ProjectTaskMemberMapper.class),
                mock(ProjectTaskDependencyMapper.class),
                mock(ProjectTaskLogMapper.class),
                mock(ProjectPhaseMapper.class),
                projectService,
                mock(BusinessNumberService.class),
                mock(IUserService.class));
        costService = new CostServiceImpl(
                costRecordMapper,
                projectService,
                mock(IExchangeRateService.class),
                mock(BusinessNumberService.class),
                mock(BudgetUsageSupport.class));
    }

    private ProjectTask task()
    {
        ProjectTask task = new ProjectTask();
        task.setId(11L);
        task.setProjectId(PROJECT_ID);
        task.setTaskName("越权测试任务");
        return task;
    }

    private ProjectCostRecord cost()
    {
        ProjectCostRecord cost = new ProjectCostRecord();
        cost.setId(12L);
        cost.setProjectId(PROJECT_ID);
        return cost;
    }

    @Test
    void taskDetailRejectsOutsider()
    {
        when(taskMapper.selectById(11L)).thenReturn(task());
        doThrow(new ServiceException("无权访问该项目", HttpStatus.FORBIDDEN))
                .when(projectService).requireProjectReadAccess(PROJECT_ID);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> taskService.getTaskDetail(11L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
    }

    @Test
    void taskDetailAllowsReadableProject()
    {
        when(taskMapper.selectById(11L)).thenReturn(task());

        TaskDetailVO detail = taskService.getTaskDetail(11L);
        assertEquals(11L, detail.getTask().getId());
    }

    @Test
    void costDetailRejectsOutsider()
    {
        when(costRecordMapper.selectById(12L)).thenReturn(cost());
        doThrow(new ServiceException("无权访问该项目", HttpStatus.FORBIDDEN))
                .when(projectService).requireProjectReadAccess(PROJECT_ID);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> costService.getCostById(12L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
    }

    @Test
    void costDetailAllowsReadableProject()
    {
        when(costRecordMapper.selectById(12L)).thenReturn(cost());

        assertEquals(12L, costService.getCostById(12L).getId());
    }
}
