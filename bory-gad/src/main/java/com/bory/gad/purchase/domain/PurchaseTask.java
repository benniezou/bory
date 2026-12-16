package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采购任务单（表 gad_purchase_task，GAD-02.1.4）。
 *
 * <p>任务双轨：业务状态 {@code status} 与复核轨 {@code accept_status}（接受）/
 * {@code confirm_status}（结果确认）分列落库；APPROVED 语义不等于业务生效，
 * 每次流转同事务写 gad_status_log（DIM_BUSINESS / DIM_REVIEW）。
 * 表上没有独立的 review_status 列，复核维度由接受/确认两列 + 变更复核承载。
 */
@TableName("gad_purchase_task")
public class PurchaseTask implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_ASSIGNED = "ASSIGNED";

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";

    public static final String STATUS_PARTIAL_COMPLETED = "PARTIAL_COMPLETED";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_CLOSED = "CLOSED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String ACCEPT_PENDING = "PENDING";

    public static final String ACCEPT_PARTIAL = "PARTIAL";

    public static final String ACCEPT_ACCEPTED = "ACCEPTED";

    public static final String ACCEPT_REJECTED = "REJECTED";

    public static final String CONFIRM_NOT_CHECKED = "NOT_CHECKED";

    public static final String CONFIRM_PENDING = "PENDING";

    public static final String CONFIRM_CONFIRMED = "CONFIRMED";

    public static final String CONFIRM_REJECTED = "REJECTED";

    public static final String ROLE_OWNER = "OWNER";

    public static final String ROLE_COLLABORATOR = "COLLABORATOR";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("task_no")
    private String taskNo;

    @TableField("task_title")
    private String taskTitle;

    @TableField("request_id")
    private Long requestId;

    @TableField("request_no_snapshot")
    private String requestNoSnapshot;

    @TableField("applicant_id")
    private Long applicantId;

    @TableField("applicant_dept_id")
    private Long applicantDeptId;

    @TableField("owner_user_id")
    private Long ownerUserId;

    @TableField("status")
    private String status;

    @TableField("accept_status")
    private String acceptStatus;

    @TableField("confirm_status")
    private String confirmStatus;

    @TableField("demand_type")
    private String demandType;

    @TableField("budget_amount")
    private BigDecimal budgetAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("planned_start_date")
    private LocalDate plannedStartDate;

    @TableField("planned_finish_date")
    private LocalDate plannedFinishDate;

    @TableField("delivery_location_id")
    private Long deliveryLocationId;

    @TableField("delivery_address_snapshot")
    private String deliveryAddressSnapshot;

    @TableField("attachment_refs")
    private String attachmentRefs;

    @TableField("assign_remark")
    private String assignRemark;

    @TableField("assigned_by")
    private Long assignedBy;

    @TableField("assigned_at")
    private LocalDateTime assignedAt;

    @TableField("completed_by")
    private Long completedBy;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("closed_flag")
    private String closedFlag;

    @TableField("closed_by")
    private Long closedBy;

    @TableField("closed_at")
    private LocalDateTime closedAt;

    @TableField("close_reason")
    private String closeReason;

    @TableField("remark")
    private String remark;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }
    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getRequestNoSnapshot() { return requestNoSnapshot; }
    public void setRequestNoSnapshot(String requestNoSnapshot) { this.requestNoSnapshot = requestNoSnapshot; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public Long getApplicantDeptId() { return applicantDeptId; }
    public void setApplicantDeptId(Long applicantDeptId) { this.applicantDeptId = applicantDeptId; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAcceptStatus() { return acceptStatus; }
    public void setAcceptStatus(String acceptStatus) { this.acceptStatus = acceptStatus; }
    public String getConfirmStatus() { return confirmStatus; }
    public void setConfirmStatus(String confirmStatus) { this.confirmStatus = confirmStatus; }
    public String getDemandType() { return demandType; }
    public void setDemandType(String demandType) { this.demandType = demandType; }
    public BigDecimal getBudgetAmount() { return budgetAmount; }
    public void setBudgetAmount(BigDecimal budgetAmount) { this.budgetAmount = budgetAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getPlannedStartDate() { return plannedStartDate; }
    public void setPlannedStartDate(LocalDate plannedStartDate) { this.plannedStartDate = plannedStartDate; }
    public LocalDate getPlannedFinishDate() { return plannedFinishDate; }
    public void setPlannedFinishDate(LocalDate plannedFinishDate) { this.plannedFinishDate = plannedFinishDate; }
    public Long getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(Long deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getDeliveryAddressSnapshot() { return deliveryAddressSnapshot; }
    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) { this.deliveryAddressSnapshot = deliveryAddressSnapshot; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getAssignRemark() { return assignRemark; }
    public void setAssignRemark(String assignRemark) { this.assignRemark = assignRemark; }
    public Long getAssignedBy() { return assignedBy; }
    public void setAssignedBy(Long assignedBy) { this.assignedBy = assignedBy; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
    public Long getCompletedBy() { return completedBy; }
    public void setCompletedBy(Long completedBy) { this.completedBy = completedBy; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getClosedFlag() { return closedFlag; }
    public void setClosedFlag(String closedFlag) { this.closedFlag = closedFlag; }
    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public String getCloseReason() { return closeReason; }
    public void setCloseReason(String closeReason) { this.closeReason = closeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
