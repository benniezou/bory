package com.bory.gad.resource.usage.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 办公资源借用单新增/修改请求。
 */
public class ResourceLoanUpsertRequest {

    private Long companyId;
    private Long borrowerDeptId;
    private String loanPurpose;
    private LocalDateTime expectedReturnAt;
    private String remark;
    private Integer ruleVersion;
    private List<ResourceLoanLineRequest> lines;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getBorrowerDeptId() {
        return borrowerDeptId;
    }

    public void setBorrowerDeptId(Long borrowerDeptId) {
        this.borrowerDeptId = borrowerDeptId;
    }

    public String getLoanPurpose() {
        return loanPurpose;
    }

    public void setLoanPurpose(String loanPurpose) {
        this.loanPurpose = loanPurpose;
    }

    public LocalDateTime getExpectedReturnAt() {
        return expectedReturnAt;
    }

    public void setExpectedReturnAt(LocalDateTime expectedReturnAt) {
        this.expectedReturnAt = expectedReturnAt;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Integer getRuleVersion() {
        return ruleVersion;
    }

    public void setRuleVersion(Integer ruleVersion) {
        this.ruleVersion = ruleVersion;
    }

    public List<ResourceLoanLineRequest> getLines() {
        return lines;
    }

    public void setLines(List<ResourceLoanLineRequest> lines) {
        this.lines = lines;
    }
}
