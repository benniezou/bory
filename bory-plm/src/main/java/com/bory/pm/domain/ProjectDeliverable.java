package com.bory.pm.domain;

import com.fasterxml.jackson.annotation.JsonFormat;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.time.LocalDateTime;

/**
 * 项目交付物表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_deliverable")
public class ProjectDeliverable extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 所属阶段 */
    @TableField("phase_id")
    private Long phaseId;
    /** 交付物编号 */
    @TableField("deliverable_code")
    private String deliverableCode;
    /** 交付物名称 */
    @TableField("deliverable_name")
    private String deliverableName;
    /** 交付物类型 */
    @TableField("deliverable_type")
    private String deliverableType;
    /** 成果权威归属(字典 erp_pm_deliverable_source_type)：NATIVE PM原生文件 / REFERENCE 权威在专业模块 */
    @TableField("source_type")
    private String sourceType;
    /** 权威模块(REFERENCE 必填)：PLM_DRAWING/MATERIAL_BOM/SOP/QMS_INSPECTION/EAM_ASSET/PM_REQUIREMENT/PM_PROTOTYPE */
    @TableField("authority_module")
    private String authorityModule;
    /** 权威对象主键(REFERENCE 必填；字符串承载，跨模块统一) */
    @TableField("authority_object_id")
    private String authorityObjectId;
    /** 引用的权威版本号快照(REFERENCE 必填) */
    @TableField("authority_version")
    private String authorityVersion;
    /** 交付物归口部门 */
    @TableField("owner_dept_id")
    private Long ownerDeptId;
    /** 必需性(结项 EXIT 机器判据第一条件，1必需/0可选) */
    @TableField("required_flag")
    private Integer requiredFlag;
    /** 是否需验收(结项 EXIT 机器判据第二条件) */
    @TableField("accept_required")
    private Integer acceptRequired;
    /** 关联产品(产出物→产品映射) */
    @TableField("product_id")
    private Long productId;
    /** 展示排序 */
    @TableField("sort_no")
    private Integer sortNo;
    /** 成果为 SOP 时锁定的 SOP 版本行ID(锁版时机=基线冻结而非任务创建) */
    @TableField("sop_version_id")
    private Long sopVersionId;
    /** 项目文件中心文件ID */
    @TableField("file_id")
    private Long fileId;
    /** 交付物业务版本 */
    @TableField("version_no")
    private String versionNo;
    /** 责任人，可跨部门 */
    @TableField("owner_user_id")
    private Long ownerUserId;
    /** 审核状态 */
    @TableField("review_status")
    private String reviewStatus;
    /** 交付状态 */
    @TableField("delivery_status")
    private String deliveryStatus;
    /** 实际交付时间 */
    @TableField("delivered_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime deliveredAt;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    /** 乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突) */
    @Version
    @TableField("version")
    private Integer version;
    /** 删除标志(0存在 2删除) */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public String getDeliverableCode() { return deliverableCode; }
    public void setDeliverableCode(String deliverableCode) { this.deliverableCode = deliverableCode; }
    public String getDeliverableName() { return deliverableName; }
    public void setDeliverableName(String deliverableName) { this.deliverableName = deliverableName; }
    public String getDeliverableType() { return deliverableType; }
    public void setDeliverableType(String deliverableType) { this.deliverableType = deliverableType; }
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
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
