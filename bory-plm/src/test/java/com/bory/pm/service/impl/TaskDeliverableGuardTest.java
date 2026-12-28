package com.bory.pm.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.DeliverableVersion;
import com.bory.pm.domain.ProjectDeliverable;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.TaskDeliverable;
import com.bory.pm.domain.dto.TaskDeliverableLinkDTO;
import com.bory.pm.mapper.DeliverableVersionMapper;
import com.bory.pm.mapper.ProjectDeliverableMapper;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.mapper.TaskDeliverableMapper;
import com.bory.pm.service.IProjectService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 任务-交付物关系守卫（pm-spec §1.4/§3，A03 §8.1 四关系 + 五条完成规则落点）：
 * 关系仅 PRODUCES/CONTRIBUTES/USES/VERIFIES（C5 采用 A03 四值）；一期 (task_id,
 * deliverable_id) 两列唯一（C6）；primary_flag 仅 PRODUCES 且同一交付物全局唯一主关系
 * （完成规则①④，防进度重复计入）；listUnsatisfiedProduces 落完成规则①⑤。
 *
 * @author bory
 */
class TaskDeliverableGuardTest
{
    private static final Long TASK_ID = 31L;
    private static final Long PROJECT_ID = 7L;
    private static final Long DELIVERABLE_ID = 11L;

    private TaskDeliverableMapper linkMapper;
    private ProjectTaskMapper taskMapper;
    private ProjectDeliverableMapper deliverableMapper;
    private DeliverableVersionMapper versionMapper;
    private IProjectService projectService;
    private TaskDeliverableServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, TaskDeliverable.class);
        TableInfoHelper.initTableInfo(assistant, ProjectTask.class);
        TableInfoHelper.initTableInfo(assistant, ProjectDeliverable.class);
        TableInfoHelper.initTableInfo(assistant, DeliverableVersion.class);

        linkMapper = mock(TaskDeliverableMapper.class);
        taskMapper = mock(ProjectTaskMapper.class);
        deliverableMapper = mock(ProjectDeliverableMapper.class);
        versionMapper = mock(DeliverableVersionMapper.class);
        projectService = mock(IProjectService.class);
        service = new TaskDeliverableServiceImpl(linkMapper, taskMapper, deliverableMapper,
                versionMapper, projectService);

        ProjectTask task = new ProjectTask();
        task.setId(TASK_ID);
        task.setProjectId(PROJECT_ID);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(deliverableMapper.selectById(DELIVERABLE_ID)).thenReturn(deliverable(DELIVERABLE_ID,
                ProjectConstants.DELIVERY_PLANNED));
    }

    private static ProjectDeliverable deliverable(Long id, String deliveryStatus)
    {
        ProjectDeliverable deliverable = new ProjectDeliverable();
        deliverable.setId(id);
        deliverable.setProjectId(PROJECT_ID);
        deliverable.setDeliveryStatus(deliveryStatus);
        return deliverable;
    }

    private TaskDeliverableLinkDTO linkDto(String relation, Integer primaryFlag)
    {
        TaskDeliverableLinkDTO dto = new TaskDeliverableLinkDTO();
        dto.setDeliverableId(DELIVERABLE_ID);
        dto.setRelationType(relation);
        dto.setPrimaryFlag(primaryFlag);
        return dto;
    }

    /* ================= 四值与唯一性 ================= */

    @Test
    void relationMustBeOneOfFourA03Values()
    {
        // C5：AUDIT-002 旧三值 PRODUCE/REVIEW/CONSUME 不再接受
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.link(TASK_ID, linkDto("PRODUCE", 0)));
        assertTrue(e.getMessage().contains("PRODUCES/CONTRIBUTES/USES/VERIFIES"));
    }

    @Test
    void taskDeliverableTwoColumnUnique()
    {
        when(linkMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.link(TASK_ID, linkDto("PRODUCES", 0)));
        assertTrue(e.getMessage().contains("两列唯一"));
    }

    @Test
    void deliverableMustBelongToSameProject()
    {
        ProjectDeliverable other = deliverable(DELIVERABLE_ID, ProjectConstants.DELIVERY_PLANNED);
        other.setProjectId(8L);
        when(deliverableMapper.selectById(DELIVERABLE_ID)).thenReturn(other);
        assertThrows(ServiceException.class, () -> service.link(TASK_ID, linkDto("USES", 0)));
    }

    /* ================= primary 防重复计入（完成规则①④） ================= */

    @Test
    void primaryFlagOnlyForProduces()
    {
        when(linkMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.link(TASK_ID, linkDto("CONTRIBUTES", 1)));
        assertTrue(e.getMessage().contains("PRODUCES"));
    }

    @Test
    void primaryOccupiedByAnotherTaskRejected()
    {
        // 第一次 count=两列重复检查（0），第二次 count=交付物 primary 占用检查（1）
        when(linkMapper.selectCount(any(Wrapper.class))).thenReturn(0L, 1L);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.link(TASK_ID, linkDto("PRODUCES", 1)));
        assertTrue(e.getMessage().contains("primary_flag"));
    }

    @Test
    void happyPathLinkRecordsOperatorAndPrimaryFlag()
    {
        when(linkMapper.selectCount(any(Wrapper.class))).thenReturn(0L, 0L);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("worker");
            service.link(TASK_ID, linkDto("PRODUCES", 1));
        }
        ArgumentCaptor<TaskDeliverable> captor = ArgumentCaptor.forClass(TaskDeliverable.class);
        verify(linkMapper).insert(captor.capture());
        TaskDeliverable row = captor.getValue();
        assertEquals(ProjectConstants.RELATION_PRODUCES, row.getRelationType());
        assertEquals(1, row.getPrimaryFlag());
        assertEquals("worker", row.getLinkedBy());
        assertTrue(row.getLinkedAt() != null);
    }

    /* ================= 完成规则①⑤：未满足 PRODUCES 清单 ================= */

    @Test
    void unsatisfiedProducesFiltersAcceptedVersionsAndValidDelivery()
    {
        TaskDeliverable producesA = new TaskDeliverable();
        producesA.setTaskId(TASK_ID);
        producesA.setDeliverableId(101L);
        producesA.setRelationType(ProjectConstants.RELATION_PRODUCES);
        TaskDeliverable producesB = new TaskDeliverable();
        producesB.setTaskId(TASK_ID);
        producesB.setDeliverableId(102L);
        producesB.setRelationType(ProjectConstants.RELATION_PRODUCES);
        when(linkMapper.selectList(any(Wrapper.class))).thenReturn(List.of(producesA, producesB));

        when(deliverableMapper.selectList(any(Wrapper.class))).thenReturn(List.of(
                deliverable(101L, ProjectConstants.DELIVERY_IN_REVIEW),   // 无 ACCEPTED 版本 → 未满足
                deliverable(102L, ProjectConstants.DELIVERY_WAIVED)));    // 豁免留痕视为满足（规则⑤）
        DeliverableVersion accepted = new DeliverableVersion();
        accepted.setDeliverableId(101L);
        accepted.setSubmitStatus(ProjectConstants.VERSION_ACCEPTED);
        when(versionMapper.selectList(any(Wrapper.class))).thenReturn(List.of(accepted));

        assertTrue(service.listUnsatisfiedProduces(TASK_ID).isEmpty(),
                "A 有 ACCEPTED 版本行、B 已豁免，均视为满足");
    }

    @Test
    void unsatisfiedProducesReportsMissingDeliverables()
    {
        TaskDeliverable produces = new TaskDeliverable();
        produces.setTaskId(TASK_ID);
        produces.setDeliverableId(101L);
        produces.setRelationType(ProjectConstants.RELATION_PRODUCES);
        when(linkMapper.selectList(any(Wrapper.class))).thenReturn(List.of(produces));
        when(deliverableMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(deliverable(101L, ProjectConstants.DELIVERY_PLANNED)));
        when(versionMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        assertEquals(List.of(101L), service.listUnsatisfiedProduces(TASK_ID));
    }

    /* ================= 解除 ================= */

    @Test
    void unlinkRequiresExistingRow()
    {
        when(linkMapper.selectById(99L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.unlink(99L));
    }

    @Test
    void unlinkFromTaskRejectsMismatchedTask()
    {
        TaskDeliverable link = new TaskDeliverable();
        link.setId(99L);
        link.setTaskId(88L);
        when(linkMapper.selectById(99L)).thenReturn(link);

        ServiceException e = assertThrows(ServiceException.class, () -> service.unlink(TASK_ID, 99L));
        assertTrue(e.getMessage().contains("不属于指定任务"));
        verify(linkMapper, never()).deleteById(99L);
    }

    /* ================= 交付物侧任务关系列表 ================= */

    @Test
    void listByDeliverableChecksReadAccess()
    {
        TaskDeliverable link = new TaskDeliverable();
        link.setTaskId(TASK_ID);
        link.setDeliverableId(DELIVERABLE_ID);
        when(linkMapper.selectList(any(Wrapper.class))).thenReturn(List.of(link));

        List<TaskDeliverable> rows = service.listByDeliverable(DELIVERABLE_ID);
        assertEquals(1, rows.size());
        verify(projectService).requireProjectReadAccess(PROJECT_ID);
    }

    @Test
    void listByDeliverableRejectsMissingDeliverable()
    {
        when(deliverableMapper.selectById(98L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.listByDeliverable(98L));
    }
}
