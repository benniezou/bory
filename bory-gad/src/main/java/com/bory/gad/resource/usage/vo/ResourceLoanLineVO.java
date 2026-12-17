package com.bory.gad.resource.usage.vo;

/** 办公资源借用明细视图。 */
public class ResourceLoanLineVO {

    private String id;
    private String loanId;
    private Integer lineNo;
    private String resourceId;
    private String allocationId;
    private String loanQty;
    private String returnedQty;
    private String conditionBefore;
    private String conditionAfter;
    private String lineStatus;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getLoanId() { return loanId; }
    public void setLoanId(String loanId) { this.loanId = loanId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getAllocationId() { return allocationId; }
    public void setAllocationId(String allocationId) { this.allocationId = allocationId; }
    public String getLoanQty() { return loanQty; }
    public void setLoanQty(String loanQty) { this.loanQty = loanQty; }
    public String getReturnedQty() { return returnedQty; }
    public void setReturnedQty(String returnedQty) { this.returnedQty = returnedQty; }
    public String getConditionBefore() { return conditionBefore; }
    public void setConditionBefore(String conditionBefore) { this.conditionBefore = conditionBefore; }
    public String getConditionAfter() { return conditionAfter; }
    public void setConditionAfter(String conditionAfter) { this.conditionAfter = conditionAfter; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
