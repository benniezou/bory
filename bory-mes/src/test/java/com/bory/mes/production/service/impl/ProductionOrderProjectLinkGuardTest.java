package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.ProjectLinkChangeRecorder;
import com.bory.common.port.ProjectRefQueryPort;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.service.IProductionOrderProjectLinkService;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 生产工单项目关联守卫（下沉方案 A，pm-spec §4.3 准入矩阵关键格 + CAS + 留痕 + PM-G65 继承/级联）。
 * <p>
 * 纯 Mockito：mock 工单 Mapper 与 bory-common 端口，反射注入；
 * LambdaUpdateWrapper 依赖已注册的表元数据，先 TableInfoHelper 预热。
 * </p>
 */
class ProductionOrderProjectLinkGuardTest
{
    private ProductionOrderMapper moMapper;

    private ProjectRefQueryPort projectRefQueryPort;

    private ProjectLinkChangeRecorder recorder;

    private ProductionOrderProjectLinkServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ProductionOrder.class);
        moMapper = mock(ProductionOrderMapper.class);
        projectRefQueryPort = mock(ProjectRefQueryPort.class);
        recorder = mock(ProjectLinkChangeRecorder.class);
        service = new ProductionOrderProjectLinkServiceImpl();
        inject(service, "moMapper", moMapper);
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

    private static ProductionOrder order(Long id, String moNo, Long projectId, Long parentOrderId)
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setId(id);
        mo.setMoNo(moNo);
        mo.setProjectId(projectId);
        mo.setParentOrderId(parentOrderId);
        return mo;
    }

    // ---------- 准入矩阵行①：建单携带 ----------

    @Test
    void createCarryDraftAllowed()
    {
        when(projectRefQueryPort.findById(900L)).thenReturn(ref(900L, "DRAFT"));
        ProductionOrder mo = order(null, null, 900L, null);
        IProductionOrderProjectLinkService.CreateLinkSeed seed = service.prepareForCreate(mo);
        assertEquals(ProjectLinkChangeRecorder.SOURCE_MANUAL, seed.getSource());
        // CANCELLED / CLOSED 拒绝
        when(projectRefQueryPort.findById(901L)).thenReturn(ref(901L, "CANCELLED"));
        ProductionOrder cancelled = order(null, null, 901L, null);
        assertThrows(ServiceException.class, () -> service.prepareForCreate(cancelled));
        when(projectRefQueryPort.findById(902L)).thenReturn(ref(902L, "CLOSED"));
        ProductionOrder closed = order(null, null, 902L, null);
        assertThrows(ServiceException.class, () -> service.prepareForCreate(closed));
    }

    @Test
    void createCarryOnHoldRequiresApproval()
    {
        when(projectRefQueryPort.findById(903L)).thenReturn(ref(903L, "ON_HOLD"));
        ProductionOrder noApproval = order(null, null, 903L, null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.prepareForCreate(noApproval));
        assertTrue(e.getMessage().contains("ON_HOLD"));

        ProductionOrder withApproval = order(null, null, 903L, null);
        withApproval.setProjectApprovalNo("OA-2026-001");
        IProductionOrderProjectLinkService.CreateLinkSeed seed = service.prepareForCreate(withApproval);
        assertEquals("OA-2026-001", seed.getApprovalNo());
    }

    @Test
    void createMissingProjectRejected()
    {
        when(projectRefQueryPort.findById(999L)).thenReturn(null);
        ProductionOrder mo = order(null, null, 999L, null);
        assertThrows(ServiceException.class, () -> service.prepareForCreate(mo));
    }

    // ---------- PM-G65：父单继承（source=SYSTEM 留痕） ----------

    @Test
    void createInheritsParentProjectAndRecordsSystemSource()
    {
        when(moMapper.selectById(10L)).thenReturn(order(10L, "MO-P", 500L, null));
        ProductionOrder child = order(null, null, null, 10L);
        IProductionOrderProjectLinkService.CreateLinkSeed seed = service.prepareForCreate(child);
        assertEquals(500L, child.getProjectId());
        assertEquals(ProjectLinkChangeRecorder.SOURCE_SYSTEM, seed.getSource());

        child.setId(11L);
        child.setMoNo("MO-C");
        service.recordCreateLink(child, seed, "mrp-job");
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder).record(captor.capture());
        ProjectLinkChangeRecorder.LinkChange change = captor.getValue();
        assertEquals(ProjectLinkChangeRecorder.BIZ_MES_ORDER, change.getBizType());
        assertEquals(11L, change.getBizId());
        assertEquals("MO-C", change.getBizNo());
        assertNull(change.getOldProjectId());
        assertEquals(500L, change.getNewProjectId());
        assertEquals(ProjectLinkChangeRecorder.CHANGE_BIND, change.getChangeType());
        assertEquals(ProjectLinkChangeRecorder.SOURCE_SYSTEM, change.getSource());
        assertTrue(change.getChangeReason().contains("MO-P"));
    }

    // ---------- 行③改关联：ON_HOLD 拒绝 + CAS 冲突 0 行 ----------

    @Test
    void rebindToOnHoldRejectedEvenWithApproval()
    {
        when(moMapper.selectById(20L)).thenReturn(order(20L, "MO-20", 500L, null));
        when(projectRefQueryPort.findById(600L)).thenReturn(ref(600L, "ON_HOLD"));
        assertThrows(ServiceException.class,
                () -> service.changeProject(20L, 600L, "迁移项目", "OA-1", "alice"));
        verify(moMapper, never()).update(any(), any());
        verify(recorder, never()).record(any());
    }

    @Test
    void casConflictZeroRowsThrowsAndKeepsAuditSilent()
    {
        when(moMapper.selectById(21L)).thenReturn(order(21L, "MO-21", 500L, null));
        when(projectRefQueryPort.findById(601L)).thenReturn(ref(601L, "ACTIVE"));
        when(moMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(0);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.changeProject(21L, 601L, "并发场景", null, "bob"));
        assertTrue(e.getMessage().contains("并发"));
        verify(recorder, never()).record(any());
    }

    // ---------- 留痕行内容（BIND，NULL→A） ----------

    @Test
    void bindRecordsFullAuditRow()
    {
        when(moMapper.selectById(22L)).thenReturn(order(22L, "MO-22", null, null));
        when(projectRefQueryPort.findById(602L)).thenReturn(ref(602L, "DRAFT"));
        when(moMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        String changeType = service.changeProject(22L, 602L, "补录项目归属", null, "carol");
        assertEquals(ProjectLinkChangeRecorder.CHANGE_BIND, changeType);
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder).record(captor.capture());
        ProjectLinkChangeRecorder.LinkChange change = captor.getValue();
        assertEquals(ProjectLinkChangeRecorder.BIZ_MES_ORDER, change.getBizType());
        assertEquals(22L, change.getBizId());
        assertEquals("MO-22", change.getBizNo());
        assertNull(change.getOldProjectId());
        assertEquals(602L, change.getNewProjectId());
        assertEquals("补录项目归属", change.getChangeReason());
        assertEquals(ProjectLinkChangeRecorder.SOURCE_MANUAL, change.getSource());
        assertEquals("carol", change.getOperatorName());
    }

    @Test
    void bindWithoutReasonRejected()
    {
        when(moMapper.selectById(23L)).thenReturn(order(23L, "MO-23", null, null));
        assertThrows(ServiceException.class, () -> service.changeProject(23L, 602L, " ", null, "dave"));
        verify(recorder, never()).record(any());
    }

    // ---------- PM-G65：父单 REBIND 子树同批受控变更 ----------

    @Test
    void rebindCascadesToSubtreeWithSystemSourceAndSharedApproval()
    {
        ProductionOrder parent = order(30L, "MO-P30", 500L, null);
        when(moMapper.selectById(30L)).thenReturn(parent);
        when(projectRefQueryPort.findById(700L)).thenReturn(ref(700L, "ACTIVE"));
        when(moMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        // 第一层：c1 仍挂旧项目（级联），c2 挂其它项目（不动）；第二层：g1 挂在旧项目下（级联）
        ProductionOrder c1 = order(31L, "MO-C31", 500L, 30L);
        ProductionOrder c2 = order(32L, "MO-C32", 555L, 30L);
        ProductionOrder g1 = order(33L, "MO-G33", 500L, 31L);
        java.util.concurrent.atomic.AtomicInteger selectListCalls =
                new java.util.concurrent.atomic.AtomicInteger();
        when(moMapper.selectList(any())).thenAnswer(invocation ->
                switch (selectListCalls.getAndIncrement())
                {
                    case 0 -> List.of(c1, c2);
                    case 1 -> List.of(g1);
                    default -> List.of();
                });
        service.changeProject(30L, 700L, "项目合并迁移", "OA-9", "erin");

        // 主单 + c1 + g1 各自 CAS 一次；c2 不被更新
        verify(moMapper, times(3)).update(any(), any(LambdaUpdateWrapper.class));
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder, times(3)).record(captor.capture());
        List<ProjectLinkChangeRecorder.LinkChange> rows = captor.getAllValues();
        ProjectLinkChangeRecorder.LinkChange self = rows.get(0);
        assertEquals(ProjectLinkChangeRecorder.CHANGE_REBIND, self.getChangeType());
        assertEquals(ProjectLinkChangeRecorder.SOURCE_MANUAL, self.getSource());
        assertEquals(30L, self.getBizId());
        for (ProjectLinkChangeRecorder.LinkChange child : rows.subList(1, rows.size()))
        {
            assertEquals(ProjectLinkChangeRecorder.SOURCE_SYSTEM, child.getSource());
            assertEquals("OA-9", child.getApprovalNo());
            assertEquals(ProjectLinkChangeRecorder.CHANGE_REBIND, child.getChangeType());
            assertEquals(500L, child.getOldProjectId());
            assertEquals(700L, child.getNewProjectId());
        }
        assertTrue(rows.stream().noneMatch(r -> r.getBizId().equals(32L)), "挂其它项目的子单不得级联");
    }

    // ---------- 行④清空 ----------

    @Test
    void unbindRecordsUnbindRow()
    {
        when(moMapper.selectById(40L)).thenReturn(order(40L, "MO-40", 500L, null));
        when(projectRefQueryPort.findById(500L)).thenReturn(ref(500L, "ACTIVE"));
        when(moMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        service.unbindProject(40L, "误关联清理", "frank");
        ArgumentCaptor<ProjectLinkChangeRecorder.LinkChange> captor =
                ArgumentCaptor.forClass(ProjectLinkChangeRecorder.LinkChange.class);
        verify(recorder).record(captor.capture());
        ProjectLinkChangeRecorder.LinkChange change = captor.getValue();
        assertEquals(ProjectLinkChangeRecorder.CHANGE_UNBIND, change.getChangeType());
        assertEquals(500L, change.getOldProjectId());
        assertNull(change.getNewProjectId());
    }

    @Test
    void unbindOnHoldProjectRejected()
    {
        when(moMapper.selectById(41L)).thenReturn(order(41L, "MO-41", 501L, null));
        when(projectRefQueryPort.findById(501L)).thenReturn(ref(501L, "ON_HOLD"));
        assertThrows(ServiceException.class, () -> service.unbindProject(41L, "随便清", "gina"));
        verify(moMapper, never()).update(any(), any());
    }
}
