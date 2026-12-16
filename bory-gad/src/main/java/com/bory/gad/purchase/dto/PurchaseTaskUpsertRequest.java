package com.bory.gad.purchase.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 采购任务建单/修改/分派/变更/关闭请求体（复用同一容器，按动作取用对应字段）。
 *
 * <p>company_id 显式传入但服务端只做收窄；applicant/request 快照字段由服务端从请购域读取，
 * 前端传值忽略（PT-E13）。
 */
public class PurchaseTaskUpsertRequest {

    private Long id;

    private Long companyId;

    /** 乐观锁版本（修改/动作必填，取详情返回值） */
    private Integer version;

    private String taskTitle;

    private Long requestId;

    private BigDecimal budgetAmount;

    private String currencyCode;

    /** yyyy-MM-dd */
    private String plannedStartDate;

    /** yyyy-MM-dd */
    private String plannedFinishDate;

    private Long deliveryLocationId;

    private String deliveryAddressSnapshot;

    private List<String> attachmentRefs;

    /** 任务明细行（建单/草稿修改必填；一行一请购明细锚点） */
    private List<PurchaseTaskLineInput> lines;

    private String remark;

    // ---------------------------------------------- 分派/重派

    /** 主办执行人（分派必填，唯一） */
    private Long ownerUserId;

    /** 协作执行人（可空） */
    private List<Long> collaboratorUserIds;

    private String assignRemark;

    // ---------------------------------------------- 变更申请（02.1.4 §8）

    /** QTY/ITEM/SUPPLIER/DATE/OTHER */
    private String changeType;

    /** 受影响请购明细（QTY 变更必填） */
    private Long requestLineId;

    /** 变更后分派数量（QTY 用） */
    private BigDecimal newAssignedQty;

    /** 变更后计划完成日（DATE 用，yyyy-MM-dd） */
    private String newFinishDate;

    /** 变更后供应商（SUPPLIER 用，仅留痕） */
    private Long newSupplierId;

    /** 变更前后快照摘要（JSON 文本） */
    private String beforeJson;

    private String afterJson;

    // ---------------------------------------------- 原因类

    /** 拒绝原因 / 取消原因 / 关闭原因 / 重开原因 / 变更原因 */
    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public BigDecimal getBudgetAmount() { return budgetAmount; }
    public void setBudgetAmount(BigDecimal budgetAmount) { this.budgetAmount = budgetAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getPlannedStartDate() { return plannedStartDate; }
    public void setPlannedStartDate(String plannedStartDate) { this.plannedStartDate = plannedStartDate; }
    public String getPlannedFinishDate() { return plannedFinishDate; }
    public void setPlannedFinishDate(String plannedFinishDate) { this.plannedFinishDate = plannedFinishDate; }
    public Long getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(Long deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getDeliveryAddressSnapshot() { return deliveryAddressSnapshot; }
    public void setDeliveryAddressSnapshot(String deliveryAddressSnapshot) { this.deliveryAddressSnapshot = deliveryAddressSnapshot; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public List<PurchaseTaskLineInput> getLines() { return lines; }
    public void setLines(List<PurchaseTaskLineInput> lines) { this.lines = lines; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public List<Long> getCollaboratorUserIds() { return collaboratorUserIds; }
    public void setCollaboratorUserIds(List<Long> collaboratorUserIds) { this.collaboratorUserIds = collaboratorUserIds; }
    public String getAssignRemark() { return assignRemark; }
    public void setAssignRemark(String assignRemark) { this.assignRemark = assignRemark; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
    public Long getRequestLineId() { return requestLineId; }
    public void setRequestLineId(Long requestLineId) { this.requestLineId = requestLineId; }
    public BigDecimal getNewAssignedQty() { return newAssignedQty; }
    public void setNewAssignedQty(BigDecimal newAssignedQty) { this.newAssignedQty = newAssignedQty; }
    public String getNewFinishDate() { return newFinishDate; }
    public void setNewFinishDate(String newFinishDate) { this.newFinishDate = newFinishDate; }
    public Long getNewSupplierId() { return newSupplierId; }
    public void setNewSupplierId(Long newSupplierId) { this.newSupplierId = newSupplierId; }
    public String getBeforeJson() { return beforeJson; }
    public void setBeforeJson(String beforeJson) { this.beforeJson = beforeJson; }
    public String getAfterJson() { return afterJson; }
    public void setAfterJson(String afterJson) { this.afterJson = afterJson; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
