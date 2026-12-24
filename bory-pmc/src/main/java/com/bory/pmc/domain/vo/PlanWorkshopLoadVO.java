package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 排程产能负荷行（车间×日期）：任务占用量 vs 日历产能，用于「超产/满负荷/空闲」三档展示
 * <p>
 * 口径：任务占用 = 覆盖当日的任务量按 plan_start..plan_end 天数均摊后求和（统计该车间全部
 * 未取消任务，跨计划竞争同一产能，不只本计划）；产能 = 当日 WORK 班次 capacity_qty 合计，
 * 未维护日按该车间 WORK 日均产能兜底（capacityEstimated=1），全无日历时产能为 null 并按空闲处理。
 * level：OVER 超产（占用>产能，含产能为 0 的休息日仍有任务）/ FULL 满负荷 / FREE 空闲。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PlanWorkshopLoadVO
{
    /** 车间/产线地点ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long siteId;

    /** 车间编码（site 快照） */
    private String siteCode;

    /** 车间名称（site 快照） */
    private String siteName;

    /** 日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate loadDate;

    /** 当日任务占用量（均摊口径，scale 6） */
    private BigDecimal taskQty;

    /** 当日覆盖任务数 */
    private Integer taskCount;

    /** 当日日历产能（null=该车间完全未维护日历） */
    private BigDecimal capacityQty;

    /** 产能是否为兜底估算值（1=当日无日历行，取该车间 WORK 日均产能） */
    private Integer capacityEstimated;

    /** 负荷档位：OVER/FULL/FREE */
    private String level;

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getSiteCode() { return siteCode; }
    public void setSiteCode(String siteCode) { this.siteCode = siteCode; }

    public String getSiteName() { return siteName; }
    public void setSiteName(String siteName) { this.siteName = siteName; }

    public LocalDate getLoadDate() { return loadDate; }
    public void setLoadDate(LocalDate loadDate) { this.loadDate = loadDate; }

    public BigDecimal getTaskQty() { return taskQty; }
    public void setTaskQty(BigDecimal taskQty) { this.taskQty = taskQty; }

    public Integer getTaskCount() { return taskCount; }
    public void setTaskCount(Integer taskCount) { this.taskCount = taskCount; }

    public BigDecimal getCapacityQty() { return capacityQty; }
    public void setCapacityQty(BigDecimal capacityQty) { this.capacityQty = capacityQty; }

    public Integer getCapacityEstimated() { return capacityEstimated; }
    public void setCapacityEstimated(Integer capacityEstimated) { this.capacityEstimated = capacityEstimated; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
}
