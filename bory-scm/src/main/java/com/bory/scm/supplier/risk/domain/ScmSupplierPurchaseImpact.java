package com.bory.scm.supplier.risk.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商采购影响（表 scm_supplier_purchase_impact）。
 */
@TableName("scm_supplier_purchase_impact")
public class ScmSupplierPurchaseImpact implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String impactCode;
    private Long supplierId;
    private String sourceSystem;
    private String sourceOrderId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceOrderVersion;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long riskEventId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long riskAssessmentId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long restrictionId;
    private String impactStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String impactSummary;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime evaluatedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime resolvedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getImpactCode() { return impactCode; }
    public void setImpactCode(String impactCode) { this.impactCode = impactCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceOrderId() { return sourceOrderId; }
    public void setSourceOrderId(String sourceOrderId) { this.sourceOrderId = sourceOrderId; }
    public String getSourceOrderVersion() { return sourceOrderVersion; }
    public void setSourceOrderVersion(String sourceOrderVersion) { this.sourceOrderVersion = sourceOrderVersion; }
    public Long getRiskEventId() { return riskEventId; }
    public void setRiskEventId(Long riskEventId) { this.riskEventId = riskEventId; }
    public Long getRiskAssessmentId() { return riskAssessmentId; }
    public void setRiskAssessmentId(Long riskAssessmentId) { this.riskAssessmentId = riskAssessmentId; }
    public Long getRestrictionId() { return restrictionId; }
    public void setRestrictionId(Long restrictionId) { this.restrictionId = restrictionId; }
    public String getImpactStatus() { return impactStatus; }
    public void setImpactStatus(String impactStatus) { this.impactStatus = impactStatus; }
    public String getImpactSummary() { return impactSummary; }
    public void setImpactSummary(String impactSummary) { this.impactSummary = impactSummary; }
    public LocalDateTime getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(LocalDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
