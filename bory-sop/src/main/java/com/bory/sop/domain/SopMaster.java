package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP主档 sop_master（规格 §3.1.2）：编号、分类、责任人、风险/安全标记、当前有效版本单指针（X10 主档状态与版本状态分离）。
 */
@TableName("sop_master")
public class SopMaster extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** SOP编号，编码中心 SOP_MASTER 生成，创建后不可改 */
    private String sopCode;

    /** SOP名称 */
    private String sopName;

    /** 分类ID（应用校验存在且 ENABLED） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 归属部门ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerDeptId;

    /** 责任人用户ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerUserId;

    /** 风险等级：HIGH/MEDIUM/LOW/NORMAL（字典 sop_risk_level，审核策略解析输入） */
    private String riskLevel;

    /** 安全类指导标记：0否 1是 */
    private Integer safetyFlag;

    /** 关键工序标记：0否 1是 */
    private Integer keyProcessFlag;

    /** 主档状态：ACTIVE/DISABLED/ARCHIVED（字典 sop_master_status；不表达版本状态） */
    private String status;

    /** 当前有效版本唯一指针（展示口径，权威以 sop_version 状态+区间为准） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long currentEffectiveVersionId;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private Integer isDeleted;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    // ---------- 列表过滤参数（非表列，FE-01 标准列表筛选，仅 selectStandardPage 消费） ----------

    /** 当前最新版本（同 sop 最大 version_seq、未删除）的状态过滤 DRAFT…RETIRED（X10：与主档 status 分列） */
    @TableField(exist = false)
    private String versionStatus;

    /** 生效时间区间下界（含）：存在版本的 [effective_time, expire_time) 与 [from, to) 相交（I2 左闭右开） */
    @TableField(exist = false)
    private String effectiveFrom;

    /** 生效时间区间上界（不含） */
    @TableField(exist = false)
    private String effectiveTo;

    public String getVersionStatus()
    {
        return versionStatus;
    }

    public void setVersionStatus(String versionStatus)
    {
        this.versionStatus = versionStatus;
    }

    public String getEffectiveFrom()
    {
        return effectiveFrom;
    }

    public void setEffectiveFrom(String effectiveFrom)
    {
        this.effectiveFrom = effectiveFrom;
    }

    public String getEffectiveTo()
    {
        return effectiveTo;
    }

    public void setEffectiveTo(String effectiveTo)
    {
        this.effectiveTo = effectiveTo;
    }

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
