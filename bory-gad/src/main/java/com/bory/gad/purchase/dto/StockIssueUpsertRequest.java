package com.bory.gad.purchase.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 领用单新建/修改请求：单号、状态、审计列由服务端写入，不接受前端传值。 */
public class StockIssueUpsertRequest {

    private Long id;

    private Long companyId;

    private LocalDateTime issueDate;

    /** DEPARTMENT/PERSONAL/PUBLIC_AREA/OTHER */
    private String issueType;

    private Long applicantId;

    private Long applicantDeptId;

    private Long recipientId;

    private Long recipientDeptId;

    private Long targetLocationId;

    private String purpose;

    private String remark;

    private List<StockIssueLineInput> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getIssueDate() { return issueDate; }
    public void setIssueDate(LocalDateTime issueDate) { this.issueDate = issueDate; }
    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public Long getApplicantDeptId() { return applicantDeptId; }
    public void setApplicantDeptId(Long applicantDeptId) { this.applicantDeptId = applicantDeptId; }
    public Long getRecipientId() { return recipientId; }
    public void setRecipientId(Long recipientId) { this.recipientId = recipientId; }
    public Long getRecipientDeptId() { return recipientDeptId; }
    public void setRecipientDeptId(Long recipientDeptId) { this.recipientDeptId = recipientDeptId; }
    public Long getTargetLocationId() { return targetLocationId; }
    public void setTargetLocationId(Long targetLocationId) { this.targetLocationId = targetLocationId; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<StockIssueLineInput> getLines() { return lines; }
    public void setLines(List<StockIssueLineInput> lines) { this.lines = lines; }
}
