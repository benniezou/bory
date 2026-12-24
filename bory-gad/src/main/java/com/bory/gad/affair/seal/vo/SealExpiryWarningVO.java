package com.bory.gad.affair.seal.vo;

/** SEAL-05 合同到期预警（即将到期/已到期）。 */
public class SealExpiryWarningVO {

    private String applicationId;
    private String applicationNo;
    private String detailId;
    private String sealId;
    private String sealCode;
    private String sealName;
    private String counterpartyName;
    private String documentType;
    private String documentAmount;
    private String currencyCode;
    private String expiryDate;
    private String expiryState;
    private Long daysToExpiry;
    private Integer contractTerm;
    private String contractTermUnit;
    private Integer expiryManualFlag;

    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public String getDetailId() { return detailId; }
    public void setDetailId(String detailId) { this.detailId = detailId; }
    public String getSealId() { return sealId; }
    public void setSealId(String sealId) { this.sealId = sealId; }
    public String getSealCode() { return sealCode; }
    public void setSealCode(String sealCode) { this.sealCode = sealCode; }
    public String getSealName() { return sealName; }
    public void setSealName(String sealName) { this.sealName = sealName; }
    public String getCounterpartyName() { return counterpartyName; }
    public void setCounterpartyName(String counterpartyName) { this.counterpartyName = counterpartyName; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public String getDocumentAmount() { return documentAmount; }
    public void setDocumentAmount(String documentAmount) { this.documentAmount = documentAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getExpiryDate() { return expiryDate; }
    public void setExpiryDate(String expiryDate) { this.expiryDate = expiryDate; }
    public String getExpiryState() { return expiryState; }
    public void setExpiryState(String expiryState) { this.expiryState = expiryState; }
    public Long getDaysToExpiry() { return daysToExpiry; }
    public void setDaysToExpiry(Long daysToExpiry) { this.daysToExpiry = daysToExpiry; }
    public Integer getContractTerm() { return contractTerm; }
    public void setContractTerm(Integer contractTerm) { this.contractTerm = contractTerm; }
    public String getContractTermUnit() { return contractTermUnit; }
    public void setContractTermUnit(String contractTermUnit) { this.contractTermUnit = contractTermUnit; }
    public Integer getExpiryManualFlag() { return expiryManualFlag; }
    public void setExpiryManualFlag(Integer expiryManualFlag) { this.expiryManualFlag = expiryManualFlag; }
}
