package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/**
 * 请购明细行入参（随主单整单提交；行号服务端按序归一）。
 *
 * <p>requestedQty 属请购链由本切片写入；assigned/purchased/stocked 等回写字段
 * 一律不接受前端传值（RQ-E12，服务端以库内值为准）。
 */
public class RequisitionLineInput {

    /** 修改/变更时回传原行 ID 用于保留数量链；新增行为空 */
    private Long id;

    private Integer lineNo;

    private Long itemId;

    private BigDecimal requestedQty;

    private String unitCode;

    private String stockUnitCode;

    private BigDecimal conversionFactor;

    /** STOCK/DELIVERY/NON_STOCK */
    private String lineType;

    private BigDecimal estimatedPrice;

    private BigDecimal taxRate;

    private Long preferredSupplierId;

    /** 本行交付地点（G1）；空则按主单默认交付地点回填 */
    private Long deliveryLocationId;

    /** 明细需求日期 yyyy-MM-dd（D05）；空则按主单默认值回填 */
    private String requiredDate;

    /** 明细附件引用：JSON 数组字符串（fileId 列表，D06/G9） */
    private String attachmentIds;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public BigDecimal getRequestedQty() { return requestedQty; }
    public void setRequestedQty(BigDecimal requestedQty) { this.requestedQty = requestedQty; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getStockUnitCode() { return stockUnitCode; }
    public void setStockUnitCode(String stockUnitCode) { this.stockUnitCode = stockUnitCode; }
    public BigDecimal getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(BigDecimal conversionFactor) { this.conversionFactor = conversionFactor; }
    public String getLineType() { return lineType; }
    public void setLineType(String lineType) { this.lineType = lineType; }
    public BigDecimal getEstimatedPrice() { return estimatedPrice; }
    public void setEstimatedPrice(BigDecimal estimatedPrice) { this.estimatedPrice = estimatedPrice; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public Long getPreferredSupplierId() { return preferredSupplierId; }
    public void setPreferredSupplierId(Long preferredSupplierId) { this.preferredSupplierId = preferredSupplierId; }
    public Long getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(Long deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getRequiredDate() { return requiredDate; }
    public void setRequiredDate(String requiredDate) { this.requiredDate = requiredDate; }
    public String getAttachmentIds() { return attachmentIds; }
    public void setAttachmentIds(String attachmentIds) { this.attachmentIds = attachmentIds; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
