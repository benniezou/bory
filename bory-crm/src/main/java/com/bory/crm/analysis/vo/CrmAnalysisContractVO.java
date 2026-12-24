package com.bory.crm.analysis.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * CRM 合同分析：状态分布 / 客户排行 / 总额与变更次数。
 */
public class CrmAnalysisContractVO
{
    private Long contractCount = 0L;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private BigDecimal activeContractAmount = BigDecimal.ZERO;
    private Long changeCount = 0L;
    private List<CrmAnalysisDistributionVO> statusDistribution = new ArrayList<>();
    private List<CrmAnalysisCustomerRankVO> customerRanking = new ArrayList<>();

    public Long getContractCount() { return contractCount; }
    public void setContractCount(Long contractCount) { this.contractCount = contractCount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public BigDecimal getActiveContractAmount() { return activeContractAmount; }
    public void setActiveContractAmount(BigDecimal activeContractAmount) { this.activeContractAmount = activeContractAmount; }
    public Long getChangeCount() { return changeCount; }
    public void setChangeCount(Long changeCount) { this.changeCount = changeCount; }
    public List<CrmAnalysisDistributionVO> getStatusDistribution() { return statusDistribution; }
    public void setStatusDistribution(List<CrmAnalysisDistributionVO> statusDistribution) { this.statusDistribution = statusDistribution; }
    public List<CrmAnalysisCustomerRankVO> getCustomerRanking() { return customerRanking; }
    public void setCustomerRanking(List<CrmAnalysisCustomerRankVO> customerRanking) { this.customerRanking = customerRanking; }
}
