package com.bory.gad.expense.bill.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 行政费用调整/冲销新增修改请求（adjustment_no 由服务端发号）。 */
public class ExpenseAdjustmentUpsertRequest {

    private Long companyId;
    private String adjustmentNo;
    private Long originalExpenseId;
    private String adjustmentType;
    private String adjustmentReason;
    private BigDecimal adjustmentAmount;
    private String currencyCode;
    private LocalDate adjustmentDate;
    private String adjustmentStatus;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getAdjustmentNo() { return adjustmentNo; }
    public void setAdjustmentNo(String adjustmentNo) { this.adjustmentNo = adjustmentNo; }
    public Long getOriginalExpenseId() { return originalExpenseId; }
    public void setOriginalExpenseId(Long originalExpenseId) { this.originalExpenseId = originalExpenseId; }
    public String getAdjustmentType() { return adjustmentType; }
    public void setAdjustmentType(String adjustmentType) { this.adjustmentType = adjustmentType; }
    public String getAdjustmentReason() { return adjustmentReason; }
    public void setAdjustmentReason(String adjustmentReason) { this.adjustmentReason = adjustmentReason; }
    public BigDecimal getAdjustmentAmount() { return adjustmentAmount; }
    public void setAdjustmentAmount(BigDecimal adjustmentAmount) { this.adjustmentAmount = adjustmentAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getAdjustmentDate() { return adjustmentDate; }
    public void setAdjustmentDate(LocalDate adjustmentDate) { this.adjustmentDate = adjustmentDate; }
    public String getAdjustmentStatus() { return adjustmentStatus; }
    public void setAdjustmentStatus(String adjustmentStatus) { this.adjustmentStatus = adjustmentStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
