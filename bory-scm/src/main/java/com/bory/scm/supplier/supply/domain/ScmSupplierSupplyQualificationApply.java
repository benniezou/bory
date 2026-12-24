package com.bory.scm.supplier.supply.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商供货资格申请（表 scm_supplier_supply_qualification_apply）。
 */
@TableName("scm_supplier_supply_qualification_apply")
public class ScmSupplierSupplyQualificationApply implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String applyCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long supplyQualificationId;
    private Long supplierId;
    private Long supplierMaterialId;
    private Long materialId;
    private Long sourceId;
    private Long sourceRelId;
    private Long sourceSiteId;
    private String applyType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long proposedVersionId;
    private String applyStatus;
    private Long applicantId;
    private String applyReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime submittedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getApplyCode() { return applyCode; }
    public void setApplyCode(String applyCode) { this.applyCode = applyCode; }
    public Long getSupplyQualificationId() { return supplyQualificationId; }
    public void setSupplyQualificationId(Long supplyQualificationId) { this.supplyQualificationId = supplyQualificationId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getSupplierMaterialId() { return supplierMaterialId; }
    public void setSupplierMaterialId(Long supplierMaterialId) { this.supplierMaterialId = supplierMaterialId; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceRelId() { return sourceRelId; }
    public void setSourceRelId(Long sourceRelId) { this.sourceRelId = sourceRelId; }
    public Long getSourceSiteId() { return sourceSiteId; }
    public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
    public String getApplyType() { return applyType; }
    public void setApplyType(String applyType) { this.applyType = applyType; }
    public Long getProposedVersionId() { return proposedVersionId; }
    public void setProposedVersionId(Long proposedVersionId) { this.proposedVersionId = proposedVersionId; }
    public String getApplyStatus() { return applyStatus; }
    public void setApplyStatus(String applyStatus) { this.applyStatus = applyStatus; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getApplyReason() { return applyReason; }
    public void setApplyReason(String applyReason) { this.applyReason = applyReason; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
