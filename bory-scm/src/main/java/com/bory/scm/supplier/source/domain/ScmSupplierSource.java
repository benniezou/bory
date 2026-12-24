package com.bory.scm.supplier.source.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 生产来源主体（表 scm_supplier_source）。
 */
@TableName("scm_supplier_source")
public class ScmSupplierSource implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String sourceCode;
    private String sourceName;
    private String sourceType;
    @TableField(value = "registration_country_code", updateStrategy = FieldStrategy.ALWAYS)
    private String registrationCountryCode;
    @TableField(value = "registration_no_hash", updateStrategy = FieldStrategy.ALWAYS)
    private String registrationNoHash;
    @TableField(value = "registration_no_encrypted", updateStrategy = FieldStrategy.ALWAYS)
    private String registrationNoEncrypted;
    @TableField(value = "legal_representative", updateStrategy = FieldStrategy.ALWAYS)
    private String legalRepresentative;
    @TableField(value = "registered_address", updateStrategy = FieldStrategy.ALWAYS)
    private String registeredAddress;
    private String verificationStatus;
    private String cooperationStatus;
    private Long currentVersionId;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("created_at")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSourceCode() { return sourceCode; }
    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getRegistrationCountryCode() { return registrationCountryCode; }
    public void setRegistrationCountryCode(String registrationCountryCode) { this.registrationCountryCode = registrationCountryCode; }
    public String getRegistrationNoHash() { return registrationNoHash; }
    public void setRegistrationNoHash(String registrationNoHash) { this.registrationNoHash = registrationNoHash; }
    public String getRegistrationNoEncrypted() { return registrationNoEncrypted; }
    public void setRegistrationNoEncrypted(String registrationNoEncrypted) { this.registrationNoEncrypted = registrationNoEncrypted; }
    public String getLegalRepresentative() { return legalRepresentative; }
    public void setLegalRepresentative(String legalRepresentative) { this.legalRepresentative = legalRepresentative; }
    public String getRegisteredAddress() { return registeredAddress; }
    public void setRegisteredAddress(String registeredAddress) { this.registeredAddress = registeredAddress; }
    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getCooperationStatus() { return cooperationStatus; }
    public void setCooperationStatus(String cooperationStatus) { this.cooperationStatus = cooperationStatus; }
    public Long getCurrentVersionId() { return currentVersionId; }
    public void setCurrentVersionId(Long currentVersionId) { this.currentVersionId = currentVersionId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
