package com.bory.crm.analysis.vo;

import java.math.BigDecimal;

/**
 * 销售分析分组行（同时用于 Mapper 报价/合同分组结果与最终合并结果）。
 */
public class CrmAnalysisSalesGroupVO
{
    private String groupKey;
    private String groupName;
    private Long quoteCount = 0L;
    private Long confirmedQuoteCount = 0L;
    private BigDecimal confirmedQuoteAmount = BigDecimal.ZERO;
    private Long contractCount = 0L;
    private BigDecimal contractAmount = BigDecimal.ZERO;

    public String getGroupKey() { return groupKey; }
    public void setGroupKey(String groupKey) { this.groupKey = groupKey; }
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    public Long getQuoteCount() { return quoteCount; }
    public void setQuoteCount(Long quoteCount) { this.quoteCount = quoteCount; }
    public Long getConfirmedQuoteCount() { return confirmedQuoteCount; }
    public void setConfirmedQuoteCount(Long confirmedQuoteCount) { this.confirmedQuoteCount = confirmedQuoteCount; }
    public BigDecimal getConfirmedQuoteAmount() { return confirmedQuoteAmount; }
    public void setConfirmedQuoteAmount(BigDecimal confirmedQuoteAmount) { this.confirmedQuoteAmount = confirmedQuoteAmount; }
    public Long getContractCount() { return contractCount; }
    public void setContractCount(Long contractCount) { this.contractCount = contractCount; }
    public BigDecimal getContractAmount() { return contractAmount; }
    public void setContractAmount(BigDecimal contractAmount) { this.contractAmount = contractAmount; }
}
