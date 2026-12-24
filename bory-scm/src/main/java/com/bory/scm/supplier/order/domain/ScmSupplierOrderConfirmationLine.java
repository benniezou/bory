package com.bory.scm.supplier.order.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_order_confirmation_line")
public class ScmSupplierOrderConfirmationLine implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long confirmationId;
    private Long orderLineId;
    private BigDecimal confirmedQuantity;
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.ALWAYS)
    private LocalDate confirmedDeliveryDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.ALWAYS)
    private LocalDate previousDeliveryDate;
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.ALWAYS)
    private String changeReason;
    private String lineConfirmationStatus;
    private String sourceRequestLineId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getConfirmationId() { return confirmationId; }
    public void setConfirmationId(Long confirmationId) { this.confirmationId = confirmationId; }
    public Long getOrderLineId() { return orderLineId; }
    public void setOrderLineId(Long orderLineId) { this.orderLineId = orderLineId; }
    public BigDecimal getConfirmedQuantity() { return confirmedQuantity; }
    public void setConfirmedQuantity(BigDecimal confirmedQuantity) { this.confirmedQuantity = confirmedQuantity; }
    public LocalDate getConfirmedDeliveryDate() { return confirmedDeliveryDate; }
    public void setConfirmedDeliveryDate(LocalDate confirmedDeliveryDate) { this.confirmedDeliveryDate = confirmedDeliveryDate; }
    public LocalDate getPreviousDeliveryDate() { return previousDeliveryDate; }
    public void setPreviousDeliveryDate(LocalDate previousDeliveryDate) { this.previousDeliveryDate = previousDeliveryDate; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getLineConfirmationStatus() { return lineConfirmationStatus; }
    public void setLineConfirmationStatus(String lineConfirmationStatus) { this.lineConfirmationStatus = lineConfirmationStatus; }
    public String getSourceRequestLineId() { return sourceRequestLineId; }
    public void setSourceRequestLineId(String sourceRequestLineId) { this.sourceRequestLineId = sourceRequestLineId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
