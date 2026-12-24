package com.bory.scm.supplier.qualification.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商资质规则适用范围（表 scm_supplier_qualification_rule_scope）。
 */
@TableName("scm_supplier_qualification_rule_scope")
public class ScmSupplierQualificationRuleScope implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long ruleId;
    private String categoryDimension;
    private Long categoryId;
    private String businessScopeCode;
    private Long materialCategoryId;
    private String riskLevel;
    private Long qualificationTypeId;
    private String ownerType;
    private Integer requiredFlag;
    private Integer warningDays;
    private String expiryAction;
    private Integer isExclude;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public String getCategoryDimension() { return categoryDimension; }
    public void setCategoryDimension(String categoryDimension) { this.categoryDimension = categoryDimension; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getBusinessScopeCode() { return businessScopeCode; }
    public void setBusinessScopeCode(String businessScopeCode) { this.businessScopeCode = businessScopeCode; }
    public Long getMaterialCategoryId() { return materialCategoryId; }
    public void setMaterialCategoryId(Long materialCategoryId) { this.materialCategoryId = materialCategoryId; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public Long getQualificationTypeId() { return qualificationTypeId; }
    public void setQualificationTypeId(Long qualificationTypeId) { this.qualificationTypeId = qualificationTypeId; }
    public String getOwnerType() { return ownerType; }
    public void setOwnerType(String ownerType) { this.ownerType = ownerType; }
    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }
    public Integer getWarningDays() { return warningDays; }
    public void setWarningDays(Integer warningDays) { this.warningDays = warningDays; }
    public String getExpiryAction() { return expiryAction; }
    public void setExpiryAction(String expiryAction) { this.expiryAction = expiryAction; }
    public Integer getIsExclude() { return isExclude; }
    public void setIsExclude(Integer isExclude) { this.isExclude = isExclude; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
