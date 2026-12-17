package com.bory.gad.expense.bill.dto;

/** 行政费用来源幂等校验查询条件。 */
public class ExpenseBillSourceQuery {

    private Long companyId;
    private String sourceDomain;
    private String sourceBusinessType;
    private Long sourceBusinessId;
    private Long sourceLineId;
    private String sourceEventId;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }
    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
}
