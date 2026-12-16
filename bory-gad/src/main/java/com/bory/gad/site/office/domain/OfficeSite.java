package com.bory.gad.site.office.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 办公场所档案 gad_office_site。
 *
 * <p>DDL 取自 GAD-01 第 02 批定稿（GAD-DDL-全集 V1.2 / GAD-ALL-DDL V1.0）。
 *
 * <p><b>刻意不继承 StdEntity</b>：本表列名是 created_by / created_at / updated_by / updated_at，
 * 且没有 del_flag。继承会拼出 create_by / create_time / update_time / del_flag 等不存在的列，
 * 每次 select 都报 Unknown column。
 *
 * <p><b>没有 manager_name</b>：DDL 只有 contact_employee_id（HRM 员工 ID）。
 * 负责人姓名只能通过 HRM 公开接口解析，不能把姓名塞进这张表，否则就是同一事实两份真相。
 */
@TableName("gad_office_site")
public class OfficeSite implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("location_id")
    private Long locationId;

    /** 档案编号。设计文档不要求业务编号，但 DDL 是 NOT NULL + 全局唯一，服务层用 OS+雪花ID 兜底。 */
    @TableField("site_code")
    private String siteCode;

    @TableField("site_name")
    private String siteName;

    @TableField("purpose_code")
    private String purposeCode;

    @TableField("site_type")
    private String siteType;

    @TableField("address_detail")
    private String addressDetail;

    /** 场所联系人，hr_employee.id。不是 manager_name。 */
    @TableField("contact_employee_id")
    private Long contactEmployeeId;

    @TableField("contact_phone")
    private String contactPhone;

    @TableField("description")
    private String description;

    /** DRAFT / ACTIVE / SUSPENDED / CLOSED */
    @TableField("status")
    private String status;

    @TableField("effective_date")
    private LocalDate effectiveDate;

    @TableField("suspended_at")
    private LocalDateTime suspendedAt;

    @TableField("closed_at")
    private LocalDateTime closedAt;

    /** 暂停/关闭原因共用一列，按当前状态解释。 */
    @TableField("status_reason")
    private String statusReason;

    @TableField("version_no")
    private Integer versionNo;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public String getSiteCode() {
        return siteCode;
    }

    public void setSiteCode(String siteCode) {
        this.siteCode = siteCode;
    }

    public String getSiteName() {
        return siteName;
    }

    public void setSiteName(String siteName) {
        this.siteName = siteName;
    }

    public String getPurposeCode() {
        return purposeCode;
    }

    public void setPurposeCode(String purposeCode) {
        this.purposeCode = purposeCode;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public void setEffectiveDate(LocalDate effectiveDate) {
        this.effectiveDate = effectiveDate;
    }

    public LocalDateTime getSuspendedAt() {
        return suspendedAt;
    }

    public void setSuspendedAt(LocalDateTime suspendedAt) {
        this.suspendedAt = suspendedAt;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public void setStatusReason(String statusReason) {
        this.statusReason = statusReason;
    }

    public Integer getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo) {
        this.versionNo = versionNo;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(Long updatedBy) {
        this.updatedBy = updatedBy;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
