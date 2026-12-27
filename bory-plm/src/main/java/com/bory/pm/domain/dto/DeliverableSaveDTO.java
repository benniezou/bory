package com.bory.pm.domain.dto;

/**
 * 项目交付物新增/编辑请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class DeliverableSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    private Long phaseId;
    private String deliverableName;
    /** 交付物类型 erp_pm_deliverable_type，空则 DOCUMENT */
    private String deliverableType;
    private Long fileId;
    /** 交付物业务版本（字符串，非乐观锁版本） */
    private String versionNo;
    private Long ownerUserId;
    /** 审核状态 erp_pm_deliverable_review_status，新增空则 PENDING */
    private String reviewStatus;
    /** 交付状态 erp_pm_delivery_status，新增空则 PLANNED */
    private String deliveryStatus;
    private String remark;
    /** 成果权威归属（字典 erp_pm_deliverable_source_type：NATIVE/REFERENCE，缺省 NATIVE） */
    private String sourceType;
    /** 权威模块（REFERENCE 必填） */
    private String authorityModule;
    /** 权威对象主键（REFERENCE 必填） */
    private String authorityObjectId;
    /** 引用的权威版本号快照（REFERENCE 必填） */
    private String authorityVersion;
    /** 交付物归口部门 */
    private Long ownerDeptId;
    /** 必需性（结项 EXIT 判据第一条件），缺省 1 */
    private Integer requiredFlag;
    /** 是否需验收（结项 EXIT 判据第二条件），缺省 1 */
    private Integer acceptRequired;
    /** 关联产品 */
    private Long productId;
    /** 展示排序，缺省 0 */
    private Integer sortNo;
    /** SOP 版本行ID（仅成果为 SOP；锁版时机=基线冻结） */
    private Long sopVersionId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public String getDeliverableName() { return deliverableName; }
    public void setDeliverableName(String deliverableName) { this.deliverableName = deliverableName; }
    public String getDeliverableType() { return deliverableType; }
    public void setDeliverableType(String deliverableType) { this.deliverableType = deliverableType; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getVersionNo() { return versionNo; }
    public void setVersionNo(String versionNo) { this.versionNo = versionNo; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(String deliveryStatus) { this.deliveryStatus = deliveryStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getAuthorityModule() { return authorityModule; }
    public void setAuthorityModule(String authorityModule) { this.authorityModule = authorityModule; }
    public String getAuthorityObjectId() { return authorityObjectId; }
    public void setAuthorityObjectId(String authorityObjectId) { this.authorityObjectId = authorityObjectId; }
    public String getAuthorityVersion() { return authorityVersion; }
    public void setAuthorityVersion(String authorityVersion) { this.authorityVersion = authorityVersion; }
    public Long getOwnerDeptId() { return ownerDeptId; }
    public void setOwnerDeptId(Long ownerDeptId) { this.ownerDeptId = ownerDeptId; }
    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }
    public Integer getAcceptRequired() { return acceptRequired; }
    public void setAcceptRequired(Integer acceptRequired) { this.acceptRequired = acceptRequired; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
}
