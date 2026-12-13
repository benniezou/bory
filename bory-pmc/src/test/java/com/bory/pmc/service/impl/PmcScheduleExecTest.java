package com.bory.pmc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.support.PmcScheduleExecRules;
import com.bory.pmc.domain.vo.PmcMonitorOverviewVO;
import com.bory.pmc.domain.vo.PmcScheduleExecVO;
import com.bory.pmc.mapper.PmcScheduleExecSourceMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * BORY-12-0173 排程执行状态聚合：派生状态、比率空值纪律、漏斗独立桶（纯 Mockito，不启 Spring）。
 * <p>
 * pmc_schedule_task 现网 0 行，本切片唯一的行为验证手段就是这组用例 + XML 列名只读自证；
 * 用例直接构造 mapper 返回的事实行，锁定规则类与服务的口径。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class PmcScheduleExecTest
{
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    @Mock
    private PmcScheduleExecSourceMapper execSourceMapper;

    @InjectMocks
    private PmcScheduleExecServiceImpl execService;

    /** 造事实行：只给派生所需字段，其余按入参 */
    private static PmcScheduleExecVO fact(Long productionOrderId, String moStatus)
    {
        PmcScheduleExecVO vo = new PmcScheduleExecVO();
        vo.setTaskId(1L);
        vo.setScheduleQty(new BigDecimal("100"));
        vo.setProductionOrderId(productionOrderId);
        vo.setMoStatus(moStatus);
        return vo;
    }

    // ---------- 派生状态七档 ----------

    @Test
    void pendingWhenNoOrderLinked()
    {
        PmcScheduleExecVO row = fact(null, null);
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertEquals(PmcScheduleExecRules.EXEC_PENDING, row.getExecStatus());
        assertFalse(row.getOrderMissing());
        // 未建单：工单侧派生全部 null，不静默当 0
        assertNull(row.getProgressRate());
        assertNull(row.getQtyDeviation());
        assertNull(row.getOverPlan());
        assertNull(row.getPassRate());
    }

    @Test
    void orderedWhenMoDraft()
    {
        PmcScheduleExecVO row = fact(10L, "DRAFT");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertEquals(PmcScheduleExecRules.EXEC_ORDERED, row.getExecStatus());
        assertFalse(row.getOrderMissing());
    }

    @Test
    void releasedWhenMoReleased()
    {
        PmcScheduleExecVO row = fact(10L, "RELEASED");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertEquals(PmcScheduleExecRules.EXEC_RELEASED, row.getExecStatus());
    }

    @Test
    void inProgressWhenMoInProgress()
    {
        PmcScheduleExecVO row = fact(10L, "IN_PROGRESS");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertEquals(PmcScheduleExecRules.EXEC_IN_PROGRESS, row.getExecStatus());
        assertFalse(row.getPartialCompleted());
    }

    @Test
    void partialCompletedKeepsInProgressWithFlag()
    {
        PmcScheduleExecVO row = fact(10L, "PARTIAL_COMPLETED");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        // 字典 erp_pmc_schedule_task_status 无 PARTIAL 档且本批禁 DML：归 IN_PROGRESS + 独立标记
        assertEquals(PmcScheduleExecRules.EXEC_IN_PROGRESS, row.getExecStatus());
        assertTrue(row.getPartialCompleted());
    }

    @Test
    void completedWhenMoCompleted()
    {
        PmcScheduleExecVO row = fact(10L, "COMPLETED");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertEquals(PmcScheduleExecRules.EXEC_COMPLETED, row.getExecStatus());
        assertFalse(row.getOverdue()); // 已定局不判超期
    }

    @Test
    void cancelledWhenMoCancelled()
    {
        PmcScheduleExecVO row = fact(10L, "CANCELLED");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertEquals(PmcScheduleExecRules.EXEC_CANCELLED, row.getExecStatus());
    }

    @Test
    void pausedMapsToInProgress()
    {
        // Q096：PAUSED 生产未结束，字典无暂停档，归在途（恢复后回到对应在途状态）
        PmcScheduleExecVO row = fact(10L, "PAUSED");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertEquals(PmcScheduleExecRules.EXEC_IN_PROGRESS, row.getExecStatus());
        assertFalse(row.getPartialCompleted());
    }

    @Test
    void closedMapsToCompleted()
    {
        // Q096：短关闭沿用完工口径收口；字典无 CLOSED 档，未完工量由 MES 工单侧承载
        PmcScheduleExecVO row = fact(10L, "CLOSED");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertEquals(PmcScheduleExecRules.EXEC_COMPLETED, row.getExecStatus());
        assertFalse(row.getOverdue()); // 已定局不判超期
    }

    @Test
    void danglingOrderLinkIsFlaggedNotSilent()
    {
        // 有 production_order_id 但关联不到有效工单（软删/丢失）：状态缺失 ≠ DRAFT
        PmcScheduleExecVO row = fact(10L, null);
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertTrue(row.getOrderMissing());
        assertEquals(PmcScheduleExecRules.EXEC_ORDERED, row.getExecStatus());
        assertNull(row.getProgressRate());
    }

    @Test
    void unknownMoStatusDerivesNullInsteadOfSilentBucket()
    {
        PmcScheduleExecVO row = fact(10L, "SOMETHING_NEW");
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertNull(row.getExecStatus());
        assertFalse(row.getOrderMissing());
        assertNull(row.getOverdue()); // 状态未知，超期事实不足
    }

    // ---------- 数量/比率口径 ----------

    @Test
    void overPlanFlaggedWhenCompletedExceedsPlan()
    {
        PmcScheduleExecVO row = fact(10L, "COMPLETED");
        row.setMoPlanQty(new BigDecimal("80"));
        row.setMoCompletedQty(new BigDecimal("100"));
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertTrue(row.getOverPlan());
        // 偏差 = 完工 - 排程量，6 位；orderProgress = 100/80 = 1.2500（比率 4 位）
        assertEquals(new BigDecimal("0.000000"), row.getQtyDeviation());
        assertEquals(new BigDecimal("1.2500"), row.getOrderProgressRate());
        assertEquals(new BigDecimal("1.0000"), row.getProgressRate());
    }

    @Test
    void zeroOrNullDenominatorsYieldNullRates()
    {
        PmcScheduleExecVO row = fact(10L, "IN_PROGRESS");
        row.setMoCompletedQty(new BigDecimal("5"));
        row.setScheduleQty(BigDecimal.ZERO);        // 分母 0
        row.setMoPlanQty(null);                     // 分母缺失
        row.setReportQualifiedQty(BigDecimal.ZERO);
        row.setReportScrapQty(BigDecimal.ZERO);     // 报工总量 0 → 合格率分母 0
        row.setMaterialIssuedQty(new BigDecimal("3"));
        row.setMaterialRequiredQty(BigDecimal.ZERO); // 分母 0
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertNull(row.getProgressRate());
        assertNull(row.getOrderProgressRate());
        assertNull(row.getPassRate());
        assertNull(row.getIssueRate());
        assertNull(row.getOverPlan());
    }

    @Test
    void passRateUsesQualifiedOverTotalWithScrapColumnIntact()
    {
        PmcScheduleExecVO row = fact(10L, "IN_PROGRESS");
        row.setReportQualifiedQty(new BigDecimal("90"));
        row.setReportScrapQty(new BigDecimal("10"));
        row.setMaterialIssuedQty(new BigDecimal("60"));
        row.setMaterialRequiredQty(new BigDecimal("80"));
        PmcScheduleExecRules.applyDerived(row, TODAY);

        // 合格率 = 90/(90+10)，scrap 保留独立列不相乘吞并
        assertEquals(new BigDecimal("0.9000"), row.getPassRate());
        assertEquals(new BigDecimal("10"), row.getReportScrapQty());
        assertEquals(new BigDecimal("0.7500"), row.getIssueRate());
    }

    @Test
    void overdueComputedForOpenTaskPastPlanEnd()
    {
        PmcScheduleExecVO row = fact(10L, "IN_PROGRESS");
        row.setPlanEndDate(TODAY.minusDays(3));
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertTrue(row.getOverdue());
        assertEquals(3, row.getOverdueDays());
    }

    @Test
    void notOverdueWhenPlanEndMissing()
    {
        PmcScheduleExecVO row = fact(10L, "RELEASED");
        row.setPlanEndDate(null);
        PmcScheduleExecRules.applyDerived(row, TODAY);

        assertNull(row.getOverdue()); // 无计划完工日：事实不足，不判 false
        assertNull(row.getOverdueDays());
    }

    // ---------- 服务层：分页派生 + 漏斗独立桶 ----------

    @Test
    void execPageDerivesEveryRow()
    {
        Page<PmcScheduleExecVO> page = new Page<>(1, 10);
        PmcScheduleExecVO row = fact(10L, "DRAFT");
        row.setMoPlanQty(new BigDecimal("50"));
        page.setRecords(List.of(row));
        when(execSourceMapper.selectExecPage(any(), eq(7L), isNull(), eq("MO-1"))).thenReturn(page);

        execService.selectExecPage(page, 7L, null, " MO-1 ");

        verify(execSourceMapper).selectExecPage(any(), eq(7L), isNull(), eq("MO-1"));
        assertEquals(PmcScheduleExecRules.EXEC_ORDERED, page.getRecords().get(0).getExecStatus());
    }

    @Test
    void funnelKeepsLinkMissingAndUnknownOutOfNormalBuckets()
    {
        when(execSourceMapper.selectExecStatusFacts()).thenReturn(List.of(
                fact(null, null),                      // PENDING
                fact(null, null),                      // PENDING
                fact(10L, "DRAFT"),                    // ORDERED
                fact(11L, null),                       // 关联丢失 → LINK_MISSING，不计入 ORDERED
                fact(12L, "FOREIGN_STATUS")));         // 字典外 → taskStatus=null 的未知桶

        List<PmcMonitorOverviewVO.FunnelStat> funnel = execService.execFunnelStats();

        assertEquals(2, count(funnel, "PENDING"));
        assertEquals(1, count(funnel, "ORDERED"));
        assertEquals(1, count(funnel, PmcScheduleExecServiceImpl.BUCKET_LINK_MISSING));
        assertEquals(0, count(funnel, "RELEASED"));
        assertEquals(1, count(funnel, null));
    }

    private static int count(List<PmcMonitorOverviewVO.FunnelStat> funnel, String status)
    {
        return funnel.stream().filter(s -> status == null
                        ? s.getTaskStatus() == null
                        : status.equals(s.getTaskStatus()))
                .map(PmcMonitorOverviewVO.FunnelStat::getTaskCount)
                .findFirst().orElse(-1);
    }
}
