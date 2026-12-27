package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP审核策略阶段 sop_review_policy_stage（规格 §3.1.8）。
 */
@TableName("sop_review_policy_stage")
public class SopReviewPolicyStage extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 策略ID（FK→sop_review_policy） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long policyId;

    /** 阶段序号，uk(policy_id,stage_no)，按序推进 */
    private Integer stageNo;

    /** 阶段编码：CONTENT/SAFETY/DEPT/QA…（字典放宽） */
    private String stageCode;

    /** 阶段显示名 */
    private String stageName;

    /** 审核角色兜底 */
    private String reviewerRole;

    /** 指定审核人；可空=角色兜底 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reviewerUserId;

    /** 全票通过：0否 1是 */
    private Integer mustAllPass;

    /** 允许无人跳过：0否 1是（跳过也记录留痕） */
    private Integer allowSkip;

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

    public Long getPolicyId()
    {
        return policyId;
    }

    public void setPolicyId(Long policyId)
    {
        this.policyId = policyId;
    }
    public Integer getStageNo()
    {
        return stageNo;
    }

    public void setStageNo(Integer stageNo)
    {
        this.stageNo = stageNo;
    }
    public String getStageCode()
    {
        return stageCode;
    }

    public void setStageCode(String stageCode)
    {
        this.stageCode = stageCode;
    }
    public String getStageName()
    {
        return stageName;
    }

    public void setStageName(String stageName)
    {
        this.stageName = stageName;
    }
    public String getReviewerRole()
    {
        return reviewerRole;
    }

    public void setReviewerRole(String reviewerRole)
    {
        this.reviewerRole = reviewerRole;
    }
    public Long getReviewerUserId()
    {
        return reviewerUserId;
    }

    public void setReviewerUserId(Long reviewerUserId)
    {
        this.reviewerUserId = reviewerUserId;
    }
    public Integer getMustAllPass()
    {
        return mustAllPass;
    }

    public void setMustAllPass(Integer mustAllPass)
    {
        this.mustAllPass = mustAllPass;
    }
    public Integer getAllowSkip()
    {
        return allowSkip;
    }

    public void setAllowSkip(Integer allowSkip)
    {
        this.allowSkip = allowSkip;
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
