package com.bory.crm.quote.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * 销售报价审批记录表 crm_quote_approval
 */
@TableName("crm_quote_approval")
public class CrmQuoteApproval extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("quote_id")
    private Long quoteId;

    @TableField("quote_version_id")
    private Long quoteVersionId;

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

    public Long getQuoteId()
    {
        return quoteId;
    }

    public void setQuoteId(Long quoteId)
    {
        this.quoteId = quoteId;
    }

    public Long getQuoteVersionId()
    {
        return quoteVersionId;
    }

    public void setQuoteVersionId(Long quoteVersionId)
    {
        this.quoteVersionId = quoteVersionId;
    }

    public Integer getApprovalRound()
    {
        return approvalRound;
    }

    public void setApprovalRound(Integer approvalRound)
    {
        this.approvalRound = approvalRound;
    }

    public String getApprovalAction()
    {
        return approvalAction;
    }

    public void setApprovalAction(String approvalAction)
    {
        this.approvalAction = approvalAction;
    }

    public Integer getApprovalLevel()
    {
        return approvalLevel;
    }

    public void setApprovalLevel(Integer approvalLevel)
    {
        this.approvalLevel = approvalLevel;
    }

    public Long getApproverEmployeeId()
    {
        return approverEmployeeId;
    }

    public void setApproverEmployeeId(Long approverEmployeeId)
    {
        this.approverEmployeeId = approverEmployeeId;
    }

    public LocalDateTime getApprovalAt()
    {
        return approvalAt;
    }

    public void setApprovalAt(LocalDateTime approvalAt)
    {
        this.approvalAt = approvalAt;
    }

    public String getApprovalComment()
    {
        return approvalComment;
    }

    public void setApprovalComment(String approvalComment)
    {
        this.approvalComment = approvalComment;
    }
}
