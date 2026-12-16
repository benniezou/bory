package com.bory.gad.vendor.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务商详情 VO。
 *
 * <p><b>敏感字段</b>：supplierTaxNo（税号）、supplierContactMobile（手机号）
 * 在 DDL 里是明文列，是否返回由字段权限决定，不由 VO 是否含字段决定。
 * Controller/VO 装配处必须做脱敏或置空，当前没有核实到平台的字段权限工具，
 * 因此这里保留字段并在装配处标注为待接入，不假装已经脱敏。
 *
 * <p>version 对外仍叫 version（数据库列 version_no），前端契约不变。
 */
public class VendorDetailVO {

    private String id;

    private String providerNo;

    private String companyId;

    private String supplierId;

    private String supplierCode;

    private String supplierName;

    /** 敏感：按字段权限脱敏。 */
    private String supplierTaxNo;

    private String supplierContactId;

    private String supplierContactName;

    /** 敏感：按字段权限脱敏。 */
    private String supplierContactMobile;

    private String providerName;

    private String categoryId;

    private String categoryCode;

    private String categoryName;

    private String servicePhone;

    private String contactEmail;

    private String serviceScopeDescription;

    private String description;

    private String status;

    private String statusDescription;

    private String statusReason;

    private String statusChangedAt;

    private Integer version;

    private String createdAt;

    private String updatedAt;

    /** 服务区域地点 ID 列表，来自 gad_service_provider_location。 */
    private List<String> serviceLocationIds = new ArrayList<String>();

    /** 附件文件 ID 列表，来自 gad_service_provider_attachment。 */
    private List<String> attachmentFileIds = new ArrayList<String>();

    /** 服务区域明细：含建档时的编码/名称/路径快照，前端详情表格直接渲染。 */
    private List<VendorLocationVO> serviceLocations =
            new ArrayList<VendorLocationVO>();

    /** 附件明细：含文件名、分类、说明。 */
    private List<VendorAttachmentVO> attachments =
            new ArrayList<VendorAttachmentVO>();

    /** true 表示税号/手机号已被脱敏（前端可提示「无权限查看完整信息」）。 */
    private Boolean sensitiveMasked = Boolean.FALSE;

    /**
     * 供应商「最新」信息。档案里的 supplier_* 字段是建档快照，两者并列返回，
     * 让用户能看出供应商改名/停用后档案还没同步。
     */
    private VendorSupplierVO supplier;

    /** 合同引用（快照 + 可选的最新状态）。 */
    private List<VendorContractVO> contracts =
            new ArrayList<VendorContractVO>();

    public VendorDetailVO() {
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

    public String getSupplierTaxNo() {
        return supplierTaxNo;
    }

    public void setSupplierTaxNo(String supplierTaxNo) {
        this.supplierTaxNo = supplierTaxNo;
    }

    public String getSupplierContactId() {
        return supplierContactId;
    }

    public void setSupplierContactId(String supplierContactId) {
        this.supplierContactId = supplierContactId;
    }

    public String getSupplierContactName() {
        return supplierContactName;
    }

    public void setSupplierContactName(String supplierContactName) {
        this.supplierContactName = supplierContactName;
    }

    public String getSupplierContactMobile() {
        return supplierContactMobile;
    }

    public void setSupplierContactMobile(String supplierContactMobile) {
        this.supplierContactMobile = supplierContactMobile;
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

    public String getStatusDescription() {
        return statusDescription;
    }

    public void setStatusDescription(String statusDescription) {
        this.statusDescription = statusDescription;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public void setStatusReason(String statusReason) {
        this.statusReason = statusReason;
    }

    public String getStatusChangedAt() {
        return statusChangedAt;
    }

    public void setStatusChangedAt(String statusChangedAt) {
        this.statusChangedAt = statusChangedAt;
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

    public List<String> getServiceLocationIds() {
        return serviceLocationIds;
    }

    public void setServiceLocationIds(List<String> serviceLocationIds) {
        this.serviceLocationIds = serviceLocationIds;
    }

    public List<String> getAttachmentFileIds() {
        return attachmentFileIds;
    }

    public void setAttachmentFileIds(List<String> attachmentFileIds) {
        this.attachmentFileIds = attachmentFileIds;
    }

    public List<VendorLocationVO> getServiceLocations() {
        return serviceLocations;
    }

    public void setServiceLocations(List<VendorLocationVO> serviceLocations) {
        this.serviceLocations = serviceLocations;
    }

    public List<VendorAttachmentVO> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<VendorAttachmentVO> attachments) {
        this.attachments = attachments;
    }

    public Boolean getSensitiveMasked() {
        return sensitiveMasked;
    }

    public void setSensitiveMasked(Boolean sensitiveMasked) {
        this.sensitiveMasked = sensitiveMasked;
    }

    public VendorSupplierVO getSupplier() {
        return supplier;
    }

    public void setSupplier(VendorSupplierVO supplier) {
        this.supplier = supplier;
    }

    public List<VendorContractVO> getContracts() {
        return contracts;
    }

    public void setContracts(List<VendorContractVO> contracts) {
        this.contracts = contracts == null
                ? new ArrayList<VendorContractVO>() : contracts;
    }
}
