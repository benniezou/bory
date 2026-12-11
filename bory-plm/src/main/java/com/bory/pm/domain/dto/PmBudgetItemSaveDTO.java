package com.bory.pm.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 预算明细行请求（新增/编辑/调整共用，整表替换语义）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmBudgetItemSaveDTO
{
    /** 明细默认归属阶段；为空表示项目级 */
    private Long phaseId;
    /** 成本类别（字典 erp_pm_cost_category） */
    @NotBlank(message = "成本类别不能为空")
    private String costCategory;
    /** 预算项目名称 */
    @NotBlank(message = "预算项目名称不能为空")
    private String itemName;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private BigDecimal budgetQty;
    private BigDecimal unitPrice;
    /** 预算金额，必须 >= 0；行号由服务端按顺序重排 */
    @NotNull(message = "预算金额不能为空且不能为负数")
    @DecimalMin(value = "0", message = "预算金额不能为空且不能为负数")
    private BigDecimal budgetAmount;
    /** 是否要求阶段/月度分配：0 否 / 1 是 */
    private Integer allocationRequired;
    private String remark;

    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public String getCostCategory() { return costCategory; }
    public void setCostCategory(String costCategory) { this.costCategory = costCategory; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public LocalDate getPeriodStart() { return periodStart; }
    public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
    public LocalDate getPeriodEnd() { return periodEnd; }
    public void setPeriodEnd(LocalDate periodEnd) { this.periodEnd = periodEnd; }
    public BigDecimal getBudgetQty() { return budgetQty; }
    public void setBudgetQty(BigDecimal budgetQty) { this.budgetQty = budgetQty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getBudgetAmount() { return budgetAmount; }
    public void setBudgetAmount(BigDecimal budgetAmount) { this.budgetAmount = budgetAmount; }
    public Integer getAllocationRequired() { return allocationRequired; }
    public void setAllocationRequired(Integer allocationRequired) { this.allocationRequired = allocationRequired; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
