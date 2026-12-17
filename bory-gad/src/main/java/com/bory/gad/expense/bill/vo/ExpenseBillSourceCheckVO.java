package com.bory.gad.expense.bill.vo;

/** 行政费用来源幂等校验结果。 */
public class ExpenseBillSourceCheckVO {

    private String companyId;
    private String sourceDomain;
    private String sourceBusinessType;
    private String sourceBusinessId;
    private String sourceLineId;
    private String sourceEventId;
    private Boolean sourceKeyDuplicate;
    private Boolean sourceEventDuplicate;
    private Boolean duplicate;

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public String getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(String sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public String getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(String sourceLineId) { this.sourceLineId = sourceLineId; }
    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
    public Boolean getSourceKeyDuplicate() { return sourceKeyDuplicate; }
    public void setSourceKeyDuplicate(Boolean sourceKeyDuplicate) { this.sourceKeyDuplicate = sourceKeyDuplicate; }
    public Boolean getSourceEventDuplicate() { return sourceEventDuplicate; }
    public void setSourceEventDuplicate(Boolean sourceEventDuplicate) { this.sourceEventDuplicate = sourceEventDuplicate; }
    public Boolean getDuplicate() { return duplicate; }
    public void setDuplicate(Boolean duplicate) { this.duplicate = duplicate; }
}
