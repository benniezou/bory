package com.bory.gad.dorm.fee.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * GAD 宿舍费用账单明细（gad_dormitory_bill_line，无 company_id，公司归属经父账单校验）。
 */
@TableName("gad_dormitory_bill_line")
public class DormBillLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("bill_id")
    private Long billId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("fee_type")
    private String feeType;

    @TableField("fee_rule_id")
    private Long feeRuleId;

    @TableField("fee_description")
    private String feeDescription;

    @TableField("quantity")
    private BigDecimal quantity;

    @TableField("unit_code")
    private String unitCode;

    @TableField("unit_price")
    private BigDecimal unitPrice;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("usage_start_date")
    private LocalDate usageStartDate;

    @TableField("usage_end_date")
    private LocalDate usageEndDate;

    @TableField("calculation_snapshot")
    private String calculationSnapshot;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBillId() { return billId; }
    public void setBillId(Long billId) { this.billId = billId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getFeeType() { return feeType; }
    public void setFeeType(String feeType) { this.feeType = feeType; }
    public Long getFeeRuleId() { return feeRuleId; }
    public void setFeeRuleId(Long feeRuleId) { this.feeRuleId = feeRuleId; }
    public String getFeeDescription() { return feeDescription; }
    public void setFeeDescription(String feeDescription) { this.feeDescription = feeDescription; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getUsageStartDate() { return usageStartDate; }
    public void setUsageStartDate(LocalDate usageStartDate) { this.usageStartDate = usageStartDate; }
    public LocalDate getUsageEndDate() { return usageEndDate; }
    public void setUsageEndDate(LocalDate usageEndDate) { this.usageEndDate = usageEndDate; }
    public String getCalculationSnapshot() { return calculationSnapshot; }
    public void setCalculationSnapshot(String calculationSnapshot) { this.calculationSnapshot = calculationSnapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
