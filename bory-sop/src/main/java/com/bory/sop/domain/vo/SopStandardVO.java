package com.bory.sop.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;

/**
 * SOP 标准列表行（主档 + 分类名 + 当前有效版本摘要；X10 主档状态与版本状态分列展示）。
 */
public class SopStandardVO
{

    /** 主档ID */
    private Long id;

    /** SOP编号 */
    private String sopCode;

    /** 名称 */
    private String sopName;

    /** 分类ID */
    private Long categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 归属部门 */
    private Long ownerDeptId;

    /** 责任人 */
    private Long ownerUserId;

    /** 风险等级 */
    private String riskLevel;

    /** 安全类标记 */
    private Integer safetyFlag;

    /** 关键工序标记 */
    private Integer keyProcessFlag;

    /** 主档状态 ACTIVE/DISABLED/ARCHIVED */
    private String status;

    /** 当前有效版本指针 */
    private Long currentEffectiveVersionId;

    /** 当前有效版本号（展示口径） */
    private String currentVersionNo;

    /** 当前有效版本状态 */
    private String currentVersionStatus;

    /** 在编草稿版本ID（可空） */
    private Long draftVersionId;

    /** 创建时间 */
    private Date gmtCreate;

    /** 创建者 */
    private String createBy;

    /** 更新者（FE-01 列表列补齐：主档审计列透出） */
    private String updateBy;

    /** 更新时间（DATETIME(3)，主档审计列透出） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getSopCode()
    {
        return sopCode;
    }

    public void setSopCode(String sopCode)
    {
        this.sopCode = sopCode;
    }

    public String getSopName()
    {
        return sopName;
    }

    public void setSopName(String sopName)
    {
        this.sopName = sopName;
    }

    public Long getCategoryId()
    {
        return categoryId;
    }

    public void setCategoryId(Long categoryId)
    {
        this.categoryId = categoryId;
    }

    public String getCategoryName()
    {
        return categoryName;
    }

    public void setCategoryName(String categoryName)
    {
        this.categoryName = categoryName;
    }

    public Long getOwnerDeptId()
    {
        return ownerDeptId;
    }

    public void setOwnerDeptId(Long ownerDeptId)
    {
        this.ownerDeptId = ownerDeptId;
    }

    public Long getOwnerUserId()
    {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId)
    {
        this.ownerUserId = ownerUserId;
    }

    public String getRiskLevel()
    {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel)
    {
        this.riskLevel = riskLevel;
    }

    public Integer getSafetyFlag()
    {
        return safetyFlag;
    }

    public void setSafetyFlag(Integer safetyFlag)
    {
        this.safetyFlag = safetyFlag;
    }

    public Integer getKeyProcessFlag()
    {
        return keyProcessFlag;
    }

    public void setKeyProcessFlag(Integer keyProcessFlag)
    {
        this.keyProcessFlag = keyProcessFlag;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Long getCurrentEffectiveVersionId()
    {
        return currentEffectiveVersionId;
    }

    public void setCurrentEffectiveVersionId(Long currentEffectiveVersionId)
    {
        this.currentEffectiveVersionId = currentEffectiveVersionId;
    }

    public String getCurrentVersionNo()
    {
        return currentVersionNo;
    }

    public void setCurrentVersionNo(String currentVersionNo)
    {
        this.currentVersionNo = currentVersionNo;
    }

    public String getCurrentVersionStatus()
    {
        return currentVersionStatus;
    }

    public void setCurrentVersionStatus(String currentVersionStatus)
    {
        this.currentVersionStatus = currentVersionStatus;
    }

    public Long getDraftVersionId()
    {
        return draftVersionId;
    }

    public void setDraftVersionId(Long draftVersionId)
    {
        this.draftVersionId = draftVersionId;
    }

    public Date getGmtCreate()
    {
        return gmtCreate;
    }

    public void setGmtCreate(Date gmtCreate)
    {
        this.gmtCreate = gmtCreate;
    }

    public String getCreateBy()
    {
        return createBy;
    }

    public void setCreateBy(String createBy)
    {
        this.createBy = createBy;
    }

    public String getUpdateBy()
    {
        return updateBy;
    }

    public void setUpdateBy(String updateBy)
    {
        this.updateBy = updateBy;
    }

    public Date getUpdateTime()
    {
        return updateTime;
    }

    public void setUpdateTime(Date updateTime)
    {
        this.updateTime = updateTime;
    }
}
