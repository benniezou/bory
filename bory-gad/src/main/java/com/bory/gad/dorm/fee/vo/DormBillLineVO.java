package com.bory.gad.dorm.fee.vo;

/** 宿舍费用账单明细视图（ID/数量/金额/时间统一按字符串输出）。 */
public class DormBillLineVO {

    private String id;
    private String billId;
    private Integer lineNo;
    private String feeType;
    private String feeRuleId;
    private String feeDescription;
    private String quantity;
    private String unitCode;
    private String unitPrice;
    private String amount;
    private String currencyCode;
    private String usageStartDate;
    private String usageEndDate;
    private String calculationSnapshot;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBillId() { return billId; }
    public void setBillId(String billId) { this.billId = billId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getFeeType() { return feeType; }
    public void setFeeType(String feeType) { this.feeType = feeType; }
    public String getFeeRuleId() { return feeRuleId; }
    public void setFeeRuleId(String feeRuleId) { this.feeRuleId = feeRuleId; }
    public String getFeeDescription() { return feeDescription; }
    public void setFeeDescription(String feeDescription) { this.feeDescription = feeDescription; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getUnitPrice() { return unitPrice; }
    public void setUnitPrice(String unitPrice) { this.unitPrice = unitPrice; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getUsageStartDate() { return usageStartDate; }
    public void setUsageStartDate(String usageStartDate) { this.usageStartDate = usageStartDate; }
    public String getUsageEndDate() { return usageEndDate; }
    public void setUsageEndDate(String usageEndDate) { this.usageEndDate = usageEndDate; }
    public String getCalculationSnapshot() { return calculationSnapshot; }
    public void setCalculationSnapshot(String calculationSnapshot) { this.calculationSnapshot = calculationSnapshot; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
