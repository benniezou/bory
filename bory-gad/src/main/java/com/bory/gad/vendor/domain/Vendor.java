package com.bory.gad.vendor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政服务商档案 gad_service_provider。
 *
 * <p>DDL 取自 GAD-SP-DDL-V1.0（GAD-FE-04.4.8.1），列名以该文件 §2 为准。
 *
 * <p><b>刻意不继承 StdEntity</b>：本表审计列是 created_by / created_at /
 * updated_by / updated_at，而 StdEntity 拼的是 create_by / create_time /
 * update_by / update_time。继承会让每次查询都报 Unknown column。与 gad_office_site
 * 的处理方式一致（同批新表同口径），逻辑删除仍用 del_flag + @TableLogic 对齐 0/2 口径。
 *
 * <p><b>不映射 active_supplier_guard</b>：它是 STORED 生成列，
 * 由 MySQL 依据 status + del_flag 自动维护。一旦映射进实体，
 * 插入/更新 SQL 会带上它 → ERROR 3105（生成列不可显式赋值）。
 *
 * <p><b>没有 version 字段对外暴露</b>：数据库列是 version_no，
 * 前端 DTO/VO 仍叫 version，转换在 VO 装配处完成，避免前端跟着改字段名。
 */
@TableName("gad_service_provider")
public class Vendor implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 行政服务商编号。由统一编码服务生成，不允许前端传入（防伪造）。 */
    @TableField("provider_no")
    private String providerNo;

    @TableField("company_id")
    private Long companyId;

    /** 供应商模块的供应商 ID。第三方主数据，GAD 只存引用 + 快照。 */
    @TableField("supplier_id")
    private Long supplierId;

    @TableField("supplier_code_snapshot")
    private String supplierCodeSnapshot;

    @TableField("supplier_name_snapshot")
    private String supplierNameSnapshot;

    /** 税号属敏感字段：写入时不脱敏（否则无法与供应商模块对账），读取时按字段权限处理。 */
    @TableField("supplier_tax_no_snapshot")
    private String supplierTaxNoSnapshot;

    @TableField("supplier_contact_id")
    private Long supplierContactId;

    @TableField("supplier_contact_name_snapshot")
    private String supplierContactNameSnapshot;

    @TableField("supplier_contact_mobile_snapshot")
    private String supplierContactMobileSnapshot;

    @TableField("provider_name")
    private String providerName;

    @TableField("category_id")
    private Long categoryId;

    @TableField("category_code_snapshot")
    private String categoryCodeSnapshot;

    @TableField("category_name_snapshot")
    private String categoryNameSnapshot;

    @TableField("service_phone")
    private String servicePhone;

    @TableField("contact_email")
    private String contactEmail;

    @TableField("service_scope_description")
    private String serviceScopeDescription;

    @TableField("description")
    private String description;

    /** DRAFT / ACTIVE / SUSPENDED / CLOSED，只允许动作接口改写。 */
    @TableField("status")
    private String status;

    @TableField("status_reason")
    private String statusReason;

    @TableField("status_changed_at")
    private LocalDateTime statusChangedAt;

    /** 乐观锁列名是 version_no，不是 version。 */
    @TableField("version_no")
    private Integer versionNo;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    /** 0 存在 / 2 删除，与 @TableLogic 的 value/delval 对应，不要改成 0/1。 */
    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Vendor() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getProviderNo() {
        return providerNo;
    }

    public void setProviderNo(String providerNo) {
        this.providerNo = providerNo;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Long supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierCodeSnapshot() {
        return supplierCodeSnapshot;
    }

    public void setSupplierCodeSnapshot(String supplierCodeSnapshot) {
        this.supplierCodeSnapshot = supplierCodeSnapshot;
    }

    public String getSupplierNameSnapshot() {
        return supplierNameSnapshot;
    }

    public void setSupplierNameSnapshot(String supplierNameSnapshot) {
        this.supplierNameSnapshot = supplierNameSnapshot;
    }

    public String getSupplierTaxNoSnapshot() {
        return supplierTaxNoSnapshot;
    }

    public void setSupplierTaxNoSnapshot(String supplierTaxNoSnapshot) {
        this.supplierTaxNoSnapshot = supplierTaxNoSnapshot;
    }

    public Long getSupplierContactId() {
        return supplierContactId;
    }

    public void setSupplierContactId(Long supplierContactId) {
        this.supplierContactId = supplierContactId;
    }

    public String getSupplierContactNameSnapshot() {
        return supplierContactNameSnapshot;
    }

    public void setSupplierContactNameSnapshot(String supplierContactNameSnapshot) {
        this.supplierContactNameSnapshot = supplierContactNameSnapshot;
    }

    public String getSupplierContactMobileSnapshot() {
        return supplierContactMobileSnapshot;
    }

    public void setSupplierContactMobileSnapshot(String supplierContactMobileSnapshot) {
        this.supplierContactMobileSnapshot = supplierContactMobileSnapshot;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryCodeSnapshot() {
        return categoryCodeSnapshot;
    }

    public void setCategoryCodeSnapshot(String categoryCodeSnapshot) {
        this.categoryCodeSnapshot = categoryCodeSnapshot;
    }

    public String getCategoryNameSnapshot() {
        return categoryNameSnapshot;
    }

    public void setCategoryNameSnapshot(String categoryNameSnapshot) {
        this.categoryNameSnapshot = categoryNameSnapshot;
    }

    public String getServicePhone() {
        return servicePhone;
    }

    public void setServicePhone(String servicePhone) {
        this.servicePhone = servicePhone;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getServiceScopeDescription() {
        return serviceScopeDescription;
    }

    public void setServiceScopeDescription(String serviceScopeDescription) {
        this.serviceScopeDescription = serviceScopeDescription;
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

    public String getStatusReason() {
        return statusReason;
    }

    public void setStatusReason(String statusReason) {
        this.statusReason = statusReason;
    }

    public LocalDateTime getStatusChangedAt() {
        return statusChangedAt;
    }

    public void setStatusChangedAt(LocalDateTime statusChangedAt) {
        this.statusChangedAt = statusChangedAt;
    }

    public Integer getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo) {
        this.versionNo = versionNo;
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

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
