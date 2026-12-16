package com.bory.gad.vendor.vo;

/**
 * 服务商列表行 VO。
 *
 * <p>所有 BIGINT 一律用 String 输出：Snowflake ID 是 19 位，
 * 超过 JavaScript Number.MAX_SAFE_INTEGER，直接序列化成数字会在前端被截断。
 *
 * <p>时间用 String 而不是 LocalDateTime：与 gad_office_site 的 VO 同口径
 * （yyyy-MM-dd'T'HH:mm:ssXXX），前端 formatGadDateTime 可直接解析。
 *
 * <p><b>不含 availableActions</b>：前端要的是对象数组（code + enabled），
 * 不是字符串数组。动作可用性依赖状态 + 权限交集，那一块在 GAD-BE-04.4.8.4 交付，
 * 这里先不放半成品字段，避免前端按字符串数组接线后再改一次。
 */
public class VendorListVO {

    private String id;

    private String providerNo;

    private String companyId;

    private String supplierId;

    private String supplierCode;

    private String supplierName;

    private String providerName;

    private String categoryId;

    private String categoryCode;

    private String categoryName;

    private String servicePhone;

    private String status;

    private String statusDescription;

    private Integer version;

    private String createdAt;

    private String updatedAt;

    public VendorListVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getProviderNo() {
        return providerNo;
    }

    public void setProviderNo(String providerNo) {
        this.providerNo = providerNo;
    }

    public String getCompanyId() {
        return companyId;
    }

    public void setCompanyId(String companyId) {
        this.companyId = companyId;
    }

    public String getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(String supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierCode() {
        return supplierCode;
    }

    public void setSupplierCode(String supplierCode) {
        this.supplierCode = supplierCode;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(String categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getServicePhone() {
        return servicePhone;
    }

    public void setServicePhone(String servicePhone) {
        this.servicePhone = servicePhone;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getStatusDescription() {
        return statusDescription;
    }

    public void setStatusDescription(String statusDescription) {
        this.statusDescription = statusDescription;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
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
}
