package com.bory.gad.affair.seal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 用印申请文件明细输入（V2.1）。 */
public class SealApplicationDetailInput {

    private Long id;

    private String counterpartyName;

    private String documentType;

    private BigDecimal documentAmount;

    private String currencyCode;

    private LocalDate startDate;

    private Integer contractTerm;

    /** YEAR/MONTH/DAY */
    private String contractTermUnit;

    private LocalDate expiryDate;

    private String expiryOverrideReason;

    /** 新上传临时文件ID */
    private Long documentFileId;

    /** 当前保留的明细附件关系ID（兼容回传） */
    private Long documentFileRelationId;

    private String remark;

    private Integer sortOrder;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCounterpartyName() { return counterpartyName; }
    public void setCounterpartyName(String counterpartyName) { this.counterpartyName = counterpartyName; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public BigDecimal getDocumentAmount() { return documentAmount; }
    public void setDocumentAmount(BigDecimal documentAmount) { this.documentAmount = documentAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public Integer getContractTerm() { return contractTerm; }
    public void setContractTerm(Integer contractTerm) { this.contractTerm = contractTerm; }
    public String getContractTermUnit() { return contractTermUnit; }
    public void setContractTermUnit(String contractTermUnit) { this.contractTermUnit = contractTermUnit; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public String getExpiryOverrideReason() { return expiryOverrideReason; }
    public void setExpiryOverrideReason(String expiryOverrideReason) { this.expiryOverrideReason = expiryOverrideReason; }
    public Long getDocumentFileId() { return documentFileId; }
    public void setDocumentFileId(Long documentFileId) { this.documentFileId = documentFileId; }
    public Long getDocumentFileRelationId() { return documentFileRelationId; }
    public void setDocumentFileRelationId(Long documentFileRelationId) { this.documentFileRelationId = documentFileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
