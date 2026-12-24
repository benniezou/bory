package com.bory.scm.supplier.quality.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_quality_action")
public class ScmSupplierQualityAction implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String actionCode;
    private Long issueId;
    private Long responseId;
    private Long supplierId;
    private String actionType;
    private String actionDescription;
    private Long responsibleContactId;
    private Long internalOwnerId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedFinishAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime actualFinishAt;
    private String actionStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long evidenceFileId;
    private String verificationReferenceId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getActionCode() { return actionCode; }
    public void setActionCode(String actionCode) { this.actionCode = actionCode; }
    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }
    public Long getResponseId() { return responseId; }
    public void setResponseId(Long responseId) { this.responseId = responseId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getActionDescription() { return actionDescription; }
    public void setActionDescription(String actionDescription) { this.actionDescription = actionDescription; }
    public Long getResponsibleContactId() { return responsibleContactId; }
    public void setResponsibleContactId(Long responsibleContactId) { this.responsibleContactId = responsibleContactId; }
    public Long getInternalOwnerId() { return internalOwnerId; }
    public void setInternalOwnerId(Long internalOwnerId) { this.internalOwnerId = internalOwnerId; }
    public LocalDateTime getPlannedFinishAt() { return plannedFinishAt; }
    public void setPlannedFinishAt(LocalDateTime plannedFinishAt) { this.plannedFinishAt = plannedFinishAt; }
    public LocalDateTime getActualFinishAt() { return actualFinishAt; }
    public void setActualFinishAt(LocalDateTime actualFinishAt) { this.actualFinishAt = actualFinishAt; }
    public String getActionStatus() { return actionStatus; }
    public void setActionStatus(String actionStatus) { this.actionStatus = actionStatus; }
    public Long getEvidenceFileId() { return evidenceFileId; }
    public void setEvidenceFileId(Long evidenceFileId) { this.evidenceFileId = evidenceFileId; }
    public String getVerificationReferenceId() { return verificationReferenceId; }
    public void setVerificationReferenceId(String verificationReferenceId) { this.verificationReferenceId = verificationReferenceId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
