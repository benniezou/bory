package com.bory.pm.domain.vo;

import com.bory.pm.domain.PmProjectMilestone;
import com.bory.pm.domain.PmProjectTask;

import java.math.BigDecimal;
import java.util.List;

/**
 * 项目工作台统计
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmWorkbenchStatsVO
{
    /** 进行中项目数 */
    private Integer activeProjectCount;
    /** 我的项目数（负责人或有效成员） */
    private Integer myProjectCount;
    /** 项目按状态分组计数 */
    private List<StatusCount> projectStatusCounts;
    /** 任务按状态分组计数 */
    private List<StatusCount> taskStatusCounts;
    /** 我的待办任务数 */
    private Integer myTodoTaskCount;
    /** 我的待办任务（最多10条，按计划结束时间升序） */
    private List<PmProjectTask> myTodoTasks;
    /** 未关闭问题数 */
    private Integer openIssueCount;
    /** 未关闭严重问题数（HIGH/CRITICAL） */
    private Integer severeOpenIssueCount;
    /** 待确认成本记录数 */
    private Integer pendingCostCount;
    /** 未来30天内的里程碑（最多10条） */
    private List<PmProjectMilestone> upcomingMilestones;
    /** 本月已确认工时合计 */
    private BigDecimal myMonthWorklogHours;

    public Integer getActiveProjectCount() { return activeProjectCount; }
    public void setActiveProjectCount(Integer activeProjectCount) { this.activeProjectCount = activeProjectCount; }
    public Integer getMyProjectCount() { return myProjectCount; }
    public void setMyProjectCount(Integer myProjectCount) { this.myProjectCount = myProjectCount; }
    public List<StatusCount> getProjectStatusCounts() { return projectStatusCounts; }
    public void setProjectStatusCounts(List<StatusCount> projectStatusCounts) { this.projectStatusCounts = projectStatusCounts; }
    public List<StatusCount> getTaskStatusCounts() { return taskStatusCounts; }
    public void setTaskStatusCounts(List<StatusCount> taskStatusCounts) { this.taskStatusCounts = taskStatusCounts; }
    public Integer getMyTodoTaskCount() { return myTodoTaskCount; }
    public void setMyTodoTaskCount(Integer myTodoTaskCount) { this.myTodoTaskCount = myTodoTaskCount; }
    public List<PmProjectTask> getMyTodoTasks() { return myTodoTasks; }
    public void setMyTodoTasks(List<PmProjectTask> myTodoTasks) { this.myTodoTasks = myTodoTasks; }
    public Integer getOpenIssueCount() { return openIssueCount; }
    public void setOpenIssueCount(Integer openIssueCount) { this.openIssueCount = openIssueCount; }
    public Integer getSevereOpenIssueCount() { return severeOpenIssueCount; }
    public void setSevereOpenIssueCount(Integer severeOpenIssueCount) { this.severeOpenIssueCount = severeOpenIssueCount; }
    public Integer getPendingCostCount() { return pendingCostCount; }
    public void setPendingCostCount(Integer pendingCostCount) { this.pendingCostCount = pendingCostCount; }
    public List<PmProjectMilestone> getUpcomingMilestones() { return upcomingMilestones; }
    public void setUpcomingMilestones(List<PmProjectMilestone> upcomingMilestones) { this.upcomingMilestones = upcomingMilestones; }
    public BigDecimal getMyMonthWorklogHours() { return myMonthWorklogHours; }
    public void setMyMonthWorklogHours(BigDecimal myMonthWorklogHours) { this.myMonthWorklogHours = myMonthWorklogHours; }

    /**
     * 状态分组计数项
     */
    public static class StatusCount
    {
        /** 状态编码 */
        private String code;
        /** 数量 */
        private Integer count;

        public StatusCount()
        {
        }

        public StatusCount(String code, Integer count)
        {
            this.code = code;
            this.count = count;
        }

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public Integer getCount() { return count; }
        public void setCount(Integer count) { this.count = count; }
    }
}
