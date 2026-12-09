package com.bory.pm.domain.vo;

import java.math.BigDecimal;

/**
 * 项目概览统计
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmProjectOverviewVO
{
    private Integer taskTotal;
    private Integer taskCompleted;
    private Integer taskInProgress;
    private Integer taskBlocked;
    private Integer memberCount;
    private Integer openIssueCount;
    private Integer deliverableTotal;
    private Integer deliverableDelivered;
    /** 已确认成本（本位币）合计 */
    private BigDecimal confirmedCostAmount;
    /** 生效预算总额；无生效预算时为 null */
    private BigDecimal budgetTotalAmount;
    private String closureStatus;

    public Integer getTaskTotal() { return taskTotal; }
    public void setTaskTotal(Integer taskTotal) { this.taskTotal = taskTotal; }
    public Integer getTaskCompleted() { return taskCompleted; }
    public void setTaskCompleted(Integer taskCompleted) { this.taskCompleted = taskCompleted; }
    public Integer getTaskInProgress() { return taskInProgress; }
    public void setTaskInProgress(Integer taskInProgress) { this.taskInProgress = taskInProgress; }
    public Integer getTaskBlocked() { return taskBlocked; }
    public void setTaskBlocked(Integer taskBlocked) { this.taskBlocked = taskBlocked; }
    public Integer getMemberCount() { return memberCount; }
    public void setMemberCount(Integer memberCount) { this.memberCount = memberCount; }
    public Integer getOpenIssueCount() { return openIssueCount; }
    public void setOpenIssueCount(Integer openIssueCount) { this.openIssueCount = openIssueCount; }
    public Integer getDeliverableTotal() { return deliverableTotal; }
    public void setDeliverableTotal(Integer deliverableTotal) { this.deliverableTotal = deliverableTotal; }
    public Integer getDeliverableDelivered() { return deliverableDelivered; }
    public void setDeliverableDelivered(Integer deliverableDelivered) { this.deliverableDelivered = deliverableDelivered; }
    public BigDecimal getConfirmedCostAmount() { return confirmedCostAmount; }
    public void setConfirmedCostAmount(BigDecimal confirmedCostAmount) { this.confirmedCostAmount = confirmedCostAmount; }
    public BigDecimal getBudgetTotalAmount() { return budgetTotalAmount; }
    public void setBudgetTotalAmount(BigDecimal budgetTotalAmount) { this.budgetTotalAmount = budgetTotalAmount; }
    public String getClosureStatus() { return closureStatus; }
    public void setClosureStatus(String closureStatus) { this.closureStatus = closureStatus; }
}
