package com.bory.pm.domain.vo;

import java.math.BigDecimal;

/**
 * 项目预算用量比对结果（Q117 / BORY-12-0333，实时计算，不落库）
 * <p>
 * 口径：累计确认成本（本项目 approval_status=CONFIRMED 的成本记录 base_amount 合计，
 * 项目本位币）对比最新一笔生效预算（ACTIVE/FROZEN/CLOSED 中 budget_version 最大者）的
 * 预算总额。level 为 NORMAL/WARN/OVER/UNKNOWN，WARN 为软阈值提示（可经参数
 * erp.pm.cost.budgetWarnRatio 配置），OVER/UNKNOWN 仅由结项检查硬拦截，成本录入侧不阻断。
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmBudgetUsageVO
{
    private Long projectId;
    /** 生效预算单号；无生效预算为 null */
    private String budgetNo;
    /** 预算总额；无生效预算为 null */
    private BigDecimal budgetAmount;
    /** 预算币种 */
    private String budgetCurrency;
    /** 项目本位币 */
    private String baseCurrency;
    /** 累计确认成本（本位币） */
    private BigDecimal confirmedCostAmount;
    /** 成本/预算执行率（%，保留 1 位小数）；无法比对为 null */
    private BigDecimal usagePercent;
    /** 预警阈值（%） */
    private Integer warnThresholdPercent;
    /** NORMAL / WARN / OVER / UNKNOWN */
    private String level;
    /** 提示文案 */
    private String message;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getBudgetNo() { return budgetNo; }
    public void setBudgetNo(String budgetNo) { this.budgetNo = budgetNo; }
    public BigDecimal getBudgetAmount() { return budgetAmount; }
    public void setBudgetAmount(BigDecimal budgetAmount) { this.budgetAmount = budgetAmount; }
    public String getBudgetCurrency() { return budgetCurrency; }
    public void setBudgetCurrency(String budgetCurrency) { this.budgetCurrency = budgetCurrency; }
    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }
    public BigDecimal getConfirmedCostAmount() { return confirmedCostAmount; }
    public void setConfirmedCostAmount(BigDecimal confirmedCostAmount) { this.confirmedCostAmount = confirmedCostAmount; }
    public BigDecimal getUsagePercent() { return usagePercent; }
    public void setUsagePercent(BigDecimal usagePercent) { this.usagePercent = usagePercent; }
    public Integer getWarnThresholdPercent() { return warnThresholdPercent; }
    public void setWarnThresholdPercent(Integer warnThresholdPercent) { this.warnThresholdPercent = warnThresholdPercent; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
