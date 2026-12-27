package com.bory.common.esop.port;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * SOP 步骤只读视图（ESOP 执行冻结步骤/完成率分母/参数终判所需字段，口径对齐 sop_step）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class SopStepView implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** sop_step.id（ESOP execution_step.sop_step_id 引用） */
    private Long stepId;
    private String stepGroup;
    private Integer stepNo;
    private String stepTitle;
    /** 编制侧 8 值：TEXT/IMAGE/VIDEO/PARAMETER/CHECKLIST/WARNING/CONFIRM/QMS_REFERENCE */
    private String stepType;
    private String contentText;
    private String warningText;
    private Integer mustRead;
    private Integer confirmRequired;
    private Integer evidenceRequired;
    /** 安全关键：不可跳过、未解除阻断 CanFinish */
    private Integer safetyCriticalFlag;
    private String paramCode;
    private String paramName;
    private BigDecimal lowerLimit;
    private BigDecimal upperLimit;
    private String unit;

    public Long getStepId() { return stepId; }
    public void setStepId(Long stepId) { this.stepId = stepId; }

    public String getStepGroup() { return stepGroup; }
    public void setStepGroup(String stepGroup) { this.stepGroup = stepGroup; }

    public Integer getStepNo() { return stepNo; }
    public void setStepNo(Integer stepNo) { this.stepNo = stepNo; }

    public String getStepTitle() { return stepTitle; }
    public void setStepTitle(String stepTitle) { this.stepTitle = stepTitle; }

    public String getStepType() { return stepType; }
    public void setStepType(String stepType) { this.stepType = stepType; }

    public String getContentText() { return contentText; }
    public void setContentText(String contentText) { this.contentText = contentText; }

    public String getWarningText() { return warningText; }
    public void setWarningText(String warningText) { this.warningText = warningText; }

    public Integer getMustRead() { return mustRead; }
    public void setMustRead(Integer mustRead) { this.mustRead = mustRead; }

    public Integer getConfirmRequired() { return confirmRequired; }
    public void setConfirmRequired(Integer confirmRequired) { this.confirmRequired = confirmRequired; }

    public Integer getEvidenceRequired() { return evidenceRequired; }
    public void setEvidenceRequired(Integer evidenceRequired) { this.evidenceRequired = evidenceRequired; }

    public Integer getSafetyCriticalFlag() { return safetyCriticalFlag; }
    public void setSafetyCriticalFlag(Integer safetyCriticalFlag) { this.safetyCriticalFlag = safetyCriticalFlag; }

    public String getParamCode() { return paramCode; }
    public void setParamCode(String paramCode) { this.paramCode = paramCode; }

    public String getParamName() { return paramName; }
    public void setParamName(String paramName) { this.paramName = paramName; }

    public BigDecimal getLowerLimit() { return lowerLimit; }
    public void setLowerLimit(BigDecimal lowerLimit) { this.lowerLimit = lowerLimit; }

    public BigDecimal getUpperLimit() { return upperLimit; }
    public void setUpperLimit(BigDecimal upperLimit) { this.upperLimit = upperLimit; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
}
