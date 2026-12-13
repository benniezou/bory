package com.bory.pmc.domain.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import com.bory.pmc.domain.vo.PmcScheduleExecVO;

/**
 * PMC 排程任务执行状态派生规则（BORY-12-0173，只读聚合，无副作用）。
 * <p>
 * 派生状态取值域 = 字典 erp_pmc_schedule_task_status（PENDING/ORDERED/RELEASED/
 * IN_PROGRESS/COMPLETED/CANCELLED），由 production_order.mo_status 映射而来。
 * mo_status=PARTIAL_COMPLETED 在字典中无对应值，且本批零 DML 不允许新增字典项，
 * 故归入 IN_PROGRESS 并以 partialCompleted 标记单列，不发明第七个状态码。
 * </p>
 * <p>
 * Q096 新增两态沿用同一纪律：PAUSED 归 IN_PROGRESS（生产未结束、只是挂起，
 * 恢复后回到在途类目）；CLOSED 归 COMPLETED（短关闭口径，PMC 任务状态字典无
 * CLOSED 档位，按下发完成收口，未完工量由 MES 工单侧闭环承载）。
 * </p>
 * <p>
 * 空值纪律：未建单/关联工单缺失/分母 0 的比率为 null，绝不静默当 0；
 * mo_status 出现字典外值时派生状态为 null（未知单列），供漏斗按独立桶呈现。
 * </p>
 * <p>
 * 精度：数量 6 位、比率 4 位，对齐 PmcMonitorServiceImpl 既有口径
 * （QTY_SCALE=6，比率 divide 4 位）。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public final class PmcScheduleExecRules
{
    /** 排程任务状态字典值（erp_pmc_schedule_task_status） */
    public static final String EXEC_PENDING = "PENDING";
    public static final String EXEC_ORDERED = "ORDERED";
    public static final String EXEC_RELEASED = "RELEASED";
    public static final String EXEC_IN_PROGRESS = "IN_PROGRESS";
    public static final String EXEC_COMPLETED = "COMPLETED";
    public static final String EXEC_CANCELLED = "CANCELLED";

    /** 工单状态字典值（erp_mo_status） */
    static final String MO_DRAFT = "DRAFT";
    static final String MO_RELEASED = "RELEASED";
    static final String MO_IN_PROGRESS = "IN_PROGRESS";
    static final String MO_PARTIAL_COMPLETED = "PARTIAL_COMPLETED";
    static final String MO_PAUSED = "PAUSED";
    static final String MO_COMPLETED = "COMPLETED";
    static final String MO_CLOSED = "CLOSED";
    static final String MO_CANCELLED = "CANCELLED";

    /** 数量统一 6 位小数（对齐 PmcMonitorServiceImpl QTY_SCALE 与 decimal(18,6) 约定） */
    private static final int QTY_SCALE = 6;

    /** 比率统一 4 位小数（对齐 PmcMonitorServiceImpl 中 shortage/capacity/qty 比率的 divide 口径） */
    private static final int RATE_SCALE = 4;

    private PmcScheduleExecRules()
    {
    }

    /**
     * 由建单关联与工单状态派生执行状态（纯函数，供看板与漏斗共用）。
     *
     * @param productionOrderId 任务关联工单ID（可空）
     * @param moStatus          关联到的有效工单状态（未建单或工单软删/丢失为 null）
     * @return 字典内状态；未建单=PENDING；有工单ID但状态缺失=ORDERED（关联丢失，另见
     *         {@link #isOrderMissing}）；字典外 mo_status=null（未知，不归类）
     */
    public static String deriveExecStatus(Long productionOrderId, String moStatus)
    {
        if (productionOrderId == null)
        {
            return EXEC_PENDING;
        }
        if (moStatus == null)
        {
            return EXEC_ORDERED;
        }
        switch (moStatus)
        {
            case MO_DRAFT:
                return EXEC_ORDERED;
            case MO_RELEASED:
                return EXEC_RELEASED;
            case MO_IN_PROGRESS:
            case MO_PARTIAL_COMPLETED:
            // Q096 暂停：生产未结束，字典无 PAUSED 档，归在途类目等恢复
            case MO_PAUSED:
                return EXEC_IN_PROGRESS;
            case MO_COMPLETED:
            // Q096 关闭：字典无 CLOSED 档，按短关闭沿用完工口径收口
            case MO_CLOSED:
                return EXEC_COMPLETED;
            case MO_CANCELLED:
                return EXEC_CANCELLED;
            default:
                return null;
        }
    }

    /** 建单关联是否丢失：production_order_id 非空但没关联到有效工单行 */
    public static boolean isOrderMissing(Long productionOrderId, String moStatus)
    {
        return productionOrderId != null && moStatus == null;
    }

    /**
     * 在只读事实行上补齐全部派生字段（状态、标记、比率、偏差、超期）。
     *
     * @param vo    已由 SQL 填好事实字段的看板行
     * @param today 判定超期的基准日（服务层传入 LocalDate.now()，便于测试注入）
     */
    public static void applyDerived(PmcScheduleExecVO vo, LocalDate today)
    {
        String exec = deriveExecStatus(vo.getProductionOrderId(), vo.getMoStatus());
        vo.setExecStatus(exec);
        vo.setOrderMissing(isOrderMissing(vo.getProductionOrderId(), vo.getMoStatus()));
        vo.setPartialCompleted(MO_PARTIAL_COMPLETED.equals(vo.getMoStatus()));

        BigDecimal completed = vo.getMoCompletedQty();
        BigDecimal schedule = vo.getScheduleQty();
        BigDecimal moPlan = vo.getMoPlanQty();

        vo.setQtyDeviation(completed == null || schedule == null
                ? null : completed.subtract(schedule).setScale(QTY_SCALE, RoundingMode.HALF_UP));
        vo.setProgressRate(divide(completed, schedule));
        vo.setOrderProgressRate(divide(completed, moPlan));
        vo.setOverPlan(completed == null || moPlan == null
                ? null : completed.compareTo(moPlan) > 0);

        BigDecimal qualified = vo.getReportQualifiedQty();
        BigDecimal reportScrap = vo.getReportScrapQty();
        BigDecimal reportedTotal = qualified == null || reportScrap == null
                ? null : qualified.add(reportScrap);
        vo.setPassRate(divide(qualified, reportedTotal));
        vo.setIssueRate(divide(vo.getMaterialIssuedQty(), vo.getMaterialRequiredQty()));

        boolean settled = EXEC_COMPLETED.equals(exec) || EXEC_CANCELLED.equals(exec);
        if (exec == null || settled || vo.getPlanEndDate() == null || today == null)
        {
            // 状态未知/已定局/无计划完工日：超期事实不足，单列 null 而非 false
            vo.setOverdue(settled ? Boolean.FALSE : null);
            vo.setOverdueDays(null);
        }
        else
        {
            long days = ChronoUnit.DAYS.between(vo.getPlanEndDate(), today);
            vo.setOverdue(days > 0);
            vo.setOverdueDays(days > 0 ? (int) days : null);
        }
    }

    /**
     * 比率 = numerator / denominator，4 位小数 HALF_UP；
     * 任一为空或分母 ≤ 0 → null（无数据 ≠ 0%，漏斗/看板按 null 单列呈现）。
     */
    private static BigDecimal divide(BigDecimal numerator, BigDecimal denominator)
    {
        if (numerator == null || denominator == null || denominator.signum() <= 0)
        {
            return null;
        }
        return numerator.divide(denominator, RATE_SCALE, RoundingMode.HALF_UP);
    }
}
