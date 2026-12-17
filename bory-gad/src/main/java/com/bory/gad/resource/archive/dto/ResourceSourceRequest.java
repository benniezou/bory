package com.bory.gad.resource.archive.dto;

import java.math.BigDecimal;

/** 资源来源取得记录请求（gad_resource_source）。 */
public class ResourceSourceRequest {

    /** PURCHASE/IMPORT/COMPANY_TRANSFER/INTERNAL_TRANSFER/OTHER */
    private String sourceType;

    private Long sourceBusinessId;

    private Long sourceLineId;

    private String sourceDocumentNo;

    private Long supplierId;

    private String sourceSystem;

    private String sourceRecordKey;

    private BigDecimal originalQty;

    private BigDecimal acquisitionPrice;

    private String currencyCode;

    private String sourceSnapshot;

    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }
    public String getSourceDocumentNo() { return sourceDocumentNo; }
    public void setSourceDocumentNo(String sourceDocumentNo) { this.sourceDocumentNo = sourceDocumentNo; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceRecordKey() { return sourceRecordKey; }
    public void setSourceRecordKey(String sourceRecordKey) { this.sourceRecordKey = sourceRecordKey; }
    public BigDecimal getOriginalQty() { return originalQty; }
    public void setOriginalQty(BigDecimal originalQty) { this.originalQty = originalQty; }
    public BigDecimal getAcquisitionPrice() { return acquisitionPrice; }
    public void setAcquisitionPrice(BigDecimal acquisitionPrice) { this.acquisitionPrice = acquisitionPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getSourceSnapshot() { return sourceSnapshot; }
    public void setSourceSnapshot(String sourceSnapshot) { this.sourceSnapshot = sourceSnapshot; }
}
