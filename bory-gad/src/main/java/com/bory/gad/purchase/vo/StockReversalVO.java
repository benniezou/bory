package com.bory.gad.purchase.vo;

import java.util.List;

/** 库存冲销单视图。 */
public class StockReversalVO {

    private String id;

    private String companyId;

    private String reversalNo;

    private String originalType;

    private String originalBusinessId;

    private String originalLineId;

    private String originalTransactionId;

    private String reversalReason;

    private String reversalType;

    private String reversalQty;

    private String status;

    private String applicantId;

    private String reviewerId;

    private String reviewedAt;

    private String reviewResult;

    private String postedAt;

    private String reversalTransactionId;

    private String createdAt;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getReversalNo() { return reversalNo; }
    public void setReversalNo(String reversalNo) { this.reversalNo = reversalNo; }
    public String getOriginalType() { return originalType; }
    public void setOriginalType(String originalType) { this.originalType = originalType; }
    public String getOriginalBusinessId() { return originalBusinessId; }
    public void setOriginalBusinessId(String originalBusinessId) { this.originalBusinessId = originalBusinessId; }
    public String getOriginalLineId() { return originalLineId; }
    public void setOriginalLineId(String originalLineId) { this.originalLineId = originalLineId; }
    public String getOriginalTransactionId() { return originalTransactionId; }
    public void setOriginalTransactionId(String originalTransactionId) { this.originalTransactionId = originalTransactionId; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public String getReversalType() { return reversalType; }
    public void setReversalType(String reversalType) { this.reversalType = reversalType; }
    public String getReversalQty() { return reversalQty; }
    public void setReversalQty(String reversalQty) { this.reversalQty = reversalQty; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getApplicantId() { return applicantId; }
    public void setApplicantId(String applicantId) { this.applicantId = applicantId; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getPostedAt() { return postedAt; }
    public void setPostedAt(String postedAt) { this.postedAt = postedAt; }
    public String getReversalTransactionId() { return reversalTransactionId; }
    public void setReversalTransactionId(String reversalTransactionId) { this.reversalTransactionId = reversalTransactionId; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
