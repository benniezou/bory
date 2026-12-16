package com.bory.gad.site.office.dto;

/**
 * 修改办公场所档案请求。
 *
 * <p>地点与用途在编辑中不允许变更：它们是 uk_gad_office_site_company_location_purpose
 * 的组成部分，改了就是另一条档案关联。服务层显式拒绝，不用「静默忽略」。
 */
public class OfficeSiteUpdateRequest {

    private Long companyId;

    private Long locationId;

    private String purposeCode;

    private String officeLocationName;

    private Long contactEmployeeId;

    private String contactPhone;

    private String description;

    private String siteType;

    private String addressDetail;

    private String effectiveDate;

    private String remark;

    /** 必填，乐观锁版本号 */
    private Integer version;

    public OfficeSiteUpdateRequest() {
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getLocationId() {
        return locationId;
    }

    public void setLocationId(Long locationId) {
        this.locationId = locationId;
    }

    public String getPurposeCode() {
        return purposeCode;
    }

    public void setPurposeCode(String purposeCode) {
        this.purposeCode = purposeCode;
    }

    public String getOfficeLocationName() {
        return officeLocationName;
    }

    public void setOfficeLocationName(String officeLocationName) {
        this.officeLocationName = officeLocationName;
    }

    public Long getContactEmployeeId() {
        return contactEmployeeId;
    }

    public void setContactEmployeeId(Long contactEmployeeId) {
        this.contactEmployeeId = contactEmployeeId;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSiteType() {
        return siteType;
    }

    public void setSiteType(String siteType) {
        this.siteType = siteType;
    }

    public String getAddressDetail() {
        return addressDetail;
    }

    public void setAddressDetail(String addressDetail) {
        this.addressDetail = addressDetail;
    }

    public String getEffectiveDate() {
        return effectiveDate;
    }

    public void setEffectiveDate(String effectiveDate) {
        this.effectiveDate = effectiveDate;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
