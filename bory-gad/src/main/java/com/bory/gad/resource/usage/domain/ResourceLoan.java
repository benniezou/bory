package com.bory.gad.resource.usage.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD办公资源借用单（gad_resource_loan）。
 */
@TableName("gad_resource_loan")
public class ResourceLoan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("loan_no")
    private String loanNo;

    @TableField("borrower_id")
    private Long borrowerId;

    @TableField("borrower_dept_id")
    private Long borrowerDeptId;

    @TableField("loan_purpose")
    private String loanPurpose;

    @TableField("expected_return_at")
    private LocalDateTime expectedReturnAt;

    @TableField("actual_return_at")
    private LocalDateTime actualReturnAt;

    @TableField("status")
    private String status;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("return_confirmed_by")
    private Long returnConfirmedBy;

    @TableField("return_confirmed_at")
    private LocalDateTime returnConfirmedAt;

    @TableField("rule_version")
    private Integer ruleVersion;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getLoanNo() {
        return loanNo;
    }

    public void setLoanNo(String loanNo) {
        this.loanNo = loanNo;
    }

    public Long getBorrowerId() {
        return borrowerId;
    }

    public void setBorrowerId(Long borrowerId) {
        this.borrowerId = borrowerId;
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

    public LocalDateTime getActualReturnAt() {
        return actualReturnAt;
    }

    public void setActualReturnAt(LocalDateTime actualReturnAt) {
        this.actualReturnAt = actualReturnAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Long getConfirmedBy() {
        return confirmedBy;
    }

    public void setConfirmedBy(Long confirmedBy) {
        this.confirmedBy = confirmedBy;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(LocalDateTime confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public Long getReturnConfirmedBy() {
        return returnConfirmedBy;
    }

    public void setReturnConfirmedBy(Long returnConfirmedBy) {
        this.returnConfirmedBy = returnConfirmedBy;
    }

    public LocalDateTime getReturnConfirmedAt() {
        return returnConfirmedAt;
    }

    public void setReturnConfirmedAt(LocalDateTime returnConfirmedAt) {
        this.returnConfirmedAt = returnConfirmedAt;
    }

    public Integer getRuleVersion() {
        return ruleVersion;
    }

    public void setRuleVersion(Integer ruleVersion) {
        this.ruleVersion = ruleVersion;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
