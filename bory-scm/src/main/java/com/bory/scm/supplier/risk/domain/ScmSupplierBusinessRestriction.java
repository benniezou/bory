package com.bory.scm.supplier.risk.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商业务限制（表 scm_supplier_business_restriction）。
 */
@TableName("scm_supplier_business_restriction")
public class ScmSupplierBusinessRestriction implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String restrictionCode;
    private Long supplierId;
    private String restrictionType;
    private String targetType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long targetId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long materialId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceSiteId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long receiveLocationId;
    private String actionCode;
    private String sourceType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceIdRef;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer ruleVersion;
    private String restrictionStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expireAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime releaseAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long releaseBy;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String releaseReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRestrictionCode() { return restrictionCode; }
    public void setRestrictionCode(String restrictionCode) { this.restrictionCode = restrictionCode; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getRestrictionType() { return restrictionType; }
    public void setRestrictionType(String restrictionType) { this.restrictionType = restrictionType; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceSiteId() { return sourceSiteId; }
    public void setSourceSiteId(Long sourceSiteId) { this.sourceSiteId = sourceSiteId; }
    public Long getReceiveLocationId() { return receiveLocationId; }
    public void setReceiveLocationId(Long receiveLocationId) { this.receiveLocationId = receiveLocationId; }
    public String getActionCode() { return actionCode; }
    public void setActionCode(String actionCode) { this.actionCode = actionCode; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSourceIdRef() { return sourceIdRef; }
    public void setSourceIdRef(String sourceIdRef) { this.sourceIdRef = sourceIdRef; }
    public Integer getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(Integer ruleVersion) { this.ruleVersion = ruleVersion; }
    public String getRestrictionStatus() { return restrictionStatus; }
    public void setRestrictionStatus(String restrictionStatus) { this.restrictionStatus = restrictionStatus; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public LocalDateTime getReleaseAt() { return releaseAt; }
    public void setReleaseAt(LocalDateTime releaseAt) { this.releaseAt = releaseAt; }
    public Long getReleaseBy() { return releaseBy; }
    public void setReleaseBy(Long releaseBy) { this.releaseBy = releaseBy; }
    public String getReleaseReason() { return releaseReason; }
    public void setReleaseReason(String releaseReason) { this.releaseReason = releaseReason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
