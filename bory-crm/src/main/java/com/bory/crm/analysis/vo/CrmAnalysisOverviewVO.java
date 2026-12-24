package com.bory.crm.analysis.vo;

import java.math.BigDecimal;

/**
 * CRM 经营驾驶舱概览（只读聚合结果）。
 */
public class CrmAnalysisOverviewVO
{
    private Long totalCustomerCount = 0L;
    private Long activeCustomerCount = 0L;
    private Long newCustomerCount = 0L;

    private Long followupPlanCount = 0L;
    private Long pendingFollowupPlanCount = 0L;
    private Long activityCount = 0L;

    private Long quoteCount = 0L;
    private Long confirmedQuoteCount = 0L;
    private BigDecimal confirmedQuoteAmount = BigDecimal.ZERO;

    private Long contractCount = 0L;
    private Long activeContractCount = 0L;
    private BigDecimal activeContractAmount = BigDecimal.ZERO;

    private BigDecimal receivablePlanAmount = BigDecimal.ZERO;
    private BigDecimal declaredPaymentAmount = BigDecimal.ZERO;
    private BigDecimal receivedAmount = BigDecimal.ZERO;
    private BigDecimal overdueReceivableAmount = BigDecimal.ZERO;

    private Long invoiceApplicationCount = 0L;
    private BigDecimal invoiceApplicationAmount = BigDecimal.ZERO;
    private BigDecimal erpInvoiceAmount = BigDecimal.ZERO;

    private Long serviceTicketCount = 0L;
    private Long openServiceTicketCount = 0L;

    public Long getTotalCustomerCount() { return totalCustomerCount; }
    public void setTotalCustomerCount(Long totalCustomerCount) { this.totalCustomerCount = totalCustomerCount; }
    public Long getActiveCustomerCount() { return activeCustomerCount; }
    public void setActiveCustomerCount(Long activeCustomerCount) { this.activeCustomerCount = activeCustomerCount; }
    public Long getNewCustomerCount() { return newCustomerCount; }
    public void setNewCustomerCount(Long newCustomerCount) { this.newCustomerCount = newCustomerCount; }
    public Long getFollowupPlanCount() { return followupPlanCount; }
    public void setFollowupPlanCount(Long followupPlanCount) { this.followupPlanCount = followupPlanCount; }
    public Long getPendingFollowupPlanCount() { return pendingFollowupPlanCount; }
    public void setPendingFollowupPlanCount(Long pendingFollowupPlanCount) { this.pendingFollowupPlanCount = pendingFollowupPlanCount; }
    public Long getActivityCount() { return activityCount; }
    public void setActivityCount(Long activityCount) { this.activityCount = activityCount; }
    public Long getQuoteCount() { return quoteCount; }
    public void setQuoteCount(Long quoteCount) { this.quoteCount = quoteCount; }
    public Long getConfirmedQuoteCount() { return confirmedQuoteCount; }
    public void setConfirmedQuoteCount(Long confirmedQuoteCount) { this.confirmedQuoteCount = confirmedQuoteCount; }
    public BigDecimal getConfirmedQuoteAmount() { return confirmedQuoteAmount; }
    public void setConfirmedQuoteAmount(BigDecimal confirmedQuoteAmount) { this.confirmedQuoteAmount = confirmedQuoteAmount; }
    public Long getContractCount() { return contractCount; }
    public void setContractCount(Long contractCount) { this.contractCount = contractCount; }
    public Long getActiveContractCount() { return activeContractCount; }
    public void setActiveContractCount(Long activeContractCount) { this.activeContractCount = activeContractCount; }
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
    public BigDecimal getInvoiceApplicationAmount() { return invoiceApplicationAmount; }
    public void setInvoiceApplicationAmount(BigDecimal invoiceApplicationAmount) { this.invoiceApplicationAmount = invoiceApplicationAmount; }
    public BigDecimal getErpInvoiceAmount() { return erpInvoiceAmount; }
    public void setErpInvoiceAmount(BigDecimal erpInvoiceAmount) { this.erpInvoiceAmount = erpInvoiceAmount; }
    public Long getServiceTicketCount() { return serviceTicketCount; }
    public void setServiceTicketCount(Long serviceTicketCount) { this.serviceTicketCount = serviceTicketCount; }
    public Long getOpenServiceTicketCount() { return openServiceTicketCount; }
    public void setOpenServiceTicketCount(Long openServiceTicketCount) { this.openServiceTicketCount = openServiceTicketCount; }
}
