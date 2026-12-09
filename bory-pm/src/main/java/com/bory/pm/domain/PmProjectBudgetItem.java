package com.bory.pm.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 项目预算明细表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_budget_item")
public class PmProjectBudgetItem extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 预算主档ID */
    @TableField("budget_id")
    private Long budgetId;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 预算明细默认归属阶段；为空表示项目级 */
    @TableField("phase_id")
    private Long phaseId;
    /** 预算行号 */
    @TableField("item_no")
    private Integer itemNo;
    /** 成本类别 */
    @TableField("cost_category")
    private String costCategory;
    /** 预算项目名称 */
    @TableField("item_name")
    private String itemName;
    /** 预算期间开始 */
    @TableField("period_start")
    private LocalDate periodStart;
    /** 预算期间结束 */
    @TableField("period_end")
    private LocalDate periodEnd;
    /** 预算数量 */
    @TableField("budget_qty")
    private BigDecimal budgetQty;
    /** 预算单价 */
    @TableField("unit_price")
    private BigDecimal unitPrice;
    /** 预算金额 */
    @TableField("budget_amount")
    private BigDecimal budgetAmount;
    /** 是否要求阶段/月度分配 */
    @TableField("allocation_required")
    private Integer allocationRequired;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    /** 乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突) */
    @Version
    @TableField("version")
    private Integer version;
    /** 删除标志(0存在 2删除) */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBudgetId() { return budgetId; }
    public void setBudgetId(Long budgetId) { this.budgetId = budgetId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public Integer getItemNo() { return itemNo; }
    public void setItemNo(Integer itemNo) { this.itemNo = itemNo; }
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
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
