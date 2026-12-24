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
 * SCM 供应商业务限制历史（表 scm_supplier_business_restriction_history）。
 */
@TableName("scm_supplier_business_restriction_history")
public class ScmSupplierBusinessRestrictionHistory implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long restrictionId;
    private Integer transitionNo;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String oldStatus;
    private String newStatus;
    private String operationType;
    private Long operatorId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String operationReason;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime operatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRestrictionId() { return restrictionId; }
    public void setRestrictionId(Long restrictionId) { this.restrictionId = restrictionId; }
    public Integer getTransitionNo() { return transitionNo; }
    public void setTransitionNo(Integer transitionNo) { this.transitionNo = transitionNo; }
    public String getOldStatus() { return oldStatus; }
    public void setOldStatus(String oldStatus) { this.oldStatus = oldStatus; }
    public String getNewStatus() { return newStatus; }
    public void setNewStatus(String newStatus) { this.newStatus = newStatus; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getOperationReason() { return operationReason; }
    public void setOperationReason(String operationReason) { this.operationReason = operationReason; }
    public LocalDateTime getOperatedAt() { return operatedAt; }
    public void setOperatedAt(LocalDateTime operatedAt) { this.operatedAt = operatedAt; }
}
