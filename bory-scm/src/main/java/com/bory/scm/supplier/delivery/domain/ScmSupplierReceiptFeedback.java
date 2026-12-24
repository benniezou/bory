package com.bory.scm.supplier.delivery.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_receipt_feedback")
public class ScmSupplierReceiptFeedback implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String feedbackCode;
    private Long asnId;
    private Long asnLineId;
    private Long supplierOrderId;
    private Long orderLineId;
    private String sourceSystem;
    private String sourceEventId;
    private String wmsReceiptId;
    private String wmsReceiptLineId;
    private String sourceVersion;
    private BigDecimal receivedQuantity;
    private BigDecimal acceptedQuantity;
    private BigDecimal rejectedQuantity;
    private String receiptStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime receivedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime processedAt;
    private String feedbackSnapshot;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFeedbackCode() { return feedbackCode; }
    public void setFeedbackCode(String feedbackCode) { this.feedbackCode = feedbackCode; }
    public Long getAsnId() { return asnId; }
    public void setAsnId(Long asnId) { this.asnId = asnId; }
    public Long getAsnLineId() { return asnLineId; }
    public void setAsnLineId(Long asnLineId) { this.asnLineId = asnLineId; }
    public Long getSupplierOrderId() { return supplierOrderId; }
    public void setSupplierOrderId(Long supplierOrderId) { this.supplierOrderId = supplierOrderId; }
    public Long getOrderLineId() { return orderLineId; }
    public void setOrderLineId(Long orderLineId) { this.orderLineId = orderLineId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
    public String getWmsReceiptId() { return wmsReceiptId; }
    public void setWmsReceiptId(String wmsReceiptId) { this.wmsReceiptId = wmsReceiptId; }
    public String getWmsReceiptLineId() { return wmsReceiptLineId; }
    public void setWmsReceiptLineId(String wmsReceiptLineId) { this.wmsReceiptLineId = wmsReceiptLineId; }
    public String getSourceVersion() { return sourceVersion; }
    public void setSourceVersion(String sourceVersion) { this.sourceVersion = sourceVersion; }
    public BigDecimal getReceivedQuantity() { return receivedQuantity; }
    public void setReceivedQuantity(BigDecimal receivedQuantity) { this.receivedQuantity = receivedQuantity; }
    public BigDecimal getAcceptedQuantity() { return acceptedQuantity; }
    public void setAcceptedQuantity(BigDecimal acceptedQuantity) { this.acceptedQuantity = acceptedQuantity; }
    public BigDecimal getRejectedQuantity() { return rejectedQuantity; }
    public void setRejectedQuantity(BigDecimal rejectedQuantity) { this.rejectedQuantity = rejectedQuantity; }
    public String getReceiptStatus() { return receiptStatus; }
    public void setReceiptStatus(String receiptStatus) { this.receiptStatus = receiptStatus; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }
    public LocalDateTime getProcessedAt() { return processedAt; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }
    public String getFeedbackSnapshot() { return feedbackSnapshot; }
    public void setFeedbackSnapshot(String feedbackSnapshot) { this.feedbackSnapshot = feedbackSnapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
