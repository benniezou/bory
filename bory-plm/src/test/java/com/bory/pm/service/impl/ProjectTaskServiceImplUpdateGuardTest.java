package com.bory.pm.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.slf4j.MDC;

import com.bory.common.exception.ServiceException;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.ProjectTaskLog;
import com.bory.pm.domain.dto.TaskSaveDTO;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.mapper.ProjectTaskDependencyMapper;
import com.bory.pm.mapper.ProjectTaskLogMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.mapper.ProjectTaskMemberMapper;
import com.bory.pm.service.IProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IUserService;

/**
 * 任务编辑通道守卫（P4-028 零约束接口补最小校验）：
 * 终态（COMPLETED/CANCELLED）任务不得再经 edit 改名/改期/换成员，
 * 与阶段/里程碑/需求/问题的"终态只读"惯例对齐；日期先后按合并态校验，
 * 修复单边提交结束时间绕过先后校验的旁路。
 *
 * @author bory
 */
class ProjectTaskServiceImplUpdateGuardTest
{
    private static final Long PROJECT_ID = 7L;
    private static final Long TASK_ID = 31L;
    private static final Long OPERATOR = 111L;

    private ProjectTaskMapper taskMapper;
    private ProjectTaskLogMapper taskLogMapper;
    private ProjectTaskServiceImpl service;

    /** 模拟 HTTP 请求线程上 TraceIdFilter 已写入的 traceId */
    private static final String TRACE_ID = "req-trace-n181";

    @BeforeEach
    void setUp()
    {
        taskMapper = mock(ProjectTaskMapper.class);
        taskLogMapper = mock(ProjectTaskLogMapper.class);
        service = new ProjectTaskServiceImpl(taskMapper,
                mock(ProjectTaskMemberMapper.class),
                mock(ProjectTaskDependencyMapper.class),
                taskLogMapper,
                mock(ProjectPhaseMapper.class),
                mock(IProjectService.class),
                mock(BusinessNumberService.class),
                mock(IUserService.class));
        MDC.put(TraceIdFilter.TRACE_ID_KEY, TRACE_ID);
    }

    @AfterEach
    void clearTrace()
    {
        MDC.remove(TraceIdFilter.TRACE_ID_KEY);
    }

    @Test
    void updateRejectsCompletedTask()
    {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(ProjectConstants.TASK_COMPLETED));

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateTask(dto()));
        assertEquals("已完成或已取消的任务不允许修改", e.getMessage());
        verify(taskMapper, never()).updateById(any(ProjectTask.class));
    }

    @Test
    void updateRejectsCancelledTask()
    {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(ProjectConstants.TASK_CANCELLED));

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateTask(dto()));
        assertEquals("已完成或已取消的任务不允许修改", e.getMessage());
        verify(taskMapper, never()).updateById(any(ProjectTask.class));
    }

    @Test
    void updateRejectsSingleSideDateInversion()
    {
        ProjectTask task = task(ProjectConstants.TASK_TODO);
        task.setPlannedStartAt(LocalDateTime.of(2026, 1, 10, 9, 0));
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        TaskSaveDTO dto = dto();
        // 只提交结束时间且早于库内开始时间：旧实现只校验双端同传，单边提交可绕过
        dto.setPlannedEndAt(LocalDateTime.of(2026, 1, 1, 9, 0));

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateTask(dto));
        assertEquals("计划结束时间不能早于计划开始时间", e.getMessage());
        verify(taskMapper, never()).updateById(any(ProjectTask.class));
    }

    @Test
    void updateAllowsPartialDateUpdateWithinBound()
    {
        ProjectTask task = task(ProjectConstants.TASK_TODO);
        task.setPlannedStartAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        task.setPlannedEndAt(LocalDateTime.of(2026, 1, 10, 18, 0));
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(taskMapper.updateById(any(ProjectTask.class))).thenReturn(1);
        TaskSaveDTO dto = dto();
        dto.setPlannedEndAt(LocalDateTime.of(2026, 1, 5, 18, 0));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            assertTrue(service.updateTask(dto));
        }
        verify(taskMapper).updateById(any(ProjectTask.class));
        ArgumentCaptor<ProjectTaskLog> captor = ArgumentCaptor.forClass(ProjectTaskLog.class);
        verify(taskLogMapper).insert(captor.capture());
        assertEquals(TRACE_ID, captor.getValue().getTraceId());
    }

    /** 无 MDC 的线程（调度触发且未补 traceId）不得凭空造一个 id 写进审计列 */
    @Test
    void updateTaskWithoutRequestContextLeavesTraceIdNull()
    {
        MDC.remove(TraceIdFilter.TRACE_ID_KEY);
        ProjectTask task = task(ProjectConstants.TASK_TODO);
        task.setPlannedStartAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        task.setPlannedEndAt(LocalDateTime.of(2026, 1, 10, 18, 0));
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(taskMapper.updateById(any(ProjectTask.class))).thenReturn(1);
        TaskSaveDTO dto = dto();
        dto.setPlannedEndAt(LocalDateTime.of(2026, 1, 5, 18, 0));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            assertTrue(service.updateTask(dto));
        }
        ArgumentCaptor<ProjectTaskLog> captor = ArgumentCaptor.forClass(ProjectTaskLog.class);
        verify(taskLogMapper).insert(captor.capture());
        assertNull(captor.getValue().getTraceId());
    }

    private static ProjectTask task(String status)
    {
        ProjectTask task = new ProjectTask();
        task.setId(TASK_ID);
        task.setProjectId(PROJECT_ID);
        task.setTaskName("任务");
        task.setStatus(status);
        task.setVersion(1);
        return task;
    }

    private static TaskSaveDTO dto()
    {
        TaskSaveDTO dto = new TaskSaveDTO();
        dto.setId(TASK_ID);
        dto.setVersion(1);
        dto.setTaskName("改名");
        return dto;
    }
}
