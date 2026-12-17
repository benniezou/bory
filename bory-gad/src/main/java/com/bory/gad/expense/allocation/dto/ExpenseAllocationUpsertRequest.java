package com.bory.gad.expense.allocation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 费用分摊单新增/修改请求。 */
public class ExpenseAllocationUpsertRequest {

    private Long companyId;
    private String allocationNo;
    private Long sourceExpenseId;
    private Long ruleId;
    private LocalDate allocationDate;
    private String currencyCode;
    private BigDecimal totalAmount;
    private String allocationRemark;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getAllocationNo() { return allocationNo; }
    public void setAllocationNo(String allocationNo) { this.allocationNo = allocationNo; }
    public Long getSourceExpenseId() { return sourceExpenseId; }
    public void setSourceExpenseId(Long sourceExpenseId) { this.sourceExpenseId = sourceExpenseId; }
    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public LocalDate getAllocationDate() { return allocationDate; }
    public void setAllocationDate(LocalDate allocationDate) { this.allocationDate = allocationDate; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getAllocationRemark() { return allocationRemark; }
    public void setAllocationRemark(String allocationRemark) { this.allocationRemark = allocationRemark; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
