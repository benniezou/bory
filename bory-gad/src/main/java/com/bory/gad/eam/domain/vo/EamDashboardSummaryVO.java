package com.bory.gad.eam.domain.vo;

import com.bory.gad.eam.domain.AssetRepairRecord;
import com.bory.gad.eam.domain.EamMaintenanceTask;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 设备工作台汇总数据。
 *
 * @author bory
 * @date 2026-12-05
 */
public class EamDashboardSummaryVO
{
    /** 设备总数 */
    private int total;

    /** 运行中 */
    private int running;

    /** 待机 */
    private int standby;

    /** 维修中 */
    private int repairing;

    /** 保养中 */
    private int maintenance;

    /** 已报废 */
    private int scrapped;

    /** 健康率（%，非报废设备中非维修/非停机占比） */
    private BigDecimal healthyRate;

    /** MTBF（小时） */
    private BigDecimal mtbfHours;

    /** MTTR（分钟） */
    private BigDecimal mttrMinutes;

    /** 校准预警数（临期 + 过期） */
    private int calibrationWarning;

    /** 逾期保养任务数 */
    private int overdueMaintenance;

    /** 近 6 月故障趋势 */
    private List<EamTrendPointVO> trend;

    /** 车间维度统计 */
    private List<Map<String, Object>> workshopStats;

    /** 待处理维修单（PENDING/REPAIRING） */
    private List<AssetRepairRecord> pendingRepairs;

    /** 逾期保养任务 */
    private List<EamMaintenanceTask> overdueTasks;

    public int getTotal() { return total; }
    public void setTotal(int total) { this.total = total; }

    public int getRunning() { return running; }
    public void setRunning(int running) { this.running = running; }

    public int getStandby() { return standby; }
    public void setStandby(int standby) { this.standby = standby; }

    public int getRepairing() { return repairing; }
    public void setRepairing(int repairing) { this.repairing = repairing; }

    public int getMaintenance() { return maintenance; }
    public void setMaintenance(int maintenance) { this.maintenance = maintenance; }

    public int getScrapped() { return scrapped; }
    public void setScrapped(int scrapped) { this.scrapped = scrapped; }

    public BigDecimal getHealthyRate() { return healthyRate; }
    public void setHealthyRate(BigDecimal healthyRate) { this.healthyRate = healthyRate; }

    public BigDecimal getMtbfHours() { return mtbfHours; }
    public void setMtbfHours(BigDecimal mtbfHours) { this.mtbfHours = mtbfHours; }

    public BigDecimal getMttrMinutes() { return mttrMinutes; }
    public void setMttrMinutes(BigDecimal mttrMinutes) { this.mttrMinutes = mttrMinutes; }

    public int getCalibrationWarning() { return calibrationWarning; }
    public void setCalibrationWarning(int calibrationWarning) { this.calibrationWarning = calibrationWarning; }

    public int getOverdueMaintenance() { return overdueMaintenance; }
    public void setOverdueMaintenance(int overdueMaintenance) { this.overdueMaintenance = overdueMaintenance; }

    public List<EamTrendPointVO> getTrend() { return trend; }
    public void setTrend(List<EamTrendPointVO> trend) { this.trend = trend; }

    public List<Map<String, Object>> getWorkshopStats() { return workshopStats; }
    public void setWorkshopStats(List<Map<String, Object>> workshopStats) { this.workshopStats = workshopStats; }

    public List<AssetRepairRecord> getPendingRepairs() { return pendingRepairs; }
    public void setPendingRepairs(List<AssetRepairRecord> pendingRepairs) { this.pendingRepairs = pendingRepairs; }

    public List<EamMaintenanceTask> getOverdueTasks() { return overdueTasks; }
    public void setOverdueTasks(List<EamMaintenanceTask> overdueTasks) { this.overdueTasks = overdueTasks; }
}
