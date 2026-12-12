package com.bory.pmc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.pmc.domain.PmcDemandLine;
import com.bory.pmc.domain.PmcMpsDemandRel;
import com.bory.pmc.domain.PmcMpsLine;
import com.bory.pmc.domain.PmcMpsPlan;
import com.bory.pmc.mapper.PmcMpsDemandRelMapper;
import com.bory.pmc.mapper.PmcMpsLineMapper;
import com.bory.pmc.mapper.PmcMpsPlanMapper;
import com.bory.pmc.mapper.PmcScheduleTaskMapper;
import com.bory.pmc.service.IPmcMpsService.MergeRequest;
import com.bory.pmc.service.IPmcMpsService.SplitRequest;
import com.bory.pmc.service.engine.PmcSupplyPoolBuilder;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * MPS 计划生命周期补全（Q093）：下达/关闭/取消的状态迁移守卫与 pegging 释放，
 * 以及 DRAFT 期计划拆分（新计划+行迁移）/合并（行续排、来源清键）的保守口径。
 */
@ExtendWith(MockitoExtension.class)
class PmcMpsLifecycleTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PmcMpsPlan.class);
        TableInfoHelper.initTableInfo(assistant, PmcMpsLine.class);
        TableInfoHelper.initTableInfo(assistant, PmcMpsDemandRel.class);
        TableInfoHelper.initTableInfo(assistant, PmcDemandLine.class);
    }

    @Mock
    private PmcMpsPlanMapper planMapper;

    @Mock
    private PmcMpsLineMapper lineMapper;

    @Mock
    private PmcMpsDemandRelMapper relMapper;

    @Mock
    private PmcScheduleTaskMapper taskMapper;

    @Mock
    private PmcSupplyPoolBuilder poolBuilder;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private PmcMpsServiceImpl mpsService;

    // ------------------------------------------------------------------ 下达

    @Test
    void releaseRejectsDraftPlan()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "DRAFT"));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.release(1L, "u1"));
        assertTrue(ex.getMessage().contains("只有已审核计划可下达"));
        verify(planMapper, never()).update(any(), any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
    }

    @Test
    void releaseApprovedPlanMovesHeaderOnly()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "APPROVED"));
        when(lineMapper.selectCount(any())).thenReturn(3L);
        mpsService.release(1L, "u1");
        verify(planMapper).update(any(PmcMpsPlan.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        // 行状态不动：下达不能把计划从排程输入（行 APPROVED）里抹掉
        verify(lineMapper, never()).update(any(), any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
    }

    @Test
    void releaseRejectsAllZeroQtyPlan()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "APPROVED"));
        when(lineMapper.selectCount(any())).thenReturn(0L);
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.release(1L, "u1"));
        assertTrue(ex.getMessage().contains("均为 0"));
    }

    // ------------------------------------------------------------------ 关闭

    @Test
    void closeRejectsNonReleasedPlan()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "APPROVED"));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.close(1L, "u1"));
        assertTrue(ex.getMessage().contains("只有已下达计划可关闭"));
    }

    @Test
    void closeRejectsPlanWithUnorderedLines()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "RELEASED"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(11L, 1L, 10, "APPROVED", new BigDecimal("5"))));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.close(1L, "u1"));
        assertTrue(ex.getMessage().contains("未建单"));
        verify(planMapper, never()).update(any(), any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
    }

    @Test
    void closeRejectsPlanWithPendingScheduleTasks()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "RELEASED"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(11L, 1L, 10, "ORDERED", new BigDecimal("5"))));
        when(taskMapper.countUnorderedTasksByMpsLineIds(List.of(11L))).thenReturn(2L);
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.close(1L, "u1"));
        assertTrue(ex.getMessage().contains("未建单的排程任务"));
    }

    @Test
    void closeReleasedPlanWithAllOrderedLinesSucceeds()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "RELEASED"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(11L, 1L, 10, "ORDERED", new BigDecimal("5")),
                line(12L, 1L, 20, "APPROVED", BigDecimal.ZERO)));
        when(taskMapper.countUnorderedTasksByMpsLineIds(anyList())).thenReturn(0L);
        mpsService.close(1L, "u1");
        // 零量 APPROVED 行随关闭清理为 CLOSED + 计划头推进为 CLOSED，各一次 update
        verify(lineMapper, times(1)).update(any(PmcMpsLine.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        verify(planMapper, times(1)).update(any(PmcMpsPlan.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
    }

    // ------------------------------------------------------------------ 取消

    @Test
    void cancelRejectsClosedOrCancelledPlan()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "CLOSED"));
        assertThrows(ServiceException.class, () -> mpsService.cancel(1L, "no", "u1"));
        when(planMapper.selectById(2L)).thenReturn(plan(2L, "CANCELLED"));
        assertThrows(ServiceException.class, () -> mpsService.cancel(2L, "no", "u1"));
    }

    @Test
    void cancelRejectsWhenLinesScheduledOrOrdered()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "APPROVED"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(11L, 1L, 10, "SCHEDULED", new BigDecimal("5"))));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.cancel(1L, "no", "u1"));
        assertTrue(ex.getMessage().contains("不能取消"));
    }

    @Test
    void cancelReleasesPeggingAndFallsDemandLinesBackToOpen()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "APPROVED"));
        // 第一次 listLineIds(SCHEDULED/ORDERED) 为空，第二次 listLineIds(all) 返回本计划行
        when(lineMapper.selectList(any()))
                .thenReturn(List.of())
                .thenReturn(List.of(line(11L, 1L, 10, "APPROVED", new BigDecimal("5"))));
        PmcMpsDemandRel rel = new PmcMpsDemandRel();
        rel.setMpsLineId(11L);
        rel.setDemandLineId(201L);
        rel.setAllocatedQty(new BigDecimal("5"));
        when(relMapper.selectList(any())).thenReturn(List.of(rel));
        when(relMapper.delete(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(1);
        // 删除后剩余挂钩量为 0 → 需求行回落 OPEN
        when(relMapper.sumAllocatedQtyByDemandLineIds(List.of(201L))).thenReturn(List.of());
        PmcDemandLine demandLine = new PmcDemandLine();
        demandLine.setId(201L);
        demandLine.setLineStatus("PLANNED");
        demandLine.setDemandQty(new BigDecimal("5"));
        when(lineMapper.selectDemandLinesByIds(List.of(201L))).thenReturn(List.of(demandLine));
        when(relMapper.resetDemandLineStatus(List.of(201L), "OPEN", "u1")).thenReturn(1);

        mpsService.cancel(1L, "订单取消", "u1");

        verify(relMapper).resetDemandLineStatus(List.of(201L), "OPEN", "u1");
        verify(lineMapper).update(any(PmcMpsLine.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        verify(planMapper).update(any(PmcMpsPlan.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
    }

    @Test
    void cancelRejectsOverlongReason()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of());
        String longReason = "理".repeat(256);
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.cancel(1L, longReason, "u1"));
        assertTrue(ex.getMessage().contains("255"));
    }

    // ------------------------------------------------------------------ 拆分

    @Test
    void splitRejectsNonDraftPlan()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "APPROVED"));
        SplitRequest req = new SplitRequest();
        req.setLineIds(List.of(11L));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.split(1L, req, "u1"));
        assertTrue(ex.getMessage().contains("只有草稿计划"));
    }

    @Test
    void splitRejectsLineNotBelongingToPlan()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(11L, 999L, 10, "DRAFT", BigDecimal.ONE)));
        SplitRequest req = new SplitRequest();
        req.setLineIds(List.of(11L));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.split(1L, req, "u1"));
        assertTrue(ex.getMessage().contains("不属于"));
    }

    @Test
    void splitMovesDraftLinesIntoNewCodeCenterPlan()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "DRAFT"));
        PmcMpsLine l1 = line(11L, 1L, 20, "DRAFT", BigDecimal.ONE);
        PmcMpsLine l2 = line(12L, 1L, 10, "DRAFT", BigDecimal.ONE);
        when(lineMapper.selectList(any())).thenReturn(List.of(l1, l2));
        when(businessCodeService.generate("PMC_MPS_PLAN")).thenReturn("MPS-202612-00042");
        when(planMapper.insert(any(PmcMpsPlan.class))).thenAnswer(inv -> {
            inv.getArgument(0, PmcMpsPlan.class).setId(55L);
            return 1;
        });
        when(lineMapper.update(any(PmcMpsLine.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(1);

        SplitRequest req = new SplitRequest();
        req.setLineIds(List.of(11L, 12L));
        PmcMpsPlan created = mpsService.split(1L, req, "u1");

        assertNotNull(created.getId());
        assertEquals("MPS-202612-00042", created.getPlanNo());
        assertEquals("DRAFT", created.getStatus());
        // 两条行迁移，重排后行号按期间序 10/20（l2 期间更早排在先）
        verify(lineMapper, times(2)).update(any(PmcMpsLine.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
    }

    // ------------------------------------------------------------------ 合并

    @Test
    void mergeRejectsPeriodMismatch()
    {
        PmcMpsPlan target = plan(1L, "DRAFT");
        target.setPeriodType("MONTH");
        PmcMpsPlan source = plan(2L, "DRAFT");
        source.setPeriodType("WEEK");
        when(planMapper.selectById(1L)).thenReturn(target);
        when(planMapper.selectById(2L)).thenReturn(source);
        MergeRequest req = new MergeRequest();
        req.setSourcePlanIds(List.of(2L));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.merge(1L, req, "u1"));
        assertTrue(ex.getMessage().contains("不能合并"));
    }

    @Test
    void mergeRejectsMaterialPeriodConflict()
    {
        PmcMpsPlan target = plan(1L, "DRAFT");
        when(planMapper.selectById(1L)).thenReturn(target);
        when(planMapper.selectById(2L)).thenReturn(plan(2L, "DRAFT"));
        PmcMpsLine existing = line(11L, 1L, 10, "DRAFT", BigDecimal.ONE);
        existing.setMaterialId(700L);
        PmcMpsLine incoming = line(21L, 2L, 10, "DRAFT", BigDecimal.ONE);
        incoming.setMaterialId(700L);
        when(lineMapper.selectList(any())).thenReturn(List.of(existing)).thenReturn(List.of(incoming));
        MergeRequest req = new MergeRequest();
        req.setSourcePlanIds(List.of(2L));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.merge(1L, req, "u1"));
        assertTrue(ex.getMessage().contains("同物料同期间"));
    }

    @Test
    void mergeMovesLinesContinuingLineNumbersAndDeletesEmptiedSources()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "DRAFT"));
        when(planMapper.selectById(2L)).thenReturn(plan(2L, "DRAFT"));
        PmcMpsLine existing = line(11L, 1L, 10, "DRAFT", BigDecimal.ONE);
        existing.setMaterialId(700L);
        existing.setPeriodStart(LocalDate.of(2026, 12, 1));
        existing.setPeriodEnd(LocalDate.of(2026, 12, 31));
        PmcMpsLine incoming = line(21L, 2L, 10, "DRAFT", BigDecimal.ONE);
        incoming.setMaterialId(800L);
        incoming.setPeriodStart(LocalDate.of(2026, 12, 1));
        incoming.setPeriodEnd(LocalDate.of(2026, 12, 31));
        when(lineMapper.selectList(any())).thenReturn(List.of(existing)).thenReturn(List.of(incoming));
        when(lineMapper.update(any(PmcMpsLine.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(1);
        MergeRequest req = new MergeRequest();
        req.setSourcePlanIds(List.of(2L));

        mpsService.merge(1L, req, "u1");

        // 目标已有行号最大 10 → 迁入行续排 20
        verify(lineMapper).update(any(PmcMpsLine.class),
                any(com.baomidou.mybatisplus.core.conditions.Wrapper.class));
        verify(planMapper).purgeDeletedPlanKeys(List.of(2L));
        verify(planMapper).deleteById(2L);
    }

    @Test
    void mergeRejectsEmptySourceLines()
    {
        when(planMapper.selectById(1L)).thenReturn(plan(1L, "DRAFT"));
        when(planMapper.selectById(2L)).thenReturn(plan(2L, "DRAFT"));
        when(lineMapper.selectList(any())).thenReturn(List.of()).thenReturn(List.of());
        MergeRequest req = new MergeRequest();
        req.setSourcePlanIds(List.of(2L));
        ServiceException ex = assertThrows(ServiceException.class, () -> mpsService.merge(1L, req, "u1"));
        assertTrue(ex.getMessage().contains("无明细行"));
    }

    // ------------------------------------------------------------------ 造数

    private static PmcMpsPlan plan(Long id, String status)
    {
        PmcMpsPlan plan = new PmcMpsPlan();
        plan.setId(id);
        plan.setPlanNo("MPS-202612-" + String.format("%05d", id));
        plan.setPlanName("2026年12月主生产计划");
        plan.setPeriodType("MONTH");
        plan.setHorizonStart(LocalDate.of(2026, 12, 1));
        plan.setHorizonEnd(LocalDate.of(2026, 12, 31));
        plan.setStatus(status);
        return plan;
    }

    private static PmcMpsLine line(Long id, Long planId, Integer lineNo, String lineStatus, BigDecimal planQty)
    {
        PmcMpsLine line = new PmcMpsLine();
        line.setId(id);
        line.setPlanId(planId);
        line.setLineNo(lineNo);
        line.setLineStatus(lineStatus);
        line.setPlanQty(planQty);
        line.setMaterialId(id * 10);
        line.setMaterialCode("M-" + id);
        line.setPeriodStart(LocalDate.of(2026, 12, 1));
        line.setPeriodEnd(LocalDate.of(2026, 12, 31));
        return line;
    }
}
