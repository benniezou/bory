package com.bory.crm.analysis.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * CRM 客户分析行（客户维度 + 各业务模块聚合指标）。
 */
public class CrmAnalysisCustomerVO
{
    private Long customerId;
    private String customerCode;
    private String customerName;
    private String customerType;
    private String customerCategory;
    private String customerLevel;
    private String customerStatus;
    private Integer isKeyCustomer;
    private Long ownerEmployeeId;
    private Long deptId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private Long followupPlanCount = 0L;
    private Long activityCount = 0L;
    private Long quoteCount = 0L;
    private BigDecimal confirmedQuoteAmount = BigDecimal.ZERO;
    private Long contractCount = 0L;
    private BigDecimal activeContractAmount = BigDecimal.ZERO;
    private BigDecimal receivablePlanAmount = BigDecimal.ZERO;
    private BigDecimal declaredPaymentAmount = BigDecimal.ZERO;
    private BigDecimal receivedAmount = BigDecimal.ZERO;
    private BigDecimal overdueReceivableAmount = BigDecimal.ZERO;
    private Long invoiceApplicationCount = 0L;
    private BigDecimal invoiceAmount = BigDecimal.ZERO;
    private Long serviceTicketCount = 0L;
    private Long openServiceTicketCount = 0L;

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerType() { return customerType; }
    public void setCustomerType(String customerType) { this.customerType = customerType; }
    public String getCustomerCategory() { return customerCategory; }
    public void setCustomerCategory(String customerCategory) { this.customerCategory = customerCategory; }
    public String getCustomerLevel() { return customerLevel; }
    public void setCustomerLevel(String customerLevel) { this.customerLevel = customerLevel; }
    public String getCustomerStatus() { return customerStatus; }
    public void setCustomerStatus(String customerStatus) { this.customerStatus = customerStatus; }
    public Integer getIsKeyCustomer() { return isKeyCustomer; }
    public void setIsKeyCustomer(Integer isKeyCustomer) { this.isKeyCustomer = isKeyCustomer; }
    public Long getOwnerEmployeeId() { return ownerEmployeeId; }
    public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public Long getFollowupPlanCount() { return followupPlanCount; }
    public void setFollowupPlanCount(Long followupPlanCount) { this.followupPlanCount = followupPlanCount; }
    public Long getActivityCount() { return activityCount; }
    public void setActivityCount(Long activityCount) { this.activityCount = activityCount; }
    public Long getQuoteCount() { return quoteCount; }
    public void setQuoteCount(Long quoteCount) { this.quoteCount = quoteCount; }
    public BigDecimal getConfirmedQuoteAmount() { return confirmedQuoteAmount; }
    public void setConfirmedQuoteAmount(BigDecimal confirmedQuoteAmount) { this.confirmedQuoteAmount = confirmedQuoteAmount; }
    public Long getContractCount() { return contractCount; }
    public void setContractCount(Long contractCount) { this.contractCount = contractCount; }
    public BigDecimal getActiveContractAmount() { return activeContractAmount; }
    public void setActiveContractAmount(BigDecimal activeContractAmount) { this.activeContractAmount = activeContractAmount; }
    public BigDecimal getReceivablePlanAmount() { return receivablePlanAmount; }
    public void setReceivablePlanAmount(BigDecimal receivablePlanAmount) { this.receivablePlanAmount = receivablePlanAmount; }
    public BigDecimal getDeclaredPaymentAmount() { return declaredPaymentAmount; }
    public void setDeclaredPaymentAmount(BigDecimal declaredPaymentAmount) { this.declaredPaymentAmount = declaredPaymentAmount; }
    public BigDecimal getReceivedAmount() { return receivedAmount; }
    public void setReceivedAmount(BigDecimal receivedAmount) { this.receivedAmount = receivedAmount; }
    public BigDecimal getOverdueReceivableAmount() { return overdueReceivableAmount; }
    public void setOverdueReceivableAmount(BigDecimal overdueReceivableAmount) { this.overdueReceivableAmount = overdueReceivableAmount; }
    public Long getInvoiceApplicationCount() { return invoiceApplicationCount; }
    public void setInvoiceApplicationCount(Long invoiceApplicationCount) { this.invoiceApplicationCount = invoiceApplicationCount; }
    public BigDecimal getInvoiceAmount() { return invoiceAmount; }
    public void setInvoiceAmount(BigDecimal invoiceAmount) { this.invoiceAmount = invoiceAmount; }
    public Long getServiceTicketCount() { return serviceTicketCount; }
    public void setServiceTicketCount(Long serviceTicketCount) { this.serviceTicketCount = serviceTicketCount; }
    public Long getOpenServiceTicketCount() { return openServiceTicketCount; }
    public void setOpenServiceTicketCount(Long openServiceTicketCount) { this.openServiceTicketCount = openServiceTicketCount; }
}
