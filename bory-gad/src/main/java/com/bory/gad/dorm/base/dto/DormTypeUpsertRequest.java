package com.bory.gad.dorm.base.dto;

/** 宿舍类型新增/修改请求（编码由用户录入，公司内唯一）。 */
public class DormTypeUpsertRequest {

    private Long id;

    private Long companyId;

    private String typeCode;

    private String typeName;

    private String typeDescription;

    private String genderPolicy;

    private Integer defaultCapacity;

    private String applicableEmployeeType;

    private Integer sortOrder;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getTypeCode() { return typeCode; }
    public void setTypeCode(String typeCode) { this.typeCode = typeCode; }
    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }
    public String getTypeDescription() { return typeDescription; }
    public void setTypeDescription(String typeDescription) { this.typeDescription = typeDescription; }
    public String getGenderPolicy() { return genderPolicy; }
    public void setGenderPolicy(String genderPolicy) { this.genderPolicy = genderPolicy; }
    public Integer getDefaultCapacity() { return defaultCapacity; }
    public void setDefaultCapacity(Integer defaultCapacity) { this.defaultCapacity = defaultCapacity; }
    public String getApplicableEmployeeType() { return applicableEmployeeType; }
    public void setApplicableEmployeeType(String applicableEmployeeType) { this.applicableEmployeeType = applicableEmployeeType; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
