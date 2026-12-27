package com.bory.sop.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
/**
 * SOP步骤 sop_step（规格 §3.1.4）：版本内操作步骤（参数定义、安全警告、QMS 引用）。
 */
@TableName("sop_step")
public class SopStep extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，应用层 ASSIGN_ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 版本ID（FK→sop_version；不冗余 sop_id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long versionId;

    /** 工步分组，现场分页 */
    private String stepGroup;

    /** 组内顺序，uk(version_id,step_no)；入 canonical 快照 */
    private Integer stepNo;

    /** 步骤名称 */
    private String stepTitle;

    /** 编制侧8值：TEXT/IMAGE/VIDEO/PARAMETER/CHECKLIST/WARNING/CONFIRM/QMS_REFERENCE（字典 sop_step_type） */
    private String stepType;

    /** 文字说明/操作要求（LONGTEXT） */
    private String contentText;

    /** 注意事项/安全警告 */
    private String warningText;

    /** 必读：0否 1是（三属性拆分1） */
    private Integer mustRead;

    /** 需员工确认：0否 1是（拆分2） */
    private Integer confirmRequired;

    /** 需证据：0否 1是（拆分3） */
    private Integer evidenceRequired;

    /** 安全关键：不得配纯READ、不可跳过（G06） */
    private Integer safetyCriticalFlag;

    /** 参数编码（PARAMETER 型必填组） */
    private String paramCode;

    /** 参数名称 */
    private String paramName;

    /** 参数下限（判定闭区间 L<=x<=U） */
    private BigDecimal lowerLimit;

    /** 参数上限（判定闭区间） */
    private BigDecimal upperLimit;

    /** 单位（随版本快照存） */
    private String unit;

    /** 小数精度（录入约束用，判定用原值） */
    private Integer precisionScale;

    /** 允许误差（显式配置） */
    private String tolerance;

    /** QMS 检验计划ID（只引用不复制） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long qmsPlanId;

    /** 引用时点 QMS 计划版本 */
    private String qmsPlanVersion;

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
    public String getStepGroup()
    {
        return stepGroup;
    }

    public void setStepGroup(String stepGroup)
    {
        this.stepGroup = stepGroup;
    }
    public Integer getStepNo()
    {
        return stepNo;
    }

    public void setStepNo(Integer stepNo)
    {
        this.stepNo = stepNo;
    }
    public String getStepTitle()
    {
        return stepTitle;
    }

    public void setStepTitle(String stepTitle)
    {
        this.stepTitle = stepTitle;
    }
    public String getStepType()
    {
        return stepType;
    }

    public void setStepType(String stepType)
    {
        this.stepType = stepType;
    }
    public String getContentText()
    {
        return contentText;
    }

    public void setContentText(String contentText)
    {
        this.contentText = contentText;
    }
    public String getWarningText()
    {
        return warningText;
    }

    public void setWarningText(String warningText)
    {
        this.warningText = warningText;
    }
    public Integer getMustRead()
    {
        return mustRead;
    }

    public void setMustRead(Integer mustRead)
    {
        this.mustRead = mustRead;
    }
    public Integer getConfirmRequired()
    {
        return confirmRequired;
    }

    public void setConfirmRequired(Integer confirmRequired)
    {
        this.confirmRequired = confirmRequired;
    }
    public Integer getEvidenceRequired()
    {
        return evidenceRequired;
    }

    public void setEvidenceRequired(Integer evidenceRequired)
    {
        this.evidenceRequired = evidenceRequired;
    }
    public Integer getSafetyCriticalFlag()
    {
        return safetyCriticalFlag;
    }

    public void setSafetyCriticalFlag(Integer safetyCriticalFlag)
    {
        this.safetyCriticalFlag = safetyCriticalFlag;
    }
    public String getParamCode()
    {
        return paramCode;
    }

    public void setParamCode(String paramCode)
    {
        this.paramCode = paramCode;
    }
    public String getParamName()
    {
        return paramName;
    }

    public void setParamName(String paramName)
    {
        this.paramName = paramName;
    }
    public BigDecimal getLowerLimit()
    {
        return lowerLimit;
    }

    public void setLowerLimit(BigDecimal lowerLimit)
    {
        this.lowerLimit = lowerLimit;
    }
    public BigDecimal getUpperLimit()
    {
        return upperLimit;
    }

    public void setUpperLimit(BigDecimal upperLimit)
    {
        this.upperLimit = upperLimit;
    }
    public String getUnit()
    {
        return unit;
    }

    public void setUnit(String unit)
    {
        this.unit = unit;
    }
    public Integer getPrecisionScale()
    {
        return precisionScale;
    }

    public void setPrecisionScale(Integer precisionScale)
    {
        this.precisionScale = precisionScale;
    }
    public String getTolerance()
    {
        return tolerance;
    }

    public void setTolerance(String tolerance)
    {
        this.tolerance = tolerance;
    }
    public Long getQmsPlanId()
    {
        return qmsPlanId;
    }

    public void setQmsPlanId(Long qmsPlanId)
    {
        this.qmsPlanId = qmsPlanId;
    }
    public String getQmsPlanVersion()
    {
        return qmsPlanVersion;
    }

    public void setQmsPlanVersion(String qmsPlanVersion)
    {
        this.qmsPlanVersion = qmsPlanVersion;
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
