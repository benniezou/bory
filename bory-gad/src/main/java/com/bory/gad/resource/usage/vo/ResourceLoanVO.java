package com.bory.gad.resource.usage.vo;

import java.util.List;

/** 办公资源借用单视图。 */
public class ResourceLoanVO {

    private String id;
    private String companyId;
    private String loanNo;
    private String borrowerId;
    private String borrowerDeptId;
    private String loanPurpose;
    private String expectedReturnAt;
    private String actualReturnAt;
    private String status;
    private String submittedAt;
    private String confirmedBy;
    private String confirmedAt;
    private String returnConfirmedBy;
    private String returnConfirmedAt;
    private Integer ruleVersion;
    private String remark;
    private String createdAt;

    /** 借用明细（仅详情返回） */
    private List<ResourceLoanLineVO> lines;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getLoanNo() { return loanNo; }
    public void setLoanNo(String loanNo) { this.loanNo = loanNo; }
    public String getBorrowerId() { return borrowerId; }
    public void setBorrowerId(String borrowerId) { this.borrowerId = borrowerId; }
    public String getBorrowerDeptId() { return borrowerDeptId; }
    public void setBorrowerDeptId(String borrowerDeptId) { this.borrowerDeptId = borrowerDeptId; }
    public String getLoanPurpose() { return loanPurpose; }
    public void setLoanPurpose(String loanPurpose) { this.loanPurpose = loanPurpose; }
    public String getExpectedReturnAt() { return expectedReturnAt; }
    public void setExpectedReturnAt(String expectedReturnAt) { this.expectedReturnAt = expectedReturnAt; }
    public String getActualReturnAt() { return actualReturnAt; }
    public void setActualReturnAt(String actualReturnAt) { this.actualReturnAt = actualReturnAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getReturnConfirmedBy() { return returnConfirmedBy; }
    public void setReturnConfirmedBy(String returnConfirmedBy) { this.returnConfirmedBy = returnConfirmedBy; }
    public String getReturnConfirmedAt() { return returnConfirmedAt; }
    public void setReturnConfirmedAt(String returnConfirmedAt) { this.returnConfirmedAt = returnConfirmedAt; }
    public Integer getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(Integer ruleVersion) { this.ruleVersion = ruleVersion; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<ResourceLoanLineVO> getLines() { return lines; }
    public void setLines(List<ResourceLoanLineVO> lines) { this.lines = lines; }
}
