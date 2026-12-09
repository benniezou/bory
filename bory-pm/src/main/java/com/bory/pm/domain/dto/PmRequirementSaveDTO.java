package com.bory.pm.domain.dto;

/**
 * 项目需求新增/编辑请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmRequirementSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    /** 需求类型 erp_pm_requirement_type，空则取字典默认 FUNCTIONAL */
    private String requirementType;
    private String requirementName;
    private String requirementDesc;
    private String targetValue;
    private String acceptanceCriteria;
    /** 优先级 erp_pm_priority，空则取字典默认 NORMAL */
    private String priority;
    /** 需求来源 erp_pm_requirement_source */
    private String sourceType;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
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
