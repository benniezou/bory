package com.bory.gad.site.office.dto;

/**
 * 新建办公场所档案请求。
 *
 * <p>字段名保持前端可读口径（officeLocationName / purposeCode），
 * 数据库列 site_name / purpose_code 在应用服务里映射。
 *
 * <p><b>没有 managerName</b>：DDL 只有 contact_employee_id。
 * 负责人姓名必须由 HRM 公开接口按员工 ID 解析，不能把自由文本姓名写进档案。
 */
public class OfficeSiteCreateRequest {

    private Long companyId;

    private Long locationId;

    private String purposeCode;

    private String officeLocationName;

    private Long contactEmployeeId;

    private String contactPhone;

    private String description;

    private String siteType;

    private String addressDetail;

    /** ISO-8601 日期字符串，例如 2026-12-16；空串按 null 处理 */
    private String effectiveDate;

    private String remark;

    public OfficeSiteCreateRequest() {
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
}
