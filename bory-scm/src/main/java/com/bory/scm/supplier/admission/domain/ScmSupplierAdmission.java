package com.bory.scm.supplier.admission.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商准入申请（表 scm_supplier_admission）。
 */
@TableName("scm_supplier_admission")
public class ScmSupplierAdmission implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String admissionCode;
    @TableField(value = "supplier_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long supplierId;
    private String applicantType;
    @TableField(value = "applicant_id", updateStrategy = FieldStrategy.ALWAYS)
    private String applicantId;
    @TableField(value = "applicant_supplier_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long applicantSupplierId;
    private String proposedSupplierName;
    private String proposedSupplierData;
    private String admissionStatus;
    @TableField(value = "rule_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long ruleId;
    @TableField(value = "rule_version_no", updateStrategy = FieldStrategy.ALWAYS)
    private Integer ruleVersionNo;
    @TableField(value = "rule_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String ruleSnapshot;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "submitted_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime submittedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "admission_result_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime admissionResultAt;
    @TableField(value = "created_supplier_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long createdSupplierId;
    @TableField(value = "created_profile_version_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long createdProfileVersionId;
    @TableField(value = "remark", updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "updated_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAdmissionCode() { return admissionCode; }
    public void setAdmissionCode(String admissionCode) { this.admissionCode = admissionCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getApplicantType() { return applicantType; }
    public void setApplicantType(String applicantType) { this.applicantType = applicantType; }
    public String getApplicantId() { return applicantId; }
    public void setApplicantId(String applicantId) { this.applicantId = applicantId; }
    public Long getApplicantSupplierId() { return applicantSupplierId; }
    public void setApplicantSupplierId(Long applicantSupplierId) { this.applicantSupplierId = applicantSupplierId; }
    public String getProposedSupplierName() { return proposedSupplierName; }
    public void setProposedSupplierName(String proposedSupplierName) { this.proposedSupplierName = proposedSupplierName; }
    public String getProposedSupplierData() { return proposedSupplierData; }
    public void setProposedSupplierData(String proposedSupplierData) { this.proposedSupplierData = proposedSupplierData; }
    public String getAdmissionStatus() { return admissionStatus; }
    public void setAdmissionStatus(String admissionStatus) { this.admissionStatus = admissionStatus; }
    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public Integer getRuleVersionNo() { return ruleVersionNo; }
    public void setRuleVersionNo(Integer ruleVersionNo) { this.ruleVersionNo = ruleVersionNo; }
    public String getRuleSnapshot() { return ruleSnapshot; }
    public void setRuleSnapshot(String ruleSnapshot) { this.ruleSnapshot = ruleSnapshot; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getAdmissionResultAt() { return admissionResultAt; }
    public void setAdmissionResultAt(LocalDateTime admissionResultAt) { this.admissionResultAt = admissionResultAt; }
    public Long getCreatedSupplierId() { return createdSupplierId; }
    public void setCreatedSupplierId(Long createdSupplierId) { this.createdSupplierId = createdSupplierId; }
    public Long getCreatedProfileVersionId() { return createdProfileVersionId; }
    public void setCreatedProfileVersionId(Long createdProfileVersionId) { this.createdProfileVersionId = createdProfileVersionId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
