package com.bory.gad.purchase.vo;

import java.util.List;

/** 退库单视图：双状态（reviewResult 审核维度 × status 业务维度）分列，动作由服务端计算。 */
public class StockReturnVO {

    private String id;

    private String companyId;

    private String returnNo;

    private String returnDate;

    private String issueId;

    private String issueNo;

    private String returnerId;

    private String returnReason;

    /** STOCK_RETURN / ACCEPTANCE_RETURN（本线只产生 STOCK_RETURN，ACCEPTANCE_RETURN 只读展示） */
    private String returnType;

    private String acceptanceLineId;

    /** 审核维度结论：ACCEPTED/REJECTED/PARTIAL */
    private String reviewResult;

    private String reviewComment;

    private String reviewerId;

    private String reviewedAt;

    /** 业务维度状态 */
    private String status;

    private String confirmedBy;

    private String confirmedAt;

    private String remark;

    private String createdBy;

    private String createdAt;

    private List<StockReturnLineVO> lines;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getReturnNo() { return returnNo; }
    public void setReturnNo(String returnNo) { this.returnNo = returnNo; }
    public String getReturnDate() { return returnDate; }
    public void setReturnDate(String returnDate) { this.returnDate = returnDate; }
    public String getIssueId() { return issueId; }
    public void setIssueId(String issueId) { this.issueId = issueId; }
    public String getIssueNo() { return issueNo; }
    public void setIssueNo(String issueNo) { this.issueNo = issueNo; }
    public String getReturnerId() { return returnerId; }
    public void setReturnerId(String returnerId) { this.returnerId = returnerId; }
    public String getReturnReason() { return returnReason; }
    public void setReturnReason(String returnReason) { this.returnReason = returnReason; }
    public String getReturnType() { return returnType; }
    public void setReturnType(String returnType) { this.returnType = returnType; }
    public String getAcceptanceLineId() { return acceptanceLineId; }
    public void setAcceptanceLineId(String acceptanceLineId) { this.acceptanceLineId = acceptanceLineId; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<StockReturnLineVO> getLines() { return lines; }
    public void setLines(List<StockReturnLineVO> lines) { this.lines = lines; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
