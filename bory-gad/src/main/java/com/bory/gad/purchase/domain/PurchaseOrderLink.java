package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD 采购申请与采购订单关联（表 gad_purchase_order_link）。
 *
 * <p>一条申请明细可对应多张采购订单明细；uk(request_line_id, purchase_order_id, purchase_order_line_id)。
 */
@TableName("gad_purchase_order_link")
public class PurchaseOrderLink implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("request_id")
    private Long requestId;

    @TableField("request_line_id")
    private Long requestLineId;

    @TableField("purchase_order_id")
    private Long purchaseOrderId;

    @TableField("purchase_order_no")
    private String purchaseOrderNo;

    @TableField("purchase_order_line_id")
    private Long purchaseOrderLineId;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("ordered_qty")
    private BigDecimal orderedQty;

    @TableField("order_status")
    private String orderStatus;

    @TableField("source_event_id")
    private String sourceEventId;

    @TableField("linked_at")
    private LocalDateTime linkedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public LocalDateTime getLinkedAt() { return linkedAt; }
    public void setLinkedAt(LocalDateTime linkedAt) { this.linkedAt = linkedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
