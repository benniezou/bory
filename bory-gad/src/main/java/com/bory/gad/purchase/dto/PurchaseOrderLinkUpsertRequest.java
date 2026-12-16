package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 采购申请-订单关联登记请求。 */
public class PurchaseOrderLinkUpsertRequest {

    private Long companyId;

    private Long requestId;

    private Long requestLineId;

    private Long purchaseOrderId;

    private String purchaseOrderNo;

    private Long purchaseOrderLineId;

    private Long supplierId;

    private BigDecimal orderedQty;

    private String orderStatus;

    private String sourceEventId;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Long getRequestLineId() { return requestLineId; }
    public void setRequestLineId(Long requestLineId) { this.requestLineId = requestLineId; }
    public Long getPurchaseOrderId() { return purchaseOrderId; }
    public void setPurchaseOrderId(Long purchaseOrderId) { this.purchaseOrderId = purchaseOrderId; }
    public String getPurchaseOrderNo() { return purchaseOrderNo; }
    public void setPurchaseOrderNo(String purchaseOrderNo) { this.purchaseOrderNo = purchaseOrderNo; }
    public Long getPurchaseOrderLineId() { return purchaseOrderLineId; }
    public void setPurchaseOrderLineId(Long purchaseOrderLineId) { this.purchaseOrderLineId = purchaseOrderLineId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public BigDecimal getOrderedQty() { return orderedQty; }
    public void setOrderedQty(BigDecimal orderedQty) { this.orderedQty = orderedQty; }
    public String getOrderStatus() { return orderStatus; }
    public void setOrderStatus(String orderStatus) { this.orderStatus = orderStatus; }
    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
}
