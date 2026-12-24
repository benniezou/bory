package com.bory.crm.contract.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * CRM-04 合同/变更审批记录（crm_contract_approval）。
 */
@TableName("crm_contract_approval")
public class CrmContractApproval extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("contract_id")
    private Long contractId;

    @TableField(value = "change_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long changeId;

    @TableField(value = "approval_round", updateStrategy = FieldStrategy.ALWAYS)
    private Integer approvalRound;

    @TableField(value = "approval_action", updateStrategy = FieldStrategy.ALWAYS)
    private String approvalAction;

    @TableField(value = "approval_level", updateStrategy = FieldStrategy.ALWAYS)
    private Integer approvalLevel;

    @TableField(value = "approver_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long approverEmployeeId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "approval_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvalAt;

    @TableField(value = "approval_comment", updateStrategy = FieldStrategy.ALWAYS)
    private String approvalComment;

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getChangeId() { return changeId; }
    public void setChangeId(Long changeId) { this.changeId = changeId; }
    public Integer getApprovalRound() { return approvalRound; }
    public void setApprovalRound(Integer approvalRound) { this.approvalRound = approvalRound; }
    public String getApprovalAction() { return approvalAction; }
    public void setApprovalAction(String approvalAction) { this.approvalAction = approvalAction; }
    public Integer getApprovalLevel() { return approvalLevel; }
    public void setApprovalLevel(Integer approvalLevel) { this.approvalLevel = approvalLevel; }
    public Long getApproverEmployeeId() { return approverEmployeeId; }
    public void setApproverEmployeeId(Long approverEmployeeId) { this.approverEmployeeId = approverEmployeeId; }
    public LocalDateTime getApprovalAt() { return approvalAt; }
    public void setApprovalAt(LocalDateTime approvalAt) { this.approvalAt = approvalAt; }
    public String getApprovalComment() { return approvalComment; }
    public void setApprovalComment(String approvalComment) { this.approvalComment = approvalComment; }
}
