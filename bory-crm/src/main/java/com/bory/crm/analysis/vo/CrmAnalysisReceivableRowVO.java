package com.bory.crm.analysis.vo;

import java.math.BigDecimal;

/**
 * 应收分析行（按客户或按月份合并应收计划与回款）。
 */
public class CrmAnalysisReceivableRowVO
{
    private Long customerId;
    private String customerName;
    private String month;
    private BigDecimal planAmount = BigDecimal.ZERO;
    private BigDecimal overdueAmount = BigDecimal.ZERO;
    private BigDecimal declaredPaymentAmount = BigDecimal.ZERO;
    private BigDecimal confirmedPaymentAmount = BigDecimal.ZERO;

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getMonth() { return month; }
    public void setMonth(String month) { this.month = month; }
    public BigDecimal getPlanAmount() { return planAmount; }
    public void setPlanAmount(BigDecimal planAmount) { this.planAmount = planAmount; }
    public BigDecimal getOverdueAmount() { return overdueAmount; }
    public void setOverdueAmount(BigDecimal overdueAmount) { this.overdueAmount = overdueAmount; }
    public BigDecimal getDeclaredPaymentAmount() { return declaredPaymentAmount; }
    public void setDeclaredPaymentAmount(BigDecimal declaredPaymentAmount) { this.declaredPaymentAmount = declaredPaymentAmount; }
    public BigDecimal getConfirmedPaymentAmount() { return confirmedPaymentAmount; }
    public void setConfirmedPaymentAmount(BigDecimal confirmedPaymentAmount) { this.confirmedPaymentAmount = confirmedPaymentAmount; }
}
