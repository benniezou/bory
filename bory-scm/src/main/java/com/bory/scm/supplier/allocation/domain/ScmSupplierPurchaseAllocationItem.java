package com.bory.scm.supplier.allocation.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_purchase_allocation_item")
public class ScmSupplierPurchaseAllocationItem implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long policyVersionId;
    private String scopeType;
    private Long supplierId;
    private Long materialId;
    private Long materialCategoryId;
    private Long supplyQualificationId;
    private Long sourceId;
    private Long sourceSiteId;
    private Long receiveLocationId;
    private String businessScopeCode;
    private String scopeKey;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal targetPercentage;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal minimumPercentage;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal maximumPercentage;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal targetQuantity;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal targetAmount;
    private Integer priority;
    private String itemStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPolicyVersionId() { return policyVersionId; }
    public void setPolicyVersionId(Long policyVersionId) { this.policyVersionId = policyVersionId; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public Long getMaterialCategoryId() { return materialCategoryId; }
    public void setMaterialCategoryId(Long materialCategoryId) { this.materialCategoryId = materialCategoryId; }
    public Long getSupplyQualificationId() { return supplyQualificationId; }
    public void setSupplyQualificationId(Long supplyQualificationId) { this.supplyQualificationId = supplyQualificationId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceSiteId() { return sourceSiteId; }
    public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
    public Long getReceiveLocationId() { return receiveLocationId; }
    public void setReceiveLocationId(Long receiveLocationId) { this.receiveLocationId = receiveLocationId; }
    public String getBusinessScopeCode() { return businessScopeCode; }
    public void setBusinessScopeCode(String businessScopeCode) { this.businessScopeCode = businessScopeCode; }
    public String getScopeKey() { return scopeKey; }
    public void setScopeKey(String scopeKey) { this.scopeKey = scopeKey; }
    public BigDecimal getTargetPercentage() { return targetPercentage; }
    public void setTargetPercentage(BigDecimal targetPercentage) { this.targetPercentage = targetPercentage; }
    public BigDecimal getMinimumPercentage() { return minimumPercentage; }
    public void setMinimumPercentage(BigDecimal minimumPercentage) { this.minimumPercentage = minimumPercentage; }
    public BigDecimal getMaximumPercentage() { return maximumPercentage; }
    public void setMaximumPercentage(BigDecimal maximumPercentage) { this.maximumPercentage = maximumPercentage; }
    public BigDecimal getTargetQuantity() { return targetQuantity; }
    public void setTargetQuantity(BigDecimal targetQuantity) { this.targetQuantity = targetQuantity; }
    public BigDecimal getTargetAmount() { return targetAmount; }
    public void setTargetAmount(BigDecimal targetAmount) { this.targetAmount = targetAmount; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public String getItemStatus() { return itemStatus; }
    public void setItemStatus(String itemStatus) { this.itemStatus = itemStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
