package com.bory.eam.overview.domain.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 设备统计页汇总数据。
 *
 * @author bory
 * @date 2026-12-05
 */
public class EamStatisticsSummaryVO
{
    /** MTBF（小时） */
    private BigDecimal mtbfHours;

    /** MTTR（分钟） */
    private BigDecimal mttrMinutes;

    /** 健康率（%） */
    private BigDecimal healthyRate;

    /** 区间内故障总次数（全部维修单，按报修时间） */
    private int totalFaults;

    /** 区间内已完结维修单数（MTTR/MTBF 分母） */
    private int completedFaults;

    /** 停机总分钟 */
    private long totalDowntimeMinutes;

    /** 故障类型分布 */
    private List<Map<String, Object>> faultTypeDistribution;

    /** 车间维度统计 */
    private List<Map<String, Object>> workshopStats;

    /** 保养完成率（按月） */
    private List<Map<String, Object>> maintenanceCompletion;

    /** 校准状态分布 */
    private List<Map<String, Object>> calibrationDistribution;

    public BigDecimal getMtbfHours() { return mtbfHours; }
    public void setMtbfHours(BigDecimal mtbfHours) { this.mtbfHours = mtbfHours; }

    public BigDecimal getMttrMinutes() { return mttrMinutes; }
    public void setMttrMinutes(BigDecimal mttrMinutes) { this.mttrMinutes = mttrMinutes; }

    public BigDecimal getHealthyRate() { return healthyRate; }
    public void setHealthyRate(BigDecimal healthyRate) { this.healthyRate = healthyRate; }

    public int getTotalFaults() { return totalFaults; }
    public void setTotalFaults(int totalFaults) { this.totalFaults = totalFaults; }

    public int getCompletedFaults() { return completedFaults; }
    public void setCompletedFaults(int completedFaults) { this.completedFaults = completedFaults; }

    public long getTotalDowntimeMinutes() { return totalDowntimeMinutes; }
    public void setTotalDowntimeMinutes(long totalDowntimeMinutes) { this.totalDowntimeMinutes = totalDowntimeMinutes; }

    public List<Map<String, Object>> getFaultTypeDistribution() { return faultTypeDistribution; }
    public void setFaultTypeDistribution(List<Map<String, Object>> faultTypeDistribution) { this.faultTypeDistribution = faultTypeDistribution; }

    public List<Map<String, Object>> getWorkshopStats() { return workshopStats; }
    public void setWorkshopStats(List<Map<String, Object>> workshopStats) { this.workshopStats = workshopStats; }

    public List<Map<String, Object>> getMaintenanceCompletion() { return maintenanceCompletion; }
    public void setMaintenanceCompletion(List<Map<String, Object>> maintenanceCompletion) { this.maintenanceCompletion = maintenanceCompletion; }

    public List<Map<String, Object>> getCalibrationDistribution() { return calibrationDistribution; }
    public void setCalibrationDistribution(List<Map<String, Object>> calibrationDistribution) { this.calibrationDistribution = calibrationDistribution; }
}
