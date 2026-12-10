package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * PMC 计划跟踪趋势点：按日序列的一个点，供前端画折线。
 * <p>
 * 快照侧字段来自全厂快照行（site_id=0），alertNewCount 来自当日新增预警数；
 * 无快照/无新增的日期由服务层补零，保证序列连续。
 * 也复用为「每日新增预警数」聚合查询的直接载体（select date(create_time) as snapshotDate, count(*) as alertNewCount）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcMonitorTrendVO
{
    /** 统计日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate snapshotDate;

    /** 当日已完工任务数 */
    private Integer taskCompleted;

    /** 当日延期任务数 */
    private Integer taskDelayed;

    /** 当日计划数量合计（未取消排程任务口径） */
    private BigDecimal planQty;

    /** 当日已完工数量合计（PMC 关联工单口径） */
    private BigDecimal completedQty;

    /** 当日新增预警数 */
    private Integer alertNewCount;

    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }

    public Integer getTaskCompleted() { return taskCompleted; }
    public void setTaskCompleted(Integer taskCompleted) { this.taskCompleted = taskCompleted; }

    public Integer getTaskDelayed() { return taskDelayed; }
    public void setTaskDelayed(Integer taskDelayed) { this.taskDelayed = taskDelayed; }

    public BigDecimal getPlanQty() { return planQty; }
    public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }

    public BigDecimal getCompletedQty() { return completedQty; }
    public void setCompletedQty(BigDecimal completedQty) { this.completedQty = completedQty; }

    public Integer getAlertNewCount() { return alertNewCount; }
    public void setAlertNewCount(Integer alertNewCount) { this.alertNewCount = alertNewCount; }
}
