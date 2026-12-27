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
 * SOP审核策略 sop_review_policy（规格 §3.1.7）：分类×风险→阶段序列；必须存在 DEFAULT 兜底（G3）。
 */
@TableName("sop_review_policy")
public class SopReviewPolicy extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 策略编码，uk；保留字 DEFAULT 为兜底 */
    private String policyCode;

    /** 策略名称 */
    private String policyName;

    /** 分类ID；空=分类通配 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 风险等级；空=风险通配 */
    private String riskLevel;

    /** 阶段数（与 stage 子表行数一致性应用校验） */
    private Integer stageCount;

    /** 状态：ENABLED/DISABLED（字典 sop_policy_status） */
    private String status;

    /** 策略生效时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date effectiveTime;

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

    public String getPolicyCode()
    {
        return policyCode;
    }

    public void setPolicyCode(String policyCode)
    {
        this.policyCode = policyCode;
    }
    public String getPolicyName()
    {
        return policyName;
    }

    public void setPolicyName(String policyName)
    {
        this.policyName = policyName;
    }
    public Long getCategoryId()
    {
        return categoryId;
    }

    public void setCategoryId(Long categoryId)
    {
        this.categoryId = categoryId;
    }
    public String getRiskLevel()
    {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel)
    {
        this.riskLevel = riskLevel;
    }
    public Integer getStageCount()
    {
        return stageCount;
    }

    public void setStageCount(Integer stageCount)
    {
        this.stageCount = stageCount;
    }
    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }
    public Date getEffectiveTime()
    {
        return effectiveTime;
    }

    public void setEffectiveTime(Date effectiveTime)
    {
        this.effectiveTime = effectiveTime;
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
