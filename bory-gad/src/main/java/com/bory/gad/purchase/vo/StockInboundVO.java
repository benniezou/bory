package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 入库单出参（GAD-02.1.7 §5 / §11）。
 *
 * <p>{@code status} 为业务维度（DRAFT/CONFIRMED/CANCELLED/REVERSED），
 * {@code reviewStatus} 为审核维度（NOT_REQUIRED/PENDING/APPROVED/REJECTED），
 * 两维一起返回给前端，避免用单一状态猜「已审核未过账」。
 */
public class StockInboundVO {

    private String id;

    private String companyId;

    private String inboundNo;

    private String receiptId;

    private String receiptNo;

    private String acceptanceId;

    private String taskId;

    private String requestId;

    private String inboundDate;

    private String status;

    private String reviewStatus;

    private String operatorId;

    private String reviewerId;

    private String reviewedAt;

    private String confirmedBy;

    private String confirmedAt;

    private String totalQty;

    private String remark;

    private Integer version;

    private String createdAt;

    private List<StockInboundLineVO> lines;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getInboundNo() { return inboundNo; }
    public void setInboundNo(String inboundNo) { this.inboundNo = inboundNo; }
    public String getReceiptId() { return receiptId; }
    public void setReceiptId(String receiptId) { this.receiptId = receiptId; }
    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public String getAcceptanceId() { return acceptanceId; }
    public void setAcceptanceId(String acceptanceId) { this.acceptanceId = acceptanceId; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getInboundDate() { return inboundDate; }
    public void setInboundDate(String inboundDate) { this.inboundDate = inboundDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getTotalQty() { return totalQty; }
    public void setTotalQty(String totalQty) { this.totalQty = totalQty; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<StockInboundLineVO> getLines() { return lines; }
    public void setLines(List<StockInboundLineVO> lines) { this.lines = lines; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
