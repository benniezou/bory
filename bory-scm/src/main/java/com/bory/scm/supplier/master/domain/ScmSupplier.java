package com.bory.scm.supplier.master.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商主档（表 scm_supplier）。
 */
@TableName("scm_supplier")
public class ScmSupplier implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    private String supplierCode;

    @TableField(value = "supplier_name", updateStrategy = FieldStrategy.ALWAYS)
    private String supplierName;

    @TableField(value = "supplier_name_en", updateStrategy = FieldStrategy.ALWAYS)
    private String supplierNameEn;

    @TableField(value = "supplier_short_name", updateStrategy = FieldStrategy.ALWAYS)
    private String supplierShortName;

    @TableField(value = "registration_country_code", updateStrategy = FieldStrategy.ALWAYS)
    private String registrationCountryCode;

    @TableField(value = "registration_type", updateStrategy = FieldStrategy.ALWAYS)
    private String registrationType;

    @TableField(value = "registration_no_encrypted", updateStrategy = FieldStrategy.ALWAYS)
    private String registrationNoEncrypted;

    @TableField(value = "registration_no_hash", updateStrategy = FieldStrategy.ALWAYS)
    private String registrationNoHash;

    @TableField(value = "legal_representative", updateStrategy = FieldStrategy.ALWAYS)
    private String legalRepresentative;

    @TableField(value = "registered_address", updateStrategy = FieldStrategy.ALWAYS)
    private String registeredAddress;

    @TableField(value = "business_address", updateStrategy = FieldStrategy.ALWAYS)
    private String businessAddress;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "establishment_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate establishmentDate;

    @TableField(value = "registered_capital", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal registeredCapital;

    @TableField(value = "registered_capital_currency", updateStrategy = FieldStrategy.ALWAYS)
    private String registeredCapitalCurrency;

    @TableField(value = "business_scope", updateStrategy = FieldStrategy.ALWAYS)
    private String businessScope;

    @TableField("admission_status")
    private String admissionStatus;

    @TableField("cooperation_status")
    private String cooperationStatus;

    @TableField("risk_level")
    private String riskLevel;

    @TableField("management_level_code")
    private String managementLevelCode;

    @TableField(value = "management_level_change_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long managementLevelChangeId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "management_level_updated_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime managementLevelUpdatedAt;

    @TableField("current_profile_version_id")
    private Long currentProfileVersionId;

    @TableField("profile_version")
    private Integer profileVersion;

    @TableField("supplier_status")
    private String supplierStatus;

    @TableField(value = "remark", updateStrategy = FieldStrategy.ALWAYS)
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic(value = "0", delval = "1")
    @TableField("deleted")
    private Integer deleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getSupplierNameEn() { return supplierNameEn; }
    public void setSupplierNameEn(String supplierNameEn) { this.supplierNameEn = supplierNameEn; }
    public String getSupplierShortName() { return supplierShortName; }
    public void setSupplierShortName(String supplierShortName) { this.supplierShortName = supplierShortName; }
    public String getRegistrationCountryCode() { return registrationCountryCode; }
    public void setRegistrationCountryCode(String registrationCountryCode) { this.registrationCountryCode = registrationCountryCode; }
    public String getRegistrationType() { return registrationType; }
    public void setRegistrationType(String registrationType) { this.registrationType = registrationType; }
    public String getRegistrationNoEncrypted() { return registrationNoEncrypted; }
    public void setRegistrationNoEncrypted(String registrationNoEncrypted) { this.registrationNoEncrypted = registrationNoEncrypted; }
    public String getRegistrationNoHash() { return registrationNoHash; }
    public void setRegistrationNoHash(String registrationNoHash) { this.registrationNoHash = registrationNoHash; }
    public String getLegalRepresentative() { return legalRepresentative; }
    public void setLegalRepresentative(String legalRepresentative) { this.legalRepresentative = legalRepresentative; }
    public String getRegisteredAddress() { return registeredAddress; }
    public void setRegisteredAddress(String registeredAddress) { this.registeredAddress = registeredAddress; }
    public String getBusinessAddress() { return businessAddress; }
    public void setBusinessAddress(String businessAddress) { this.businessAddress = businessAddress; }
    public LocalDate getEstablishmentDate() { return establishmentDate; }
    public void setEstablishmentDate(LocalDate establishmentDate) { this.establishmentDate = establishmentDate; }
    public BigDecimal getRegisteredCapital() { return registeredCapital; }
    public void setRegisteredCapital(BigDecimal registeredCapital) { this.registeredCapital = registeredCapital; }
    public String getRegisteredCapitalCurrency() { return registeredCapitalCurrency; }
    public void setRegisteredCapitalCurrency(String registeredCapitalCurrency) { this.registeredCapitalCurrency = registeredCapitalCurrency; }
    public String getBusinessScope() { return businessScope; }
    public void setBusinessScope(String businessScope) { this.businessScope = businessScope; }
    public String getAdmissionStatus() { return admissionStatus; }
    public void setAdmissionStatus(String admissionStatus) { this.admissionStatus = admissionStatus; }
    public String getCooperationStatus() { return cooperationStatus; }
    public void setCooperationStatus(String cooperationStatus) { this.cooperationStatus = cooperationStatus; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getManagementLevelCode() { return managementLevelCode; }
    public void setManagementLevelCode(String managementLevelCode) { this.managementLevelCode = managementLevelCode; }
    public Long getManagementLevelChangeId() { return managementLevelChangeId; }
    public void setManagementLevelChangeId(Long managementLevelChangeId) { this.managementLevelChangeId = managementLevelChangeId; }
    public LocalDateTime getManagementLevelUpdatedAt() { return managementLevelUpdatedAt; }
    public void setManagementLevelUpdatedAt(LocalDateTime managementLevelUpdatedAt) { this.managementLevelUpdatedAt = managementLevelUpdatedAt; }
    public Long getCurrentProfileVersionId() { return currentProfileVersionId; }
    public void setCurrentProfileVersionId(Long currentProfileVersionId) { this.currentProfileVersionId = currentProfileVersionId; }
    public Integer getProfileVersion() { return profileVersion; }
    public void setProfileVersion(Integer profileVersion) { this.profileVersion = profileVersion; }
    public String getSupplierStatus() { return supplierStatus; }
    public void setSupplierStatus(String supplierStatus) { this.supplierStatus = supplierStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getDeleted() { return deleted; }
    public void setDeleted(Integer deleted) { this.deleted = deleted; }
}
