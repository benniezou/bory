package com.bory.gad.visitor.dto;

/** 访客单位联系人新增/修改入参（update 时需带 version）。 */
public class VisitorContactRequest {

    private Long companyId;

    private Integer version;

    private String organizationName;

    private String contactName;

    /** 明文手机号；update 时空值或掩码视为不修改 */
    private String contactMobile;

    private String contactEmail;

    private String relationshipDesc;

    private Boolean isPrimary;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactMobile() { return contactMobile; }
    public void setContactMobile(String contactMobile) { this.contactMobile = contactMobile; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public String getRelationshipDesc() { return relationshipDesc; }
    public void setRelationshipDesc(String relationshipDesc) { this.relationshipDesc = relationshipDesc; }
    public Boolean getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Boolean isPrimary) { this.isPrimary = isPrimary; }
}
