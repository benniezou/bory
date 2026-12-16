package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 月度结账批次出参（GAD-02.1.8 §10）。
 *
 * <p>两条状态轨分开展示：status 是审批态，closeState 是批次生命周期
 * （PROVISIONAL / FINAL / SUPERSEDED / CANCELLED），重跑保留旧批次只置 SUPERSEDED。
 */
public class MonthCloseVO {

    private String id;

    private String companyId;

    private String closeNo;

    private String periodKey;

    /** PROVISIONAL / FINAL。 */
    private String batchType;

    /** DRAFT / SUBMITTED / REVIEWED / REJECTED。 */
    private String status;

    /** PROVISIONAL / FINAL / SUPERSEDED / CANCELLED。 */
    private String closeState;

    /** 期间是否已锁（PROVISIONAL 与 FINAL 都锁写）。 */
    private Boolean periodLocked;

    private String procurementAmount;

    private String acceptanceAmount;

    private String invoiceAmount;

    /** 财务未同步时为 null，不是 0。 */
    private String paymentAmount;

    private String diffAmount;

    private String currencyCode;

    private List<String> dataMissingFlags;

    private String dataAsOf;

    private String submittedBy;

    private String submittedByName;

    private String submittedAt;

    private String reviewedBy;

    private String reviewedByName;

    private String reviewedAt;

    private String reviewOpinion;

    private String reopenedBy;

    private String reopenedByName;

    private String reopenedAt;

    private String reopenReason;

    /** 取代本批次的新批次 ID。 */
    private String supersededById;

    /** 快照行数（详情列表按类型分列）。 */
    private Integer snapshotCount;

    private String remark;

    private Integer version;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCloseNo() { return closeNo; }
    public void setCloseNo(String closeNo) { this.closeNo = closeNo; }
    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }
    public String getBatchType() { return batchType; }
    public void setBatchType(String batchType) { this.batchType = batchType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCloseState() { return closeState; }
    public void setCloseState(String closeState) { this.closeState = closeState; }
    public Boolean getPeriodLocked() { return periodLocked; }
    public void setPeriodLocked(Boolean periodLocked) { this.periodLocked = periodLocked; }
    public String getProcurementAmount() { return procurementAmount; }
    public void setProcurementAmount(String procurementAmount) { this.procurementAmount = procurementAmount; }
    public String getAcceptanceAmount() { return acceptanceAmount; }
    public void setAcceptanceAmount(String acceptanceAmount) { this.acceptanceAmount = acceptanceAmount; }
    public String getInvoiceAmount() { return invoiceAmount; }
    public void setInvoiceAmount(String invoiceAmount) { this.invoiceAmount = invoiceAmount; }
    public String getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(String paymentAmount) { this.paymentAmount = paymentAmount; }
    public String getDiffAmount() { return diffAmount; }
    public void setDiffAmount(String diffAmount) { this.diffAmount = diffAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public List<String> getDataMissingFlags() { return dataMissingFlags; }
    public void setDataMissingFlags(List<String> dataMissingFlags) { this.dataMissingFlags = dataMissingFlags; }
    public String getDataAsOf() { return dataAsOf; }
    public void setDataAsOf(String dataAsOf) { this.dataAsOf = dataAsOf; }
    public String getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(String submittedBy) { this.submittedBy = submittedBy; }
    public String getSubmittedByName() { return submittedByName; }
    public void setSubmittedByName(String submittedByName) { this.submittedByName = submittedByName; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public String getReviewedByName() { return reviewedByName; }
    public void setReviewedByName(String reviewedByName) { this.reviewedByName = reviewedByName; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewOpinion() { return reviewOpinion; }
    public void setReviewOpinion(String reviewOpinion) { this.reviewOpinion = reviewOpinion; }
    public String getReopenedBy() { return reopenedBy; }
    public void setReopenedBy(String reopenedBy) { this.reopenedBy = reopenedBy; }
    public String getReopenedByName() { return reopenedByName; }
    public void setReopenedByName(String reopenedByName) { this.reopenedByName = reopenedByName; }
    public String getReopenedAt() { return reopenedAt; }
    public void setReopenedAt(String reopenedAt) { this.reopenedAt = reopenedAt; }
    public String getReopenReason() { return reopenReason; }
    public void setReopenReason(String reopenReason) { this.reopenReason = reopenReason; }
    public String getSupersededById() { return supersededById; }
    public void setSupersededById(String supersededById) { this.supersededById = supersededById; }
    public Integer getSnapshotCount() { return snapshotCount; }
    public void setSnapshotCount(Integer snapshotCount) { this.snapshotCount = snapshotCount; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
