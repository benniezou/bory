package com.bory.gad.vendor.dto;

import java.util.List;

/**
 * 新建行政服务商档案请求。
 *
 * <p>字段口径对齐前端表单与 DDL（GAD-SP-DDL-V1.0 §2），不照抄规格稿的三处旧命名：
 * <ul>
 *   <li>分类传 <b>categoryCode</b> 而不是 categoryId：前端手上只有编码，
 *       ID 由服务层查 gad_service_provider_category 解析，并同时写 category_code/name 快照；</li>
 *   <li><b>没有 primaryContactId</b>：DDL 里没有这个列。联系人只有
 *       supplier_contact_id（供应商模块的联系人），所以字段名就是 supplierContactId；</li>
 *   <li><b>没有 supplierName / supplierCode / supplierTaxNo</b>：
 *       全部由服务端按 supplierId 查供应商模块后写快照，客户端传了也一律忽略，
 *       否则就是允许伪造供应商名称。</li>
 * </ul>
 *
 * <p><b>ID 用 Long 而不是 String</b>：与 gad_office_site 的 OfficeSiteCreateRequest 一致，
 * 请求方向由 Jackson 把 JSON 字符串转 Long；响应方向才必须用 String 防止 JS 精度丢失。
 *
 * <p><b>不使用 jakarta.validation 注解</b>：当前源码树里没有 pom.xml，
 * 无法确认 Bean Validation 依赖是否在 classpath；校验一律在 Service 里显式做，
 * 失败抛 ServiceException，与办公场所一致。
 */
public class VendorCreateRequest {

    private Long companyId;

    private Long supplierId;

    private String providerName;

    /** 分类编码，例如 PROPERTY。服务层解析成 category_id + 两个快照列。 */
    private String categoryCode;

    /** 供应商模块的联系人 ID，可空；可空时联系人快照三列一并留空。 */
    private Long supplierContactId;

    /**
     * 服务区域（地点主档 site.id）。
     *
     * <p>DDL 的 gad_service_provider_location.location_name_snapshot 是 NOT NULL，
     * 因此必须能通过地点网关解析出名称；地点网关没有实现时本接口会 fail-closed 拒绝建案。
     */
    private List<Long> serviceLocationIds;

    /**
     * 主要服务地点（可选）。
     *
     * <p>DDL 通过生成列 primary_guard + 唯一键保证「一个服务商最多一个主要地点」，
     * 但允许 0 个。不传时：只给一个地点则自动标为主要地点，给多个则不设主要地点。
     * 若业务要求「必须且只能有一个主要地点」，前端需要把选择结果传上来（待 D-9 裁决）。
     */
    private Long primaryLocationId;

    private String servicePhone;

    private String contactEmail;

    private String serviceScopeDescription;

    private String description;

    /**
     * 附件：文件 + 分类。
     *
     * <p>DDL 的 file_category 是 NOT NULL，所以必须是结构体而不是文件 ID 列表。
     */
    private List<VendorAttachmentInput> attachments;

    public VendorCreateRequest() {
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

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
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
}
