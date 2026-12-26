package com.bory.eam.overview.domain.vo;

import java.math.BigDecimal;

/**
 * 故障趋势点（按月）。
 *
 * @author bory
 * @date 2026-12-05
 */
public class EamTrendPointVO
{
    /** 月份（yyyy-MM） */
    private String month;

    /** 当月故障次数 */
    private Integer faultCount;

    /** 当月健康率（预留：本期未采集历史健康率快照，恒为 null，前端不渲染该折线） */
    private BigDecimal healthyRate;

    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }

    public Integer getFaultCount() { return faultCount; }
    public void setFaultCount(Integer faultCount) { this.faultCount = faultCount; }

    public BigDecimal getHealthyRate() { return healthyRate; }
    public void setHealthyRate(BigDecimal healthyRate) { this.healthyRate = healthyRate; }
}
