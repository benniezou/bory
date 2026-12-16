package com.bory.gad.vendor.dto;

import java.util.List;

/**
 * 修改行政服务商档案请求。
 *
 * <p><b>不继承 VendorCreateRequest</b>（规格稿用继承）：修改不允许改
 * companyId / supplierId / categoryCode —— 这三项决定档案身份，改了就应当另建档案，
 * 与办公场所「地点、用途不允许变更」同一口径。独立 DTO 能保证字段范围就是权限范围。
 *
 * <p>version 为乐观锁版本（数据库列 version_no）。为 null 时服务层按「未携带版本」拒绝，
 * 不默认通过。
 */
public class VendorUpdateRequest {

    private Long companyId;

    private String providerName;

    private Long supplierContactId;

    private List<Long> serviceLocationIds;

    /** 主要服务地点（可选），语义同新建请求。 */
    private Long primaryLocationId;

    private String servicePhone;

    private String contactEmail;

    private String serviceScopeDescription;

    private String description;

    /** 附件：文件 + 分类。传 null 表示「不改动附件」，传空列表表示「清空附件」。 */
    private List<VendorAttachmentInput> attachments;

    private Integer version;

    public VendorUpdateRequest() {
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public Long getSupplierContactId() {
        return supplierContactId;
    }

    public void setSupplierContactId(Long supplierContactId) {
        this.supplierContactId = supplierContactId;
    }

    public List<Long> getServiceLocationIds() {
        return serviceLocationIds;
    }

    public void setServiceLocationIds(List<Long> serviceLocationIds) {
        this.serviceLocationIds = serviceLocationIds;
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

    public Long getPrimaryLocationId() {
        return primaryLocationId;
    }

    public void setPrimaryLocationId(Long primaryLocationId) {
        this.primaryLocationId = primaryLocationId;
    }

    public List<VendorAttachmentInput> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<VendorAttachmentInput> attachments) {
        this.attachments = attachments;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
