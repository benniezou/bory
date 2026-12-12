package com.bory.pmc.domain.vo;

import java.time.LocalDate;
import java.util.List;

import com.bory.pmc.domain.PmcMonitorSnapshot;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * PMC 计划跟踪态势总览。
 * <p>
 * 一次请求拼四类数据：最新快照（全厂行 + 分车间行）、OPEN 预警按 (类型, 严重度) 计数、
 * 排程任务状态漏斗、MRP 最近成功批次的缺料概况。所有分片各自一条聚合 SQL，
 * 服务层顺序拼装载体，不存在按行再查的 N+1。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcMonitorOverviewVO
{
    /** 快照日期；库里从未生成过快照时为 null（前端显示空态） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate snapshotDate;

    /** 全厂汇总快照行（site_id=0） */
    private PmcMonitorSnapshot factory;

    /** 分车间快照行 */
    private List<PmcMonitorSnapshot> siteSnapshots;

    /** OPEN 预警按 (类型, 严重度) 计数 */
    private List<AlertStat> alertStats;

    /** OPEN 预警合计 */
    private Integer openAlertTotal;

    /** 排程任务状态漏斗 */
    private List<FunnelStat> taskFunnel;

    /** MRP 当前启用计划号（无启用计划为 null） */
    private String mrpPlanNo;

    /** MRP 最近成功批次中缺料物料种类数（无批次为 null） */
    private Integer mrpShortageMaterialCount;

    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }

    public PmcMonitorSnapshot getFactory() { return factory; }
    public void setFactory(PmcMonitorSnapshot factory) { this.factory = factory; }

    public List<PmcMonitorSnapshot> getSiteSnapshots() { return siteSnapshots; }
    public void setSiteSnapshots(List<PmcMonitorSnapshot> siteSnapshots) { this.siteSnapshots = siteSnapshots; }

    public List<AlertStat> getAlertStats() { return alertStats; }
    public void setAlertStats(List<AlertStat> alertStats) { this.alertStats = alertStats; }

    public Integer getOpenAlertTotal() { return openAlertTotal; }
    public void setOpenAlertTotal(Integer openAlertTotal) { this.openAlertTotal = openAlertTotal; }

    public List<FunnelStat> getTaskFunnel() { return taskFunnel; }
    public void setTaskFunnel(List<FunnelStat> taskFunnel) { this.taskFunnel = taskFunnel; }

    public String getMrpPlanNo() { return mrpPlanNo; }
    public void setMrpPlanNo(String mrpPlanNo) { this.mrpPlanNo = mrpPlanNo; }

    public Integer getMrpShortageMaterialCount() { return mrpShortageMaterialCount; }
    public void setMrpShortageMaterialCount(Integer mrpShortageMaterialCount) { this.mrpShortageMaterialCount = mrpShortageMaterialCount; }

    /**
     * OPEN 预警计数行（GROUP BY alert_type, severity 的直接载体）。
     */
    public static class AlertStat
    {
        /** 预警类型：字典 erp_pmc_alert_type */
        private String alertType;

        /** 严重程度：字典 erp_pmc_alert_severity */
        private String severity;

        /** 该 (类型, 严重度) 下的 OPEN 预警数 */
        private Integer alertCount;

        public String getAlertType() { return alertType; }
        public void setAlertType(String alertType) { this.alertType = alertType; }

        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }

        public Integer getAlertCount() { return alertCount; }
        public void setAlertCount(Integer alertCount) { this.alertCount = alertCount; }
    }

    /**
     * 任务状态漏斗行。取数已改为排程执行派生聚合（BORY-12-0173，见 IPmcScheduleExecService）：
     * taskStatus 除字典 erp_pmc_schedule_task_status 六值外，另有两个独立桶——
     * LINK_MISSING（建单关联丢失）、null（工单状态为字典外值，未知）。
     */
    public static class FunnelStat
    {
        /** 任务状态：字典 erp_pmc_schedule_task_status */
        private String taskStatus;

        /** 任务数 */
        private Integer taskCount;

        public String getTaskStatus() { return taskStatus; }
        public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }

        public Integer getTaskCount() { return taskCount; }
        public void setTaskCount(Integer taskCount) { this.taskCount = taskCount; }
    }
}
