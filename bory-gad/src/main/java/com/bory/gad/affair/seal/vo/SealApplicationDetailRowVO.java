package com.bory.gad.affair.seal.vo;

/** 用印申请文件明细行视图（V2.1：独立币种、自动到期日与手工调整标记）。 */
public class SealApplicationDetailRowVO {

    private String id;

    private String applicationId;

    private String counterpartyName;

    private String documentType;

    private String documentAmount;

    private String currencyCode;

    private String startDate;

    private Integer contractTerm;

    private String contractTermUnit;

    private String expiryDate;

    private String autoExpiryDate;

    private Integer expiryManualFlag;

    private String documentFileRelationId;

    private SealFileVO documentFile;

    private String remark;

    private Integer sortOrder;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
    public String getCounterpartyName() { return counterpartyName; }
    public void setCounterpartyName(String counterpartyName) { this.counterpartyName = counterpartyName; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public String getDocumentAmount() { return documentAmount; }
    public void setDocumentAmount(String documentAmount) { this.documentAmount = documentAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public Integer getContractTerm() { return contractTerm; }
    public void setContractTerm(Integer contractTerm) { this.contractTerm = contractTerm; }
    public String getContractTermUnit() { return contractTermUnit; }
    public void setContractTermUnit(String contractTermUnit) { this.contractTermUnit = contractTermUnit; }
    public String getExpiryDate() { return expiryDate; }
    public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }
    public String getAutoExpiryDate() { return autoExpiryDate; }
    public void setAutoExpiryDate(String autoExpiryDate) { this.autoExpiryDate = autoExpiryDate; }
    public Integer getExpiryManualFlag() { return expiryManualFlag; }
    public void setExpiryManualFlag(Integer expiryManualFlag) { this.expiryManualFlag = expiryManualFlag; }
    public String getDocumentFileRelationId() { return documentFileRelationId; }
    public void setDocumentFileRelationId(String documentFileRelationId) { this.documentFileRelationId = documentFileRelationId; }
    public SealFileVO getDocumentFile() { return documentFile; }
    public void setDocumentFile(SealFileVO documentFile) { this.documentFile = documentFile; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
