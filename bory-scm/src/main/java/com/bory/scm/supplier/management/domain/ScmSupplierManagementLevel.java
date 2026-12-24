package com.bory.scm.supplier.management.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_management_level")
public class ScmSupplierManagementLevel
{
    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long supplierId;
    private String managementLevelCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String recommendedLevelCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String recommendationReason;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String previousLevelCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long levelChangeId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireAt;
    private Long updatedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getManagementLevelCode() { return managementLevelCode; }
    public void setManagementLevelCode(String managementLevelCode) { this.managementLevelCode = managementLevelCode; }
    public String getRecommendedLevelCode() { return recommendedLevelCode; }
    public void setRecommendedLevelCode(String recommendedLevelCode) { this.recommendedLevelCode = recommendedLevelCode; }
    public String getRecommendationReason() { return recommendationReason; }
    public void setRecommendationReason(String recommendationReason) { this.recommendationReason = recommendationReason; }
    public String getPreviousLevelCode() { return previousLevelCode; }
    public void setPreviousLevelCode(String previousLevelCode) { this.previousLevelCode = previousLevelCode; }
    public Long getLevelChangeId() { return levelChangeId; }
    public void setLevelChangeId(Long levelChangeId) { this.levelChangeId = levelChangeId; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
