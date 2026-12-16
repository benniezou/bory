package com.bory.mes.production.domain.vo;

import java.time.LocalDateTime;

import com.bory.mes.production.domain.MrpPlan;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * MRP 计划列表 VO：计划主档 + 最近一次成功批次的展示字段
 * <p>
 * 列表页一次查询后按 latest_run_id 批量回填，不在列表里 N+1 查批次。
 * running=true 表示该计划有未收尾批次（running_run_id 非空），页面据此禁用「立即运算」。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpPlanVO extends MrpPlan
{
    private static final long serialVersionUID = 1L;

    /** 最近成功批次号（无批次时为空） */
    private String latestRunNo;

    /** 最近成功批次状态（字典 erp_mrp_run_status） */
    private String latestRunStatus;

    /** 最近成功批次开始时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime latestRunTime;

    /** 是否运算中（running_run_id 非空） */
    private boolean running;

    public String getLatestRunNo() { return latestRunNo; }
    public void setLatestRunNo(String latestRunNo) { this.latestRunNo = latestRunNo; }

    public String getLatestRunStatus() { return latestRunStatus; }
    public void setLatestRunStatus(String latestRunStatus) { this.latestRunStatus = latestRunStatus; }

    public LocalDateTime getLatestRunTime() { return latestRunTime; }
    public void setLatestRunTime(LocalDateTime latestRunTime) { this.latestRunTime = latestRunTime; }

    public boolean isRunning() { return running; }
    public void setRunning(boolean running) { this.running = running; }
}
