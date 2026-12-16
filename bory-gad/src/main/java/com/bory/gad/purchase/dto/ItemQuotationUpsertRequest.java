package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/**
 * 报价登记请求（GAD-02.1.2 §5）。
 *
 * <p>报价历史只追加：不提供修改端点，改价 = 新增一条报价记录（G4/Q1），
 * 作废 = 逻辑删除并留原因，原记录仍在历史列表可见。
 */
public class ItemQuotationUpsertRequest {

    private Long companyId;

    /** 报价编号（业务侧录入，必填；GAD-QT 流水规则未播种，见交付报告） */
    private String quotationNo;

    private Long itemId;

    private Long supplierId;

    private String unitCode;

    private BigDecimal quotedPrice;

    private String currencyCode;

    private BigDecimal minOrderQty;

    private BigDecimal taxRate;

    private Integer leadTimeDays;

    /** yyyy-MM-dd */
    private String validFrom;

    /** yyyy-MM-dd */
    private String validTo;

    /** MANUAL/HISTORY/IMPORT/QUOTE_DOC，缺省 MANUAL */
    private String sourceType;

    private String attachmentRefs;

    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getQuotationNo() { return quotationNo; }
    public void setQuotationNo(String quotationNo) { this.quotationNo = quotationNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getQuotedPrice() { return quotedPrice; }
    public void setQuotedPrice(BigDecimal quotedPrice) { this.quotedPrice = quotedPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getMinOrderQty() { return minOrderQty; }
    public void setMinOrderQty(BigDecimal minOrderQty) { this.minOrderQty = minOrderQty; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }
    public String getValidFrom() { return validFrom; }
    public void setValidFrom(String validFrom) { this.validFrom = validFrom; }
    public String getValidTo() { return validTo; }
    public void setValidTo(String validTo) { this.validTo = validTo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
