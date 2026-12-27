package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP审核记录 sop_review（规格 §3.1.6）：全程追加，轮次×阶段×顺序×人×结论×哈希×策略快照。
 */
@TableName("sop_review")
public class SopReview extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 版本ID（FK→sop_version） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long versionId;

    /** 轮次（驳回重提+1） */
    private Integer reviewRound;

    /** 阶段 stage_code（值域由策略配置，G3-1） */
    private String reviewStage;

    /** 阶段内顺序 */
    private Integer reviewOrder;

    /** 审核人（≠提交人，同人不同阶段也不行） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reviewerId;

    /** 审核时角色快照 */
    private String reviewerRole;

    /** 审核结论：APPROVED/REJECTED/RETURNED（结论非版本状态） */
    private String reviewResult;

    /** 意见留档（驳回/退回必填） */
    private String reviewComment;

    /** 审核时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date reviewTime;

    /** 本次审核依据快照→sop_content_snapshot */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long snapshotId;

    /** 被审内容与提交快照一致性断言；不一致→结论失效 */
    private String reviewSnapshotHash;

    /** 本次解析出的策略ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long policyId;

    /** 策略快照JSON串（LONGTEXT；提交时必填，事后改策略不影响在审文件） */
    private String policySnapshot;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private Integer isDeleted;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getVersionId()
    {
        return versionId;
    }

    public void setVersionId(Long versionId)
    {
        this.versionId = versionId;
    }
    public Integer getReviewRound()
    {
        return reviewRound;
    }

    public void setReviewRound(Integer reviewRound)
    {
        this.reviewRound = reviewRound;
    }
    public String getReviewStage()
    {
        return reviewStage;
    }

    public void setReviewStage(String reviewStage)
    {
        this.reviewStage = reviewStage;
    }
    public Integer getReviewOrder()
    {
        return reviewOrder;
    }

    public void setReviewOrder(Integer reviewOrder)
    {
        this.reviewOrder = reviewOrder;
    }
    public Long getReviewerId()
    {
        return reviewerId;
    }

    public void setReviewerId(Long reviewerId)
    {
        this.reviewerId = reviewerId;
    }
    public String getReviewerRole()
    {
        return reviewerRole;
    }

    public void setReviewerRole(String reviewerRole)
    {
        this.reviewerRole = reviewerRole;
    }
    public String getReviewResult()
    {
        return reviewResult;
    }

    public void setReviewResult(String reviewResult)
    {
        this.reviewResult = reviewResult;
    }
    public String getReviewComment()
    {
        return reviewComment;
    }

    public void setReviewComment(String reviewComment)
    {
        this.reviewComment = reviewComment;
    }
    public Date getReviewTime()
    {
        return reviewTime;
    }

    public void setReviewTime(Date reviewTime)
    {
        this.reviewTime = reviewTime;
    }
    public Long getSnapshotId()
    {
        return snapshotId;
    }

    public void setSnapshotId(Long snapshotId)
    {
        this.snapshotId = snapshotId;
    }
    public String getReviewSnapshotHash()
    {
        return reviewSnapshotHash;
    }

    public void setReviewSnapshotHash(String reviewSnapshotHash)
    {
        this.reviewSnapshotHash = reviewSnapshotHash;
    }
    public Long getPolicyId()
    {
        return policyId;
    }

    public void setPolicyId(Long policyId)
    {
        this.policyId = policyId;
    }
    public String getPolicySnapshot()
    {
        return policySnapshot;
    }

    public void setPolicySnapshot(String policySnapshot)
    {
        this.policySnapshot = policySnapshot;
    }
    public Integer getIsDeleted()
    {
        return isDeleted;
    }

    public void setIsDeleted(Integer isDeleted)
    {
        this.isDeleted = isDeleted;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
