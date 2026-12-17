package com.bory.gad.expense.allocation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** GAD行政费用分摊明细（gad_expense_allocation_line）。 */
@TableName("gad_expense_allocation_line")
public class ExpenseAllocationLine {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("allocation_id")
    private Long allocationId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("target_company_id")
    private Long targetCompanyId;

    @TableField("target_department_id")
    private Long targetDepartmentId;

    @TableField("target_cost_center")
    private String targetCostCenter;

    @TableField("target_project_code")
    private String targetProjectCode;

    @TableField("allocation_ratio")
    private BigDecimal allocationRatio;

    @TableField("allocation_basis_value")
    private BigDecimal allocationBasisValue;

    @TableField("allocated_amount")
    private BigDecimal allocatedAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("line_remark")
    private String lineRemark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getTargetCompanyId() { return targetCompanyId; }
    public void setTargetCompanyId(Long targetCompanyId) { this.targetCompanyId = targetCompanyId; }
    public Long getTargetDepartmentId() { return targetDepartmentId; }
    public void setTargetDepartmentId(Long targetDepartmentId) { this.targetDepartmentId = targetDepartmentId; }
    public String getTargetCostCenter() { return targetCostCenter; }
    public void setTargetCostCenter(String targetCostCenter) { this.targetCostCenter = targetCostCenter; }
    public String getTargetProjectCode() { return targetProjectCode; }
    public void setTargetProjectCode(String targetProjectCode) { this.targetProjectCode = targetProjectCode; }
    public BigDecimal getAllocationRatio() { return allocationRatio; }
    public void setAllocationRatio(BigDecimal allocationRatio) { this.allocationRatio = allocationRatio; }
    public BigDecimal getAllocationBasisValue() { return allocationBasisValue; }
    public void setAllocationBasisValue(BigDecimal allocationBasisValue) { this.allocationBasisValue = allocationBasisValue; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getLineRemark() { return lineRemark; }
    public void setLineRemark(String lineRemark) { this.lineRemark = lineRemark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
