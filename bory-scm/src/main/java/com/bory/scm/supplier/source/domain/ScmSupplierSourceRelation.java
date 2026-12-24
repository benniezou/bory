package com.bory.scm.supplier.source.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商与生产来源关系（表 scm_supplier_source_rel），每次变更保留独立版本行。
 */
@TableName("scm_supplier_source_rel")
public class ScmSupplierSourceRelation implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long supplierId;
    private Long sourceId;
    private String relationshipType;
    @TableField(value = "authorization_no", updateStrategy = FieldStrategy.ALWAYS)
    private String authorizationNo;
    @TableField(value = "authorization_file_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long authorizationFileId;
    private String verificationStatus;
    private String relationshipStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("effective_at")
    private LocalDateTime effectiveAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "expire_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expireAt;
    private Integer isCurrent;
    private Integer versionNo;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public String getRelationshipType() { return relationshipType; }
    public void setRelationshipType(String relationshipType) { this.relationshipType = relationshipType; }
    public String getAuthorizationNo() { return authorizationNo; }
    public void setAuthorizationNo(String authorizationNo) { this.authorizationNo = authorizationNo; }
    public Long getAuthorizationFileId() { return authorizationFileId; }
    public void setAuthorizationFileId(Long authorizationFileId) { this.authorizationFileId = authorizationFileId; }
    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getRelationshipStatus() { return relationshipStatus; }
    public void setRelationshipStatus(String relationshipStatus) { this.relationshipStatus = relationshipStatus; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public Integer getIsCurrent() { return isCurrent; }
    public void setIsCurrent(Integer isCurrent) { this.isCurrent = isCurrent; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
