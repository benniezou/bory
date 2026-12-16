package com.bory.gad.visitor.vo;

/**
 * 访客档案列表出参（低敏，手机号/证件号一律仅掩码）。
 */
public class VisitorProfileVO {

    private String id;

    private String companyId;

    private String visitorCode;

    private String visitorName;

    private String unitName;

    private String visitorCategory;

    private String visitorStatus;

    private String source;

    private String mobileMasked;

    private String mergedIntoId;

    private String firstVerifiedAt;

    private String anonymizedAt;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private String primaryDocType;

    private String primaryDocMasked;

    private String primaryVerifyStatus;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getVisitorCode() { return visitorCode; }
    public void setVisitorCode(String visitorCode) { this.visitorCode = visitorCode; }
    public String getVisitorName() { return visitorName; }
    public void setVisitorName(String visitorName) { this.visitorName = visitorName; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }
    public String getVisitorCategory() { return visitorCategory; }
    public void setVisitorCategory(String visitorCategory) { this.visitorCategory = visitorCategory; }
    public String getVisitorStatus() { return visitorStatus; }
    public void setVisitorStatus(String visitorStatus) { this.visitorStatus = visitorStatus; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getMobileMasked() { return mobileMasked; }
    public void setMobileMasked(String mobileMasked) { this.mobileMasked = mobileMasked; }
    public String getMergedIntoId() { return mergedIntoId; }
    public void setMergedIntoId(String mergedIntoId) { this.mergedIntoId = mergedIntoId; }
    public String getFirstVerifiedAt() { return firstVerifiedAt; }
    public void setFirstVerifiedAt(String firstVerifiedAt) { this.firstVerifiedAt = firstVerifiedAt; }
    public String getAnonymizedAt() { return anonymizedAt; }
    public void setAnonymizedAt(String anonymizedAt) { this.anonymizedAt = anonymizedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getPrimaryDocType() { return primaryDocType; }
    public void setPrimaryDocType(String primaryDocType) { this.primaryDocType = primaryDocType; }
    public String getPrimaryDocMasked() { return primaryDocMasked; }
    public void setPrimaryDocMasked(String primaryDocMasked) { this.primaryDocMasked = primaryDocMasked; }
    public String getPrimaryVerifyStatus() { return primaryVerifyStatus; }
    public void setPrimaryVerifyStatus(String primaryVerifyStatus) { this.primaryVerifyStatus = primaryVerifyStatus; }
}
