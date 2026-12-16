package com.bory.gad.visitor.dto;

/** 访客档案编辑入参（低敏字段）。 */
public class VisitorProfileUpdateRequest {

    private Long companyId;

    private Integer version;

    private String visitorName;

    private String unitName;

    private String visitorCategory;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public String getVisitorCategory() { return visitorCategory; }
    public void setVisitorCategory(String visitorCategory) { this.visitorCategory = visitorCategory; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
