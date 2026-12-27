package com.bory.mes.production.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * ESOP SOP 文件缺陷单（mes_esop_issue，规格 §3.2.8）——专表语义保持不变（U01/C23）。
 * <p>
 * 两层结构（FE-G47/D25）：本表只登记 SOP 文件缺陷四类型（CONTENT_ERROR/NOT_MATCH_REALITY/
 * MISSING_STEP/UNCLEAR）与阻断控制；设备/模具/质量/安全等跨域异常存引用不复制处置内容。
 * 主状态四态 OPEN/ACKED/FIXING/CLOSED + sub_status 九态细化（U02/D26）；
 * 严重程度不得推导处理权限/阻断范围（U08）；CLOSED 硬前置 fixed_version_id 非空（U03）；
 * 处理人≠复核人（FE-T48）；重开独立操作 reopen_count+1 不修改原历史。
 * 同源幂等：uk(execution_step_id, issue_type, open_flag 生成列)（FE-G51/D28），
 * 手动上报（execution_step_id 为空）退化为应用层判重。open_flag 为生成列，实体不映射。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@TableName("mes_esop_issue")
public class MesEsopIssue extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 缺陷单号（编码中心 ESOP_ISSUE） */
    private String issueNo;

    /** CONTENT_ERROR/NOT_MATCH_REALITY/MISSING_STEP/UNCLEAR */
    private String issueType;

    /** OPEN/ACKED/FIXING/CLOSED */
    private String issueStatus;

    /** 九态细化子状态（字典 mes_esop_issue_sub_status） */
    private String subStatus;

    /** HIGH/MEDIUM/LOW（不得推导权限 U08） */
    private String severity;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sopVersionId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reportId;
    private Integer operationSeq;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long executionStepId;

    /** L1/L2（一期无 L3/L4 载体 D27） */
    private String blockingLevel;

    private String issueDesc;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reporterId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long handlerUserId;
    private String reassignReason;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reassignBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reassignTime;

    private String rootCause;
    private String actionTaken;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long handledBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handledTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reviewerId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewTime;
    private String reviewComment;

    /** CLOSED 硬前置：整改后发布的新版本 id（U03，应用层强制） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fixedVersionId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long closedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime closedTime;

    private Integer reopenCount;

    /**
     * SOP 责任人（U04 默认处理人来源，非本表列）：详情经
     * {@code SopContentQueryPort.findMaster(sopId).ownerUserId} 跨域只读回填（FE-G55/HandlerSelect 载体）；
     * 端口缺席或 sopId 为空时为 null。
     */
    @TableField(exist = false)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerUserId;

    @Version
    @TableField("version")
    private Integer version;

    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getIssueNo() { return issueNo; }
    public void setIssueNo(String issueNo) { this.issueNo = issueNo; }

    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }

    public String getIssueStatus() { return issueStatus; }
    public void setIssueStatus(String issueStatus) { this.issueStatus = issueStatus; }

    public String getSubStatus() { return subStatus; }
    public void setSubStatus(String subStatus) { this.subStatus = subStatus; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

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

    public Long getReporterId() { return reporterId; }
    public void setReporterId(Long reporterId) { this.reporterId = reporterId; }

    public Long getHandlerUserId() { return handlerUserId; }
    public void setHandlerUserId(Long handlerUserId) { this.handlerUserId = handlerUserId; }

    public String getReassignReason() { return reassignReason; }
    public void setReassignReason(String reassignReason) { this.reassignReason = reassignReason; }

    public Long getReassignBy() { return reassignBy; }
    public void setReassignBy(Long reassignBy) { this.reassignBy = reassignBy; }

    public LocalDateTime getReassignTime() { return reassignTime; }
    public void setReassignTime(LocalDateTime reassignTime) { this.reassignTime = reassignTime; }

    public String getRootCause() { return rootCause; }
    public void setRootCause(String rootCause) { this.rootCause = rootCause; }

    public String getActionTaken() { return actionTaken; }
    public void setActionTaken(String actionTaken) { this.actionTaken = actionTaken; }

    public Long getHandledBy() { return handledBy; }
    public void setHandledBy(Long handledBy) { this.handledBy = handledBy; }

    public LocalDateTime getHandledTime() { return handledTime; }
    public void setHandledTime(LocalDateTime handledTime) { this.handledTime = handledTime; }

    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }

    public LocalDateTime getReviewTime() { return reviewTime; }
    public void setReviewTime(LocalDateTime reviewTime) { this.reviewTime = reviewTime; }

    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }

    public Long getFixedVersionId() { return fixedVersionId; }
    public void setFixedVersionId(Long fixedVersionId) { this.fixedVersionId = fixedVersionId; }

    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }

    public LocalDateTime getClosedTime() { return closedTime; }
    public void setClosedTime(LocalDateTime closedTime) { this.closedTime = closedTime; }

    public Integer getReopenCount() { return reopenCount; }
    public void setReopenCount(Integer reopenCount) { this.reopenCount = reopenCount; }

    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
