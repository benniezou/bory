package com.bory.gad.affair.catalog.vo;

/** 行政服务项目办理要求视图。 */
public class ServiceItemRequirementVO {

    private String id;

    private String serviceItemId;

    private String requirementType;

    private String requirementName;

    private String requirementDesc;

    private Integer isRequired;

    private Integer sortOrder;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getServiceItemId() { return serviceItemId; }
    public void setServiceItemId(String serviceItemId) { this.serviceItemId = serviceItemId; }
    public String getRequirementType() { return requirementType; }
    public void setRequirementType(String requirementType) { this.requirementType = requirementType; }
    public String getRequirementName() { return requirementName; }
    public void setRequirementName(String requirementName) { this.requirementName = requirementName; }
    public String getRequirementDesc() { return requirementDesc; }
    public void setRequirementDesc(String requirementDesc) { this.requirementDesc = requirementDesc; }
    public Integer getIsRequired() { return isRequired; }
    public void setIsRequired(Integer isRequired) { this.isRequired = isRequired; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
