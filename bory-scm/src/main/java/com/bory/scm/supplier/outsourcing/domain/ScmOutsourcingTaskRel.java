package com.bory.scm.supplier.outsourcing.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_outsourcing_task_rel")
public class ScmOutsourcingTaskRel implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long outsourcingOrderId;
    private String sourceSystem;
    private String mesTaskId;
    private String mesTaskCode;
    private String mesTaskVersion;
    private String relationType;
    private BigDecimal relatedQuantity;
    private String relationStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOutsourcingOrderId() { return outsourcingOrderId; }
    public void setOutsourcingOrderId(Long outsourcingOrderId) { this.outsourcingOrderId = outsourcingOrderId; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getMesTaskId() { return mesTaskId; }
    public void setMesTaskId(String mesTaskId) { this.mesTaskId = mesTaskId; }
    public String getMesTaskCode() { return mesTaskCode; }
    public void setMesTaskCode(String mesTaskCode) { this.mesTaskCode = mesTaskCode; }
    public String getMesTaskVersion() { return mesTaskVersion; }
    public void setMesTaskVersion(String mesTaskVersion) { this.mesTaskVersion = mesTaskVersion; }
    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public BigDecimal getRelatedQuantity() { return relatedQuantity; }
    public void setRelatedQuantity(BigDecimal relatedQuantity) { this.relatedQuantity = relatedQuantity; }
    public String getRelationStatus() { return relationStatus; }
    public void setRelationStatus(String relationStatus) { this.relationStatus = relationStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
