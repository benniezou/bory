package com.bory.mes.production.domain.dto;

import java.io.Serializable;

/**
 * ESOP 异常登记/处理载荷（§3.2.9 两层结构：登记必填采集字段；处理动作用 action 区分）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class EsopIssueDTO implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 登记：异常类型四值 CONTENT_ERROR/NOT_MATCH_REALITY/MISSING_STEP/UNCLEAR */
    private String issueType;
    private Long sopId;
    private Long sopVersionId;
    private Long reportId;
    private Integer operationSeq;
    private Long executionStepId;
    /** L1/L2（一期只支持步骤/作业级） */
    private String blockingLevel;
    private String issueDesc;
    /** 处理动作公共字段 */
    private Long issueId;
    private Long handlerUserId;
    private String reassignReason;
    private String rootCause;
    private String actionTaken;
    private String reviewComment;
    /** 关闭硬前置：修复后的 SOP 版本 */
    private Long fixedVersionId;
    /** 关闭决策变体（FE-T 矩阵 U02）：FIXED 缺省有效关闭 / REJECTED 无效关闭（免版本，须理由） */
    private String closeDecision;
    /** 无效关闭理由（closeDecision=REJECTED 必填，落 remark 留痕） */
    private String closeReason;
    private String reopenReason;

    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }
    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }
    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public Integer getOperationSeq() { return operationSeq; }
    public void setOperationSeq(Integer operationSeq) { this.operationSeq = operationSeq; }
    public Long getExecutionStepId() { return executionStepId; }
    public void setExecutionStepId(Long executionStepId) { this.executionStepId = executionStepId; }
    public String getBlockingLevel() { return blockingLevel; }
    public void setBlockingLevel(String blockingLevel) { this.blockingLevel = blockingLevel; }
    public String getIssueDesc() { return issueDesc; }
    public void setIssueDesc(String issueDesc) { this.issueDesc = issueDesc; }
    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }
    public Long getHandlerUserId() { return handlerUserId; }
    public void setHandlerUserId(Long handlerUserId) { this.handlerUserId = handlerUserId; }
    public String getReassignReason() { return reassignReason; }
    public void setReassignReason(String reassignReason) { this.reassignReason = reassignReason; }
    public String getRootCause() { return rootCause; }
    public void setRootCause(String rootCause) { this.rootCause = rootCause; }
    public String getActionTaken() { return actionTaken; }
    public void setActionTaken(String actionTaken) { this.actionTaken = actionTaken; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public Long getFixedVersionId() { return fixedVersionId; }
    public void setFixedVersionId(Long fixedVersionId) { this.fixedVersionId = fixedVersionId; }
    public String getCloseDecision() { return closeDecision; }
    public void setCloseDecision(String closeDecision) { this.closeDecision = closeDecision; }
    public String getCloseReason() { return closeReason; }
    public void setCloseReason(String closeReason) { this.closeReason = closeReason; }
    public String getReopenReason() { return reopenReason; }
    public void setReopenReason(String reopenReason) { this.reopenReason = reopenReason; }
}
