package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.exchange.service.IExchangeRateService;
import com.bory.pm.domain.PmProjectCostRecord;
import com.bory.pm.domain.PmProjectTask;
import com.bory.pm.domain.PmProjectTaskDependency;
import com.bory.pm.domain.PmProjectTaskLog;
import com.bory.pm.domain.PmProjectTaskMember;
import com.bory.pm.domain.vo.PmTaskDetailVO;
import com.bory.pm.mapper.PmProjectCostRecordMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.mapper.PmProjectTaskDependencyMapper;
import com.bory.pm.mapper.PmProjectTaskLogMapper;
import com.bory.pm.mapper.PmProjectTaskMapper;
import com.bory.pm.mapper.PmProjectTaskMemberMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysUserService;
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
class PmReadAccessGuardTest
{
    private static final Long PROJECT_ID = 7L;

    private PmProjectTaskMapper taskMapper;
    private PmProjectCostRecordMapper costRecordMapper;
    private IPmProjectService projectService;
    private PmProjectTaskServiceImpl taskService;
    private PmCostServiceImpl costService;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PmProjectTaskMember.class);
        TableInfoHelper.initTableInfo(assistant, PmProjectTaskDependency.class);
        TableInfoHelper.initTableInfo(assistant, PmProjectTaskLog.class);

        taskMapper = mock(PmProjectTaskMapper.class);
        costRecordMapper = mock(PmProjectCostRecordMapper.class);
        projectService = mock(IPmProjectService.class);
        taskService = new PmProjectTaskServiceImpl(
                taskMapper,
                mock(PmProjectTaskMemberMapper.class),
                mock(PmProjectTaskDependencyMapper.class),
                mock(PmProjectTaskLogMapper.class),
                mock(PmProjectPhaseMapper.class),
                projectService,
                mock(BusinessNumberService.class),
                mock(ISysUserService.class));
        costService = new PmCostServiceImpl(
                costRecordMapper,
                projectService,
                mock(IExchangeRateService.class),
                mock(BusinessNumberService.class),
                mock(PmBudgetUsageSupport.class));
    }

    private PmProjectTask task()
    {
        PmProjectTask task = new PmProjectTask();
        task.setId(11L);
        task.setProjectId(PROJECT_ID);
        task.setTaskName("越权测试任务");
        return task;
    }

    private PmProjectCostRecord cost()
    {
        PmProjectCostRecord cost = new PmProjectCostRecord();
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

        PmTaskDetailVO detail = taskService.getTaskDetail(11L);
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
