package com.bory.pm.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmProjectTask;
import com.bory.pm.domain.dto.PmTaskSaveDTO;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.mapper.PmProjectTaskDependencyMapper;
import com.bory.pm.mapper.PmProjectTaskLogMapper;
import com.bory.pm.mapper.PmProjectTaskMapper;
import com.bory.pm.mapper.PmProjectTaskMemberMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysUserService;

/**
 * 任务编辑通道守卫（P4-028 零约束接口补最小校验）：
 * 终态（COMPLETED/CANCELLED）任务不得再经 edit 改名/改期/换成员，
 * 与阶段/里程碑/需求/问题的"终态只读"惯例对齐；日期先后按合并态校验，
 * 修复单边提交结束时间绕过先后校验的旁路。
 *
 * @author bory
 */
class PmProjectTaskServiceImplUpdateGuardTest
{
    private static final Long PROJECT_ID = 7L;
    private static final Long TASK_ID = 31L;
    private static final Long OPERATOR = 111L;

    private PmProjectTaskMapper taskMapper;
    private PmProjectTaskServiceImpl service;

    @BeforeEach
    void setUp()
    {
        taskMapper = mock(PmProjectTaskMapper.class);
        service = new PmProjectTaskServiceImpl(taskMapper,
                mock(PmProjectTaskMemberMapper.class),
                mock(PmProjectTaskDependencyMapper.class),
                mock(PmProjectTaskLogMapper.class),
                mock(PmProjectPhaseMapper.class),
                mock(IPmProjectService.class),
                mock(BusinessNumberService.class),
                mock(ISysUserService.class));
    }

    @Test
    void updateRejectsCompletedTask()
    {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(PmConstants.TASK_COMPLETED));

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateTask(dto()));
        assertEquals("已完成或已取消的任务不允许修改", e.getMessage());
        verify(taskMapper, never()).updateById(any(PmProjectTask.class));
    }

    @Test
    void updateRejectsCancelledTask()
    {
        when(taskMapper.selectById(TASK_ID)).thenReturn(task(PmConstants.TASK_CANCELLED));

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateTask(dto()));
        assertEquals("已完成或已取消的任务不允许修改", e.getMessage());
        verify(taskMapper, never()).updateById(any(PmProjectTask.class));
    }

    @Test
    void updateRejectsSingleSideDateInversion()
    {
        PmProjectTask task = task(PmConstants.TASK_TODO);
        task.setPlannedStartAt(LocalDateTime.of(2026, 1, 10, 9, 0));
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        PmTaskSaveDTO dto = dto();
        // 只提交结束时间且早于库内开始时间：旧实现只校验双端同传，单边提交可绕过
        dto.setPlannedEndAt(LocalDateTime.of(2026, 1, 1, 9, 0));

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateTask(dto));
        assertEquals("计划结束时间不能早于计划开始时间", e.getMessage());
        verify(taskMapper, never()).updateById(any(PmProjectTask.class));
    }

    @Test
    void updateAllowsPartialDateUpdateWithinBound()
    {
        PmProjectTask task = task(PmConstants.TASK_TODO);
        task.setPlannedStartAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        task.setPlannedEndAt(LocalDateTime.of(2026, 1, 10, 18, 0));
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(taskMapper.updateById(any(PmProjectTask.class))).thenReturn(1);
        PmTaskSaveDTO dto = dto();
        dto.setPlannedEndAt(LocalDateTime.of(2026, 1, 5, 18, 0));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            assertTrue(service.updateTask(dto));
        }
        verify(taskMapper).updateById(any(PmProjectTask.class));
    }

    private static PmProjectTask task(String status)
    {
        PmProjectTask task = new PmProjectTask();
        task.setId(TASK_ID);
        task.setProjectId(PROJECT_ID);
        task.setTaskName("任务");
        task.setStatus(status);
        task.setVersion(1);
        return task;
    }

    private static PmTaskSaveDTO dto()
    {
        PmTaskSaveDTO dto = new PmTaskSaveDTO();
        dto.setId(TASK_ID);
        dto.setVersion(1);
        dto.setTaskName("改名");
        return dto;
    }
}
