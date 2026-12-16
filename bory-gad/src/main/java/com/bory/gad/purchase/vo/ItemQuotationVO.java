package com.bory.gad.purchase.vo;

/**
 * 物品报价历史出参（GAD-02.1.2 §5）。
 *
 * <p>更正体现为新记录（correctedFromId 指向原记录），原记录标记 isCorrected；
 * 作废保留在历史中（isVoid + voidReason），不再参与比价；
 * currentEffective 按确认/作废/更正与有效期联合口径标记（02.1.2 §5.3）。
 */
public class ItemQuotationVO {

    private String id;

    private String companyId;

    private String quotationNo;

    private String itemId;

    private String itemCode;

    private String supplierId;

    private String supplierName;

    private String unitCode;

    private String quotedPrice;

    private String currencyCode;

    private String minOrderQty;

    private String taxRate;

    private Integer leadTimeDays;

    private String validFrom;

    private String validTo;

    /** MANUAL/HISTORY/IMPORT/QUOTE_DOC */
    private String sourceType;

    /** 是否已确认（Q4：0 未确认 / 1 已确认） */
    private Integer isConfirmed;

    /** 是否作废（Q5：1 作废留痕，不再物理/逻辑删除） */
    private Integer isVoid;

    /** 作废原因（isVoid=1 时必填） */
    private String voidReason;

    /** 是否被更正（Q6：1 已被更正，更正链仅一层） */
    private Integer isCorrected;

    /** 更正来源记录 id（新记录指向原记录） */
    private String correctedFromId;

    /** 更正原因（更正时必填） */
    private String correctReason;

    private String attachmentRefs;

    private String remark;

    private String createdBy;

    private String createdAt;

    /** 是否当前有效（valid_to 空或 >= 今天，且已确认、未作废、未被更正，02.1.2 §5.3） */
    private Boolean currentEffective;

    /** 是否已过期（有 valid_to 且 < 今天） */
    private Boolean expired;

    private Integer version;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getQuotationNo() { return quotationNo; }
    public void setQuotationNo(String quotationNo) { this.quotationNo = quotationNo; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getQuotedPrice() { return quotedPrice; }
    public void setQuotedPrice(String quotedPrice) { this.quotedPrice = quotedPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getMinOrderQty() { return minOrderQty; }
    public void setMinOrderQty(String minOrderQty) { this.minOrderQty = minOrderQty; }
    public String getTaxRate() { return taxRate; }
    public void setTaxRate(String taxRate) { this.taxRate = taxRate; }
    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Integer getIsConfirmed() { return isConfirmed; }
    public void setIsConfirmed(Integer isConfirmed) { this.isConfirmed = isConfirmed; }
    public Integer getIsVoid() { return isVoid; }
    public void setIsVoid(Integer isVoid) { this.isVoid = isVoid; }
    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }
    public Integer getIsCorrected() { return isCorrected; }
    public void setIsCorrected(Integer isCorrected) { this.isCorrected = isCorrected; }
    public String getCorrectedFromId() { return correctedFromId; }
    public void setCorrectedFromId(String correctedFromId) { this.correctedFromId = correctedFromId; }
    public String getCorrectReason() { return correctReason; }
    public void setCorrectReason(String correctReason) { this.correctReason = correctReason; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public Boolean getCurrentEffective() { return currentEffective; }
    public void setCurrentEffective(Boolean currentEffective) { this.currentEffective = currentEffective; }
    public Boolean getExpired() { return expired; }
    public void setExpired(Boolean expired) { this.expired = expired; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
