package com.bory.pm.service.impl;

import java.lang.reflect.Field;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.ProjectLinkChangeRecorder;
import com.bory.pm.domain.BusProjectLinkChange;
import com.bory.pm.mapper.BusProjectLinkChangeMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * bus_project_link_change 留痕端口实现守卫：字段落列内容、change_reason 必填、
 * changeType 与新旧项目 ID 一致性校验；只追加（0 处 update/delete 调用）。
 */
class ProjectLinkChangeRecorderGuardTest
{
    private BusProjectLinkChangeMapper mapper;

    private ProjectLinkChangeRecorderImpl recorder;

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                BusProjectLinkChange.class);
        mapper = mock(BusProjectLinkChangeMapper.class);
        recorder = new ProjectLinkChangeRecorderImpl();
        Field f = ProjectLinkChangeRecorderImpl.class.getDeclaredField("linkChangeMapper");
        f.setAccessible(true);
        f.set(recorder, mapper);
    }

    private static ProjectLinkChangeRecorder.LinkChange change(String changeType, Long oldId, Long newId, String reason)
    {
        return new ProjectLinkChangeRecorder.LinkChange(ProjectLinkChangeRecorder.BIZ_QMS_TASK, 1L, "IT-1",
                oldId, newId, changeType, reason, 42L, "auditor",
                ProjectLinkChangeRecorder.SOURCE_MANUAL, "OA-1", null);
    }

    @Test
    void bindRowLandsAllColumns()
    {
        recorder.record(change(ProjectLinkChangeRecorder.CHANGE_BIND, null, 100L, "补关联"));
        ArgumentCaptor<BusProjectLinkChange> captor = ArgumentCaptor.forClass(BusProjectLinkChange.class);
        verify(mapper).insert(captor.capture());
        BusProjectLinkChange row = captor.getValue();
        assertNotNull(row.getId());
        assertEquals("QMS_TASK", row.getBizType());
        assertEquals(1L, row.getBizId());
        assertEquals("IT-1", row.getBizNo());
        assertEquals(100L, row.getNewProjectId());
        assertEquals("BIND", row.getChangeType());
        assertEquals("补关联", row.getChangeReason());
        assertEquals(42L, row.getOperatorId());
        assertEquals("auditor", row.getOperatorName());
        assertNotNull(row.getChangeTime());
        assertEquals("MANUAL", row.getSource());
        assertEquals("OA-1", row.getApprovalNo());
    }

    @Test
    void missingReasonRejected()
    {
        assertThrows(ServiceException.class,
                () -> recorder.record(change(ProjectLinkChangeRecorder.CHANGE_BIND, null, 100L, " ")));
        verify(mapper, never()).insert(any(BusProjectLinkChange.class));
    }

    @Test
    void changeTypeMustMatchProjectIds()
    {
        // BIND 缺新项目 / UNBIND 缺旧项目 / REBIND 缺任一，均拒绝落行
        assertThrows(ServiceException.class,
                () -> recorder.record(change(ProjectLinkChangeRecorder.CHANGE_BIND, null, null, "原因")));
        assertThrows(ServiceException.class,
                () -> recorder.record(change(ProjectLinkChangeRecorder.CHANGE_UNBIND, null, null, "原因")));
        assertThrows(ServiceException.class,
                () -> recorder.record(change(ProjectLinkChangeRecorder.CHANGE_REBIND, 1L, null, "原因")));
        verify(mapper, never()).insert(any(BusProjectLinkChange.class));
    }

    @Test
    void systemSourceDefaultsOperatorWhenAnonymous()
    {
        recorder.record(new ProjectLinkChangeRecorder.LinkChange(ProjectLinkChangeRecorder.BIZ_MES_ORDER, 2L, "MO-2",
                null, 200L, ProjectLinkChangeRecorder.CHANGE_BIND, "下推继承", null, null,
                ProjectLinkChangeRecorder.SOURCE_SYSTEM, null, null));
        ArgumentCaptor<BusProjectLinkChange> captor = ArgumentCaptor.forClass(BusProjectLinkChange.class);
        verify(mapper).insert(captor.capture());
        assertEquals(0L, captor.getValue().getOperatorId());
        assertEquals("system", captor.getValue().getOperatorName());
        assertEquals("SYSTEM", captor.getValue().getSource());
    }
}
