package com.bory.gad.visitor.dto;

/** 访客资质新增/修改入参（update 时需带 version）。 */
public class VisitorQualificationRequest {

    private Long companyId;

    private Integer version;

    private String qualType;

    private String qualName;

    private String qualNo;

    private String issuer;

    /** yyyy-MM-dd，可空 */
    private String validFrom;

    /** yyyy-MM-dd，可空 */
    private String validTo;

    private String attachmentRefs;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getQualType() { return qualType; }
    public void setQualType(String qualType) { this.qualType = qualType; }
    public String getQualName() { return qualName; }
    public void setQualName(String qualName) { this.qualName = qualName; }
    public String getQualNo() { return qualNo; }
    public void setQualNo(String qualNo) { this.qualNo = qualNo; }
    public String getIssuer() { return issuer; }
    public void setIssuer(String issuer) { this.issuer = issuer; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
