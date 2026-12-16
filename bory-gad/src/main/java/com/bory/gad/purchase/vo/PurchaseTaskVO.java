package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 采购任务详情出参。
 *
 * <p>双状态并列展示：{@code status}（业务）与 {@code acceptStatus}/{@code confirmStatus}（复核轨）；
 * {@code availableActions} 由服务端按状态矩阵 + 数据范围计算，前端只认它渲染按钮。
 */
public class PurchaseTaskVO {

    private String id;

    private String companyId;

    private String taskNo;

    private String taskTitle;

    private String requestId;

    private String requestNoSnapshot;

    private String applicantId;

    private String applicantDeptId;

    private String ownerUserId;

    private String ownerName;

    private String status;

    private String acceptStatus;

    private String confirmStatus;

    private String demandType;

    private String budgetAmount;

    private String currencyCode;

    private String plannedStartDate;

    private String plannedFinishDate;

    private String deliveryLocationId;

    private String deliveryAddressSnapshot;

    private List<String> attachmentRefs;

    private String assignRemark;

    private String assignedBy;

    private String assignedAt;

    private String completedBy;

    private String completedAt;

    private String closedFlag;

    private String closedBy;

    private String closedAt;

    private String closeReason;

    private String remark;

    private Integer version;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private List<PurchaseTaskItemVO> lines;

    private List<AssigneeVO> assignees;

    private List<ChangeVO> changes;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }
    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getRequestNoSnapshot() { return requestNoSnapshot; }
    public void setRequestNoSnapshot(String requestNoSnapshot) { this.requestNoSnapshot = requestNoSnapshot; }
    public String getApplicantId() { return applicantId; }
    public void setApplicantId(String applicantId) { this.applicantId = applicantId; }
    public String getApplicantDeptId() { return applicantDeptId; }
    public void setApplicantDeptId(String applicantDeptId) { this.applicantDeptId = applicantDeptId; }
    public String getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(String ownerUserId) { this.ownerUserId = ownerUserId; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAcceptStatus() { return acceptStatus; }
    public void setAcceptStatus(String acceptStatus) { this.acceptStatus = acceptStatus; }
    public String getConfirmStatus() { return confirmStatus; }
    public void setConfirmStatus(String confirmStatus) { this.confirmStatus = confirmStatus; }
    public String getDemandType() { return demandType; }
    public void setDemandType(String demandType) { this.demandType = demandType; }
    public String getBudgetAmount() { return budgetAmount; }
    public void setBudgetAmount(String budgetAmount) { this.budgetAmount = budgetAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getPlannedStartDate() { return plannedStartDate; }
    public void setPlannedStartDate(String plannedStartDate) { this.plannedStartDate = plannedStartDate; }
    public String getPlannedFinishDate() { return plannedFinishDate; }
    public void setPlannedFinishDate(String plannedFinishDate) { this.plannedFinishDate = plannedFinishDate; }
    public String getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(String deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getDeliveryAddressSnapshot() { return deliveryAddressSnapshot; }
    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) { this.deliveryAddressSnapshot = deliveryAddressSnapshot; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getAssignRemark() { return assignRemark; }
    public void setAssignRemark(String assignRemark) { this.assignRemark = assignRemark; }
    public String getAssignedBy() { return assignedBy; }
    public void setAssignedBy(String assignedBy) { this.assignedBy = assignedBy; }
    public String getAssignedAt() { return assignedAt; }
    public void setAssignedAt(String assignedAt) { this.assignedAt = assignedAt; }
    public String getCompletedBy() { return completedBy; }
    public void setCompletedBy(String completedBy) { this.completedBy = completedBy; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getClosedFlag() { return closedFlag; }
    public void setClosedFlag(String closedFlag) { this.closedFlag = closedFlag; }
    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }
    public String getClosedAt() { return closedAt; }
    public void setClosedAt(String closedAt) { this.closedAt = closedAt; }
    public String getCloseReason() { return closeReason; }
    public void setCloseReason(String closeReason) { this.closeReason = closeReason; }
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
    public List<PurchaseTaskItemVO> getLines() { return lines; }
    public void setLines(List<PurchaseTaskItemVO> lines) { this.lines = lines; }
    public List<AssigneeVO> getAssignees() { return assignees; }
    public void setAssignees(List<AssigneeVO> assignees) { this.assignees = assignees; }
    public List<ChangeVO> getChanges() { return changes; }
    public void setChanges(List<ChangeVO> changes) { this.changes = changes; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }

    /** 参与人出参（schema 无逐人受理列，撤销以 revokedAt 表达）。 */
    public static class AssigneeVO {
        private String id;
        private String userId;
        private String userName;
        private String nickName;
        private String participantRole;
        private String assignedBy;
        private String assignedAt;
        private String revokedAt;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
        public String getNickName() { return nickName; }
        public void setNickName(String nickName) { this.nickName = nickName; }
        public String getParticipantRole() { return participantRole; }
        public void setParticipantRole(String participantRole) { this.participantRole = participantRole; }
        public String getAssignedBy() { return assignedBy; }
        public void setAssignedBy(String assignedBy) { this.assignedBy = assignedBy; }
        public String getAssignedAt() { return assignedAt; }
        public void setAssignedAt(String assignedAt) { this.assignedAt = assignedAt; }
        public String getRevokedAt() { return revokedAt; }
        public void setRevokedAt(String revokedAt) { this.revokedAt = revokedAt; }
    }

    /** 变更申请出参（reviewStatus：PENDING/APPROVED/REJECTED）。 */
    public static class ChangeVO {
        private String id;
        private String taskId;
        private String changeType;
        private String beforeJson;
        private String afterJson;
        private String changeReason;
        private String reviewStatus;
        private String changedBy;
        private String changedAt;
        private String reviewedBy;
        private String reviewedAt;
        private String reviewOpinion;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public String getChangeType() { return changeType; }
        public void setChangeType(String changeType) { this.changeType = changeType; }
        public String getBeforeJson() { return beforeJson; }
        public void setBeforeJson(String beforeJson) { this.beforeJson = beforeJson; }
        public String getAfterJson() { return afterJson; }
        public void setAfterJson(String afterJson) { this.afterJson = afterJson; }
        public String getChangeReason() { return changeReason; }
        public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
        public String getReviewStatus() { return reviewStatus; }
        public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
        public String getChangedBy() { return changedBy; }
        public void setChangedBy(String changedBy) { this.changedBy = changedBy; }
        public String getChangedAt() { return changedAt; }
        public void setChangedAt(String changedAt) { this.changedAt = changedAt; }
        public String getReviewedBy() { return reviewedBy; }
        public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
        public String getReviewedAt() { return reviewedAt; }
        public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
        public String getReviewOpinion() { return reviewOpinion; }
        public void setReviewOpinion(String reviewOpinion) { this.reviewOpinion = reviewOpinion; }
    }
}
