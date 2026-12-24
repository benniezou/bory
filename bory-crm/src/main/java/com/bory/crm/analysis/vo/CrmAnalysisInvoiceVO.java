package com.bory.crm.analysis.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 发票分析：开票申请、审批状态与 ERP 同步发票金额/状态分布。
 */
public class CrmAnalysisInvoiceVO
{
    private Long applicationCount = 0L;
    private BigDecimal applicationAmount = BigDecimal.ZERO;
    private Long approvedCount = 0L;
    private BigDecimal approvedAmount = BigDecimal.ZERO;
    private Long erpInvoiceCount = 0L;
    private BigDecimal erpInvoiceAmount = BigDecimal.ZERO;
    private List<CrmAnalysisDistributionVO> applicationStatusDistribution = new ArrayList<>();
    private List<CrmAnalysisDistributionVO> erpStatusDistribution = new ArrayList<>();

    public Long getApplicationCount() { return applicationCount; }
    public void setApplicationCount(Long applicationCount) { this.applicationCount = applicationCount; }
    public BigDecimal getApplicationAmount() { return applicationAmount; }
    public void setApplicationAmount(BigDecimal applicationAmount) { this.applicationAmount = applicationAmount; }
    public Long getApprovedCount() { return approvedCount; }
    public void setApprovedCount(Long approvedCount) { this.approvedCount = approvedCount; }
    public BigDecimal getApprovedAmount() { return approvedAmount; }
    public void setApprovedAmount(BigDecimal approvedAmount) { this.approvedAmount = approvedAmount; }
    public Long getErpInvoiceCount() { return erpInvoiceCount; }
    public void setErpInvoiceCount(Long erpInvoiceCount) { this.erpInvoiceCount = erpInvoiceCount; }
    public BigDecimal getErpInvoiceAmount() { return erpInvoiceAmount; }
    public void setErpInvoiceAmount(BigDecimal erpInvoiceAmount) { this.erpInvoiceAmount = erpInvoiceAmount; }
    public List<CrmAnalysisDistributionVO> getApplicationStatusDistribution() { return applicationStatusDistribution; }
    public void setApplicationStatusDistribution(List<CrmAnalysisDistributionVO> applicationStatusDistribution) { this.applicationStatusDistribution = applicationStatusDistribution; }
    public List<CrmAnalysisDistributionVO> getErpStatusDistribution() { return erpStatusDistribution; }
    public void setErpStatusDistribution(List<CrmAnalysisDistributionVO> erpStatusDistribution) { this.erpStatusDistribution = erpStatusDistribution; }
}
