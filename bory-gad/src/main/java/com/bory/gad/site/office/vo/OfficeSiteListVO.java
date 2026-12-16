package com.bory.gad.site.office.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 办公场所列表行。
 *
 * <p>JSON 字段保持已交付前端能读的形状：officeLocationCode / officeLocationName / purposeCode，
 * ID 全部序列化为 String，雪花 ID 不进 JS number。
 *
 * <p>数据库列是 site_code / site_name，映射在应用服务里做，不把 DDL 列名泄漏到接口。
 */
public class OfficeSiteListVO {

    private String id;

    private String officeLocationCode;

    private String officeLocationName;

    private String companyId;

    private String companyName;

    private String locationId;

    private String locationName;

    private String purposeCode;

    private String purposeName;

    private String status;

    /** HRM 员工 ID，字符串传输。 */
    private String contactEmployeeId;

    private String contactPhone;

    private String description;

    private String siteType;

    private String addressDetail;

    private String effectiveDate;

    private String remark;

    private String createdAt;

    private String updatedAt;

    /** 后端裁决的可用动作：EDIT / ACTIVATE / SUSPEND / CLOSE */
    private List<String> availableActions = new ArrayList<String>();

    public OfficeSiteListVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getOfficeLocationCode() {
        return officeLocationCode;
    }

    public void setOfficeLocationCode(String officeLocationCode) {
        this.officeLocationCode = officeLocationCode;
    }

    public String getOfficeLocationName() {
        return officeLocationName;
    }

    public void setOfficeLocationName(String officeLocationName) {
        this.officeLocationName = officeLocationName;
    }

    public String getCompanyId() {
        return companyId;
    }

    public void setCompanyId(String companyId) {
        this.companyId = companyId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getLocationId() {
        return locationId;
    }

    public void setLocationId(String locationId) {
        this.locationId = locationId;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public String getPurposeCode() {
        return purposeCode;
    }

    public void setPurposeCode(String purposeCode) {
        this.purposeCode = purposeCode;
    }

    public String getPurposeName() {
        return purposeName;
    }

    public void setPurposeName(String purposeName) {
        this.purposeName = purposeName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getContactEmployeeId() {
        return contactEmployeeId;
    }

    public void setContactEmployeeId(String contactEmployeeId) {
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

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }

    public List<String> getAvailableActions() {
        return availableActions;
    }

    public void setAvailableActions(List<String> availableActions) {
        this.availableActions = availableActions == null ? new ArrayList<String>() : availableActions;
    }
}
