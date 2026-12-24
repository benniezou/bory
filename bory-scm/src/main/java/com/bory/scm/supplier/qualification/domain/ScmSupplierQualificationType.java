package com.bory.scm.supplier.qualification.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商资质类型（表 scm_supplier_qualification_type）。
 */
@TableName("scm_supplier_qualification_type")
public class ScmSupplierQualificationType implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String qualificationTypeCode;
    private String qualificationTypeName;
    private String qualificationCategory;
    private String ownerType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;
    private Integer requiredReview;
    private Integer expiryRequired;
    private Integer defaultWarningDays;
    private String defaultExpiryAction;
    private String status;
    private Integer sortOrder;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getQualificationTypeCode() { return qualificationTypeCode; }
    public void setQualificationTypeCode(String qualificationTypeCode) { this.qualificationTypeCode = qualificationTypeCode; }
    public String getQualificationTypeName() { return qualificationTypeName; }
    public void setQualificationTypeName(String qualificationTypeName) { this.qualificationTypeName = qualificationTypeName; }
    public String getQualificationCategory() { return qualificationCategory; }
    public void setQualificationCategory(String qualificationCategory) { this.qualificationCategory = qualificationCategory; }
    public String getOwnerType() { return ownerType; }
    public void setOwnerType(String ownerType) { this.ownerType = ownerType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getRequiredReview() { return requiredReview; }
    public void setRequiredReview(Integer requiredReview) { this.requiredReview = requiredReview; }
    public Integer getExpiryRequired() { return expiryRequired; }
    public void setExpiryRequired(Integer expiryRequired) { this.expiryRequired = expiryRequired; }
    public Integer getDefaultWarningDays() { return defaultWarningDays; }
    public void setDefaultWarningDays(Integer defaultWarningDays) { this.defaultWarningDays = defaultWarningDays; }
    public String getDefaultExpiryAction() { return defaultExpiryAction; }
    public void setDefaultExpiryAction(String defaultExpiryAction) { this.defaultExpiryAction = defaultExpiryAction; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
