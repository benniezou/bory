package com.bory.crm.invoice.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * CRM-06 开票审批记录，字段严格对应 crm_invoice_approval（不含 version）。
 */
@TableName("crm_invoice_approval")
public class CrmInvoiceApproval extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("application_id")
    private Long applicationId;

    @TableField("approval_round")
    private Integer approvalRound;

    @TableField("approval_level")
    private Integer approvalLevel;

    @TableField("approval_action")
    private String approvalAction;

    @TableField(value = "approver_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long approverEmployeeId;

    @TableField(value = "approval_comment", updateStrategy = FieldStrategy.ALWAYS)
    private String approvalComment;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("approval_at")
    private LocalDateTime approvalAt;

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Integer getApprovalRound() { return approvalRound; }
    public void setApprovalRound(Integer approvalRound) { this.approvalRound = approvalRound; }
    public Integer getApprovalLevel() { return approvalLevel; }
    public void setApprovalLevel(Integer approvalLevel) { this.approvalLevel = approvalLevel; }
    public String getApprovalAction() { return approvalAction; }
    public void setApprovalAction(String approvalAction) { this.approvalAction = approvalAction; }
    public Long getApproverEmployeeId() { return approverEmployeeId; }
    public void setApproverEmployeeId(Long approverEmployeeId) { this.approverEmployeeId = approverEmployeeId; }
    public String getApprovalComment() { return approvalComment; }
    public void setApprovalComment(String approvalComment) { this.approvalComment = approvalComment; }
    public LocalDateTime getApprovalAt() { return approvalAt; }
    public void setApprovalAt(LocalDateTime approvalAt) { this.approvalAt = approvalAt; }
}
