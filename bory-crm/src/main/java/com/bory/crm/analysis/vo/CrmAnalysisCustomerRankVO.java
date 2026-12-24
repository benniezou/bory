package com.bory.crm.analysis.vo;

import java.math.BigDecimal;

/**
 * 合同分析客户排行行。
 */
public class CrmAnalysisCustomerRankVO
{
    private Long customerId;
    private String customerName;
    private Long contractCount = 0L;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private BigDecimal activeAmount = BigDecimal.ZERO;

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public Long getContractCount() { return contractCount; }
    public void setContractCount(Long contractCount) { this.contractCount = contractCount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public BigDecimal getActiveAmount() { return activeAmount; }
    public void setActiveAmount(BigDecimal activeAmount) { this.activeAmount = activeAmount; }
}
