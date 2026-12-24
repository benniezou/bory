package com.bory.crm.analysis.vo;

import java.math.BigDecimal;

/**
 * 通用分组分布项（状态 / 分类 / 满意度等）。
 */
public class CrmAnalysisDistributionVO
{
    private String code;
    private Long count = 0L;
    private BigDecimal amount = BigDecimal.ZERO;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public Long getCount() { return count; }
    public void setCount(Long count) { this.count = count; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
