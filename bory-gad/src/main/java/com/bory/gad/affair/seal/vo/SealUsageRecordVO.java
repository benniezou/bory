package com.bory.gad.affair.seal.vo;

/** 实际用印记录视图。 */
public class SealUsageRecordVO {

    private String id;

    private String companyId;

    private String usageNo;

    private String applicationId;

    private String sealId;

    private String documentTitle;

    private Integer actualDocumentCount;

    private Integer actualSealCount;

    private String usedBy;

    private String witnessedBy;

    private String usedAt;

    private String usageLocationId;

    private String documentFileRelationId;

    private String usageResult;

    private String usageRemark;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getUsageNo() { return usageNo; }
    public void setUsageNo(String usageNo) { this.usageNo = usageNo; }
    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
    public String getSealId() { return sealId; }
    public void setSealId(String sealId) { this.sealId = sealId; }
    public String getDocumentTitle() { return documentTitle; }
    public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
    public Integer getActualDocumentCount() { return actualDocumentCount; }
    public void setActualDocumentCount(Integer actualDocumentCount) { this.actualDocumentCount = actualDocumentCount; }
    public Integer getActualSealCount() { return actualSealCount; }
    public void setActualSealCount(Integer actualSealCount) { this.actualSealCount = actualSealCount; }
    public String getUsedBy() { return usedBy; }
    public void setUsedBy(String usedBy) { this.usedBy = usedBy; }
    public String getWitnessedBy() { return witnessedBy; }
    public void setWitnessedBy(String witnessedBy) { this.witnessedBy = witnessedBy; }
    public String getUsedAt() { return usedAt; }
    public void setUsedAt(String usedAt) { this.usedAt = usedAt; }
    public String getUsageLocationId() { return usageLocationId; }
    public void setUsageLocationId(String usageLocationId) { this.usageLocationId = usageLocationId; }
    public String getDocumentFileRelationId() { return documentFileRelationId; }
    public void setDocumentFileRelationId(String documentFileRelationId) { this.documentFileRelationId = documentFileRelationId; }
    public String getUsageResult() { return usageResult; }
    public void setUsageResult(String usageResult) { this.usageResult = usageResult; }
    public String getUsageRemark() { return usageRemark; }
    public void setUsageRemark(String usageRemark) { this.usageRemark = usageRemark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
