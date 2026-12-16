package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 行政采购申请单出参（GAD-02.1.3）。
 *
 * <p>ID / 金额 / 日期一律字符串出：雪花 ID 超 JS 安全整数，金额字符串避免二次舍入。
 * availableActions 是前端按钮显隐的唯一依据（服务端计算，02.5.3.2.1）。
 */
public class RequisitionVO {

    private String id;

    private String companyId;

    private String requestNo;

    /** yyyy-MM-dd */
    private String requestDate;

    private String applicantId;

    private String applicantDeptId;

    private String requestReason;

    private String requiredDate;

    private String deliveryLocationId;

    private String deliveryAddressSnapshot;

    private String receiverName;

    private String receiverPhone;

    private String attachmentRefs;

    private String budgetState;

    private String budgetRef;

    /** 预算缺失说明（G8：BUDGET_MISSING 提交必填） */
    private String budgetAbsentReason;

    private String costCenterId;

    private String projectRef;

    private String priority;

    private String demandType;

    private String estimatedAmount;

    private String currencyCode;

    /** 业务维度（权威） */
    private String status;

    /** 审核维度 */
    private String reviewStatus;

    private Integer changeCount;

    private String lastChangeType;

    private String closedFlag;

    private String closedBy;

    private String closedAt;

    private String closeReason;

    private String submittedBy;

    private String submittedAt;

    private String reviewerId;

    private String reviewedAt;

    private String reviewResult;

    private String reviewComment;

    private String cancelledBy;

    private String cancelledAt;

    private String cancelReason;

    private String remark;

    private Integer version;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private List<RequisitionLineVO> lines;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getRequestNo() { return requestNo; }
    public void setRequestNo(String requestNo) { this.requestNo = requestNo; }
    public String getRequestDate() { return requestDate; }
    public void setRequestDate(String requestDate) { this.requestDate = requestDate; }
    public String getApplicantId() { return applicantId; }
    public void setApplicantId(String applicantId) { this.applicantId = applicantId; }
    public String getApplicantDeptId() { return applicantDeptId; }
    public void setApplicantDeptId(String applicantDeptId) { this.applicantDeptId = applicantDeptId; }
    public String getRequestReason() { return requestReason; }
    public void setRequestReason(String requestReason) { this.requestReason = requestReason; }
    public String getRequiredDate() { return requiredDate; }
    public void setRequiredDate(String requiredDate) { this.requiredDate = requiredDate; }
    public String getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(String deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getDeliveryAddressSnapshot() { return deliveryAddressSnapshot; }
    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) { this.deliveryAddressSnapshot = deliveryAddressSnapshot; }
    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }
    public String getReceiverPhone() { return receiverPhone; }
    public void setReceiverPhone(String receiverPhone) { this.receiverPhone = receiverPhone; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getBudgetState() { return budgetState; }
    public void setBudgetState(String budgetState) { this.budgetState = budgetState; }
    public String getBudgetRef() { return budgetRef; }
    public void setBudgetRef(String budgetRef) { this.budgetRef = budgetRef; }
    public String getBudgetAbsentReason() { return budgetAbsentReason; }
    public void setBudgetAbsentReason(String budgetAbsentReason) { this.budgetAbsentReason = budgetAbsentReason; }
    public String getCostCenterId() { return costCenterId; }
    public void setCostCenterId(String costCenterId) { this.costCenterId = costCenterId; }
    public String getProjectRef() { return projectRef; }
    public void setProjectRef(String projectRef) { this.projectRef = projectRef; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getDemandType() { return demandType; }
    public void setDemandType(String demandType) { this.demandType = demandType; }
    public String getEstimatedAmount() { return estimatedAmount; }
    public void setEstimatedAmount(String estimatedAmount) { this.estimatedAmount = estimatedAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public Integer getChangeCount() { return changeCount; }
    public void setChangeCount(Integer changeCount) { this.changeCount = changeCount; }
    public String getLastChangeType() { return lastChangeType; }
    public void setLastChangeType(String lastChangeType) { this.lastChangeType = lastChangeType; }
    public String getClosedFlag() { return closedFlag; }
    public void setClosedFlag(String closedFlag) { this.closedFlag = closedFlag; }
    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }
    public String getClosedAt() { return closedAt; }
    public void setClosedAt(String closedAt) { this.closedAt = closedAt; }
    public String getCloseReason() { return closeReason; }
    public void setCloseReason(String closeReason) { this.closeReason = closeReason; }
    public String getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(String submittedBy) { this.submittedBy = submittedBy; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getCancelledBy() { return cancelledBy; }
    public void setCancelledBy(String cancelledBy) { this.cancelledBy = cancelledBy; }
    public String getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(String cancelledAt) { this.cancelledAt = cancelledAt; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<RequisitionLineVO> getLines() { return lines; }
    public void setLines(List<RequisitionLineVO> lines) { this.lines = lines; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
