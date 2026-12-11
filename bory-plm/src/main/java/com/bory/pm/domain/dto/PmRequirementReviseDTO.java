package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 项目需求修订请求：新建同 requirement_no 的下一版本，未传字段沿用旧版本值
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmRequirementReviseDTO
{
    /** 当前版本乐观锁版本号，必填 */
    @NotNull(message = "请求缺少需求的版本号，请刷新页面后重试")
    private Integer version;
    /** 版本变更原因，必填 */
    @NotBlank(message = "版本变更原因不能为空")
    private String changeReason;
    private String requirementType;
    private String requirementName;
    private String requirementDesc;
    private String targetValue;
    private String acceptanceCriteria;
    private String priority;
    private String sourceType;
    private String remark;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getRequirementType() { return requirementType; }
    public void setRequirementType(String requirementType) { this.requirementType = requirementType; }
    public String getRequirementName() { return requirementName; }
    public void setRequirementName(String requirementName) { this.requirementName = requirementName; }
    public String getRequirementDesc() { return requirementDesc; }
    public void setRequirementDesc(String requirementDesc) { this.requirementDesc = requirementDesc; }
    public String getTargetValue() { return targetValue; }
    public void setTargetValue(String targetValue) { this.targetValue = targetValue; }
    public String getAcceptanceCriteria() { return acceptanceCriteria; }
    public void setAcceptanceCriteria(String acceptanceCriteria) { this.acceptanceCriteria = acceptanceCriteria; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
