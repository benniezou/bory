package com.bory.gad.purchase.vo;

import java.util.List;

/** 验收单出参（GAD-02.1.6 §6 / §7）。 */
public class AcceptanceVO {

    private String id;

    private String companyId;

    private String receiptNo;

    private String receiptDate;

    /** PURCHASE/TRANSFER/OTHER */
    private String sourceType;

    private String arrivalId;

    private String arrivalNo;

    private String taskId;

    private String executionId;

    private String requestId;

    private String supplierId;

    /** 收货部门（草稿回显用：缺列会让编辑表单把已存部门提交为 null 而清空） */
    private String receiverDeptId;

    private String receiptType;

    /** 是否需非本人复核（0/1） */
    private String needReview;

    private String status;

    private String submittedBy;

    private String submittedAt;

    private String inspectorId;

    private String inspectedAt;

    /** ACCEPTED/REJECTED/PARTIAL */
    private String reviewResult;

    private String reviewComment;

    private String reviewerConfirmId;

    private String reviewerConfirmAt;

    /** NOT_INBOUND/PARTIAL/COMPLETED */
    private String inboundStatus;

    private String closedFlag;

    private String totalQty;

    private String acceptedQty;

    private String rejectedQty;

    private String remark;

    private Integer version;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private List<AcceptanceLineVO> lines;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public String getReceiptDate() { return receiptDate; }
    public void setReceiptDate(String receiptDate) { this.receiptDate = receiptDate; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getArrivalId() { return arrivalId; }
    public void setArrivalId(String arrivalId) { this.arrivalId = arrivalId; }
    public String getArrivalNo() { return arrivalNo; }
    public void setArrivalNo(String arrivalNo) { this.arrivalNo = arrivalNo; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getExecutionId() { return executionId; }
    public void setExecutionId(String executionId) { this.executionId = executionId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getReceiverDeptId() { return receiverDeptId; }
    public void setReceiverDeptId(String receiverDeptId) { this.receiverDeptId = receiverDeptId; }
    public String getReceiptType() { return receiptType; }
    public void setReceiptType(String receiptType) { this.receiptType = receiptType; }
    public String getNeedReview() { return needReview; }
    public void setNeedReview(String needReview) { this.needReview = needReview; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(String submittedBy) { this.submittedBy = submittedBy; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getInspectorId() { return inspectorId; }
    public void setInspectorId(String inspectorId) { this.inspectorId = inspectorId; }
    public String getInspectedAt() { return inspectedAt; }
    public void setInspectedAt(String inspectedAt) { this.inspectedAt = inspectedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getReviewerConfirmId() { return reviewerConfirmId; }
    public void setReviewerConfirmId(String reviewerConfirmId) { this.reviewerConfirmId = reviewerConfirmId; }
    public String getReviewerConfirmAt() { return reviewerConfirmAt; }
    public void setReviewerConfirmAt(String reviewerConfirmAt) { this.reviewerConfirmAt = reviewerConfirmAt; }
    public String getInboundStatus() { return inboundStatus; }
    public void setInboundStatus(String inboundStatus) { this.inboundStatus = inboundStatus; }
    public String getClosedFlag() { return closedFlag; }
    public void setClosedFlag(String closedFlag) { this.closedFlag = closedFlag; }
    public String getTotalQty() { return totalQty; }
    public void setTotalQty(String totalQty) { this.totalQty = totalQty; }
    public String getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(String acceptedQty) { this.acceptedQty = acceptedQty; }
    public String getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(String rejectedQty) { this.rejectedQty = rejectedQty; }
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
    public List<AcceptanceLineVO> getLines() { return lines; }
    public void setLines(List<AcceptanceLineVO> lines) { this.lines = lines; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
