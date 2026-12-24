package com.bory.scm.supplier.order.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_order")
public class ScmSupplierOrder implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String scmOrderCode;
    private String sourceSystem;
    private String sourceOrderId;
    private String sourceOrderCode;
    private String sourceVersion;
    private Long supplierId;
    private String supplierCodeSnapshot;
    private String supplierNameSnapshot;
    private String orderType;
    private String currencyCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal orderAmountSnapshot;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate orderDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate requestedDeliveryDate;
    private String orderStatusSnapshot;
    private String collaborationStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime lastSyncedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceDigest;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getScmOrderCode() { return scmOrderCode; }
    public void setScmOrderCode(String scmOrderCode) { this.scmOrderCode = scmOrderCode; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceOrderId() { return sourceOrderId; }
    public void setSourceOrderId(String sourceOrderId) { this.sourceOrderId = sourceOrderId; }
    public String getSourceOrderCode() { return sourceOrderCode; }
    public void setSourceOrderCode(String sourceOrderCode) { this.sourceOrderCode = sourceOrderCode; }
    public String getSourceVersion() { return sourceVersion; }
    public void setSourceVersion(String sourceVersion) { this.sourceVersion = sourceVersion; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierCodeSnapshot() { return supplierCodeSnapshot; }
    public void setSupplierCodeSnapshot(String supplierCodeSnapshot) { this.supplierCodeSnapshot = supplierCodeSnapshot; }
    public String getSupplierNameSnapshot() { return supplierNameSnapshot; }
    public void setSupplierNameSnapshot(String supplierNameSnapshot) { this.supplierNameSnapshot = supplierNameSnapshot; }
    public String getOrderType() { return orderType; }
    public void setOrderType(String orderType) { this.orderType = orderType; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getOrderAmountSnapshot() { return orderAmountSnapshot; }
    public void setOrderAmountSnapshot(BigDecimal orderAmountSnapshot) { this.orderAmountSnapshot = orderAmountSnapshot; }
    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }
    public LocalDate getRequestedDeliveryDate() { return requestedDeliveryDate; }
    public void setRequestedDeliveryDate(LocalDate requestedDeliveryDate) { this.requestedDeliveryDate = requestedDeliveryDate; }
    public String getOrderStatusSnapshot() { return orderStatusSnapshot; }
    public void setOrderStatusSnapshot(String orderStatusSnapshot) { this.orderStatusSnapshot = orderStatusSnapshot; }
    public String getCollaborationStatus() { return collaborationStatus; }
    public void setCollaborationStatus(String collaborationStatus) { this.collaborationStatus = collaborationStatus; }
    public LocalDateTime getLastSyncedAt() { return lastSyncedAt; }
    public void setLastSyncedAt(LocalDateTime lastSyncedAt) { this.lastSyncedAt = lastSyncedAt; }
    public String getSourceDigest() { return sourceDigest; }
    public void setSourceDigest(String sourceDigest) { this.sourceDigest = sourceDigest; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
