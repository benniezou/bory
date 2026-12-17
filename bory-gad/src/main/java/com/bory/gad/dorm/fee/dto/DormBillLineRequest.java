package com.bory.gad.dorm.fee.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 宿舍费用账单明细新增/修改/批量替换行。 */
public class DormBillLineRequest {

    private Long companyId;
    private Long billId;
    private Integer lineNo;
    private String feeType;
    private Long feeRuleId;
    private String feeDescription;
    private BigDecimal quantity;
    private String unitCode;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private String currencyCode;
    private LocalDate usageStartDate;
    private LocalDate usageEndDate;
    private String calculationSnapshot;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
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
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
