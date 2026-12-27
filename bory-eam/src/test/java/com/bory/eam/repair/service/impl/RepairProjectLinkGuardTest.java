package com.bory.eam.repair.service.impl;

import java.lang.reflect.Field;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.ProjectLinkChangeRecorder;
import com.bory.common.port.ProjectRefQueryPort;
import com.bory.eam.repair.domain.AssetRepairRecord;
import com.bory.eam.repair.mapper.AssetRepairRecordMapper;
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
 * 维修工单项目关联守卫（下沉方案 A，EAM 仅显式关联无继承 PM-G79）：
 * 准入矩阵关键格（DRAFT✔/CANCELLED✖/ON_HOLD 需 approval）、CAS 冲突 0 行、留痕行内容。
 */
class RepairProjectLinkGuardTest
{
    private AssetRepairRecordMapper repairMapper;

    private ProjectRefQueryPort projectRefQueryPort;

    private ProjectLinkChangeRecorder recorder;

    private RepairProjectLinkServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                AssetRepairRecord.class);
        repairMapper = mock(AssetRepairRecordMapper.class);
        projectRefQueryPort = mock(ProjectRefQueryPort.class);
        recorder = mock(ProjectLinkChangeRecorder.class);
        service = new RepairProjectLinkServiceImpl();
        inject(service, "repairMapper", repairMapper);
        inject(service, "projectRefQueryPort", projectRefQueryPort);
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

    private static AssetRepairRecord repair(Long id, String repairNo, Long projectId)
    {
        AssetRepairRecord record = new AssetRepairRecord();
        record.setId(id);
        record.setRepairNo(repairNo);
        record.setProjectId(projectId);
        return record;
    }

    @Test
    void bindDraftAllowedAndRecordsAuditRow()
    {
        when(repairMapper.selectById(1L)).thenReturn(repair(1L, "RP-1", null));
        when(projectRefQueryPort.findById(100L)).thenReturn(ref(100L, "DRAFT"));
        when(repairMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        String changeType = service.changeProject(1L, 100L, "改模项目费用归集", null, "repairer");
        assertEquals(ProjectLinkChangeRecorder.CHANGE_BIND, changeType);
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder).record(captor.capture());
        ProjectLinkChangeRecorder.LinkChange change = captor.getValue();
        assertEquals(ProjectLinkChangeRecorder.BIZ_EAM_REPAIR, change.getBizType());
        assertEquals(1L, change.getBizId());
        assertEquals("RP-1", change.getBizNo());
        assertNull(change.getOldProjectId());
        assertEquals(100L, change.getNewProjectId());
        assertEquals("改模项目费用归集", change.getChangeReason());
        assertEquals(ProjectLinkChangeRecorder.SOURCE_MANUAL, change.getSource());
    }

    @Test
    void bindCancelledRejected()
    {
        when(repairMapper.selectById(2L)).thenReturn(repair(2L, "RP-2", null));
        when(projectRefQueryPort.findById(101L)).thenReturn(ref(101L, "CANCELLED"));
        assertThrows(ServiceException.class, () -> service.changeProject(2L, 101L, "挂已取消项目", null, "x"));
        verify(repairMapper, never()).update(any(), any());
        verify(recorder, never()).record(any());
    }

    @Test
    void bindOnHoldRequiresApproval()
    {
        when(repairMapper.selectById(3L)).thenReturn(repair(3L, "RP-3", null));
        when(projectRefQueryPort.findById(102L)).thenReturn(ref(102L, "ON_HOLD"));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.changeProject(3L, 102L, "挂暂停项目", null, "x"));
        assertTrue(e.getMessage().contains("ON_HOLD"));
        when(repairMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        String changeType = service.changeProject(3L, 102L, "挂暂停项目", "OA-3", "x");
        assertEquals(ProjectLinkChangeRecorder.CHANGE_BIND, changeType);
    }

    @Test
    void rebindToOnHoldRejectedEvenWithApproval()
    {
        when(repairMapper.selectById(4L)).thenReturn(repair(4L, "RP-4", 200L));
        when(projectRefQueryPort.findById(201L)).thenReturn(ref(201L, "ON_HOLD"));
        assertThrows(ServiceException.class, () -> service.changeProject(4L, 201L, "改关联", "OA-1", "y"));
        verify(repairMapper, never()).update(any(), any());
    }

    @Test
    void casConflictZeroRowsThrows()
    {
        when(repairMapper.selectById(5L)).thenReturn(repair(5L, "RP-5", 200L));
        when(projectRefQueryPort.findById(202L)).thenReturn(ref(202L, "ACTIVE"));
        when(repairMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(0);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.changeProject(5L, 202L, "并发迁移", null, "y"));
        assertTrue(e.getMessage().contains("并发"));
        verify(recorder, never()).record(any());
    }

    @Test
    void unbindRecordsUnbindRowAndRequiresReason()
    {
        assertThrows(ServiceException.class, () -> service.unbindProject(6L, null, "w"));

        when(repairMapper.selectById(6L)).thenReturn(repair(6L, "RP-6", 300L));
        when(projectRefQueryPort.findById(300L)).thenReturn(ref(300L, "ACTIVE"));
        when(repairMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        service.unbindProject(6L, "误关联清理", "w");
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder).record(captor.capture());
        assertEquals(ProjectLinkChangeRecorder.CHANGE_UNBIND, captor.getValue().getChangeType());
        assertEquals(300L, captor.getValue().getOldProjectId());
        assertNull(captor.getValue().getNewProjectId());
    }
}
