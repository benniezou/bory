package com.bory.qms.inspection.service.impl;

import java.lang.reflect.Field;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.ProductionOrderProjectRefPort;
import com.bory.common.port.ProjectLinkChangeRecorder;
import com.bory.common.port.ProjectRefQueryPort;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 检验任务项目关联守卫（下沉方案 A）：准入矩阵关键格、CAS 冲突 0 行、留痕行内容、
 * 上游继承只认 productionOrderId（PM-G67）。纯 Mockito，反射注入。
 */
class TaskProjectLinkGuardTest
{
    private InspectionTaskMapper taskMapper;

    private ProjectRefQueryPort projectRefQueryPort;

    private ProductionOrderProjectRefPort moRefPort;

    private ProjectLinkChangeRecorder recorder;

    private InspectionTaskProjectLinkServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                InspectionTask.class);
        taskMapper = mock(InspectionTaskMapper.class);
        projectRefQueryPort = mock(ProjectRefQueryPort.class);
        moRefPort = mock(ProductionOrderProjectRefPort.class);
        recorder = mock(ProjectLinkChangeRecorder.class);
        service = new InspectionTaskProjectLinkServiceImpl();
        inject(service, "taskMapper", taskMapper);
        inject(service, "projectRefQueryPort", projectRefQueryPort);
        inject(service, "productionOrderProjectRefPort", moRefPort);
        inject(service, "linkChangeRecorder", recorder);
    }

    private static void inject(Object target, String field, Object value) throws Exception
    {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static ProjectRefQueryPort.ProjectRef ref(Long id, String status)
    {
        return new ProjectRefQueryPort.ProjectRef(id, "PRJ-" + id, "测试项目", status, "NOT_STARTED");
    }

    private static InspectionTask task(Long id, String taskNo, Long projectId, Long productionOrderId)
    {
        InspectionTask task = new InspectionTask();
        task.setId(id);
        task.setTaskNo(taskNo);
        task.setProjectId(projectId);
        task.setProductionOrderId(productionOrderId);
        return task;
    }

    @Test
    void bindDraftAllowedAndRecordsAuditRow()
    {
        when(taskMapper.selectById(1L)).thenReturn(task(1L, "IT-1", null, null));
        when(projectRefQueryPort.findById(100L)).thenReturn(ref(100L, "DRAFT"));
        when(taskMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        String changeType = service.changeProject(1L, 100L, "挂回项目", null, "inspector");
        assertEquals(ProjectLinkChangeRecorder.CHANGE_BIND, changeType);
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder).record(captor.capture());
        ProjectLinkChangeRecorder.LinkChange change = captor.getValue();
        assertEquals(ProjectLinkChangeRecorder.BIZ_QMS_TASK, change.getBizType());
        assertEquals(1L, change.getBizId());
        assertEquals("IT-1", change.getBizNo());
        assertNull(change.getOldProjectId());
        assertEquals(100L, change.getNewProjectId());
        assertEquals("挂回项目", change.getChangeReason());
        assertEquals(ProjectLinkChangeRecorder.SOURCE_MANUAL, change.getSource());
    }

    @Test
    void bindCancelledRejected()
    {
        when(taskMapper.selectById(2L)).thenReturn(task(2L, "IT-2", null, null));
        when(projectRefQueryPort.findById(101L)).thenReturn(ref(101L, "CANCELLED"));
        assertThrows(ServiceException.class, () -> service.changeProject(2L, 101L, "挂已取消项目", null, "x"));
        verify(taskMapper, never()).update(any(), any());
        verify(recorder, never()).record(any());
    }

    @Test
    void bindOnHoldRequiresApproval()
    {
        when(taskMapper.selectById(3L)).thenReturn(task(3L, "IT-3", null, null));
        when(projectRefQueryPort.findById(102L)).thenReturn(ref(102L, "ON_HOLD"));
        assertThrows(ServiceException.class, () -> service.changeProject(3L, 102L, "挂暂停项目", null, "x"));
        when(taskMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        String changeType = service.changeProject(3L, 102L, "挂暂停项目", "OA-7", "x");
        assertEquals(ProjectLinkChangeRecorder.CHANGE_BIND, changeType);
    }

    @Test
    void casConflictZeroRowsThrows()
    {
        when(taskMapper.selectById(4L)).thenReturn(task(4L, "IT-4", 200L, null));
        when(projectRefQueryPort.findById(201L)).thenReturn(ref(201L, "ACTIVE"));
        when(taskMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(0);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.changeProject(4L, 201L, "并发迁移", null, "y"));
        assertTrue(e.getMessage().contains("并发"));
        verify(recorder, never()).record(any());
    }

    /** PM-G67：继承只认 productionOrderId 上游；无上游拒绝；有上游落 BIND（source=SYSTEM） */
    @Test
    void inheritUsesProductionOrderIdUpstreamOnly()
    {
        when(taskMapper.selectById(5L)).thenReturn(task(5L, "IT-5", null, 30L));
        when(moRefPort.findProjectIdByOrderId(30L)).thenReturn(300L);
        when(projectRefQueryPort.findById(300L)).thenReturn(ref(300L, "ACTIVE"));
        when(taskMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        String changeType = service.inheritFromProductionOrder(5L, "随生产工单归属", "zoe");
        assertEquals(ProjectLinkChangeRecorder.CHANGE_BIND, changeType);
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder).record(captor.capture());
        ProjectLinkChangeRecorder.LinkChange change = captor.getValue();
        assertEquals(ProjectLinkChangeRecorder.SOURCE_SYSTEM, change.getSource());
        assertEquals(300L, change.getNewProjectId());

        // 无上游（IQC 只有 sourceId）→ 拒绝，且不得回退读 sourceId
        when(taskMapper.selectById(6L)).thenReturn(task(6L, "IT-6", null, null));
        InspectionTask iqc = task(6L, "IT-6", null, null);
        iqc.setSourceId(77L);
        when(taskMapper.selectById(6L)).thenReturn(iqc);
        assertThrows(ServiceException.class, () -> service.inheritFromProductionOrder(6L, "尝试继承", "zoe"));
    }

    @Test
    void unbindOnHoldRejectedButDraftAllowed()
    {
        when(taskMapper.selectById(7L)).thenReturn(task(7L, "IT-7", 400L, null));
        when(projectRefQueryPort.findById(400L)).thenReturn(ref(400L, "ON_HOLD"));
        assertThrows(ServiceException.class, () -> service.unbindProject(7L, "清理", "w"));

        when(taskMapper.selectById(8L)).thenReturn(task(8L, "IT-8", 401L, null));
        when(projectRefQueryPort.findById(401L)).thenReturn(ref(401L, "DRAFT"));
        when(taskMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        service.unbindProject(8L, "误关联清理", "w");
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder).record(captor.capture());
        assertEquals(ProjectLinkChangeRecorder.CHANGE_UNBIND, captor.getValue().getChangeType());
        assertNull(captor.getValue().getNewProjectId());
    }
}
