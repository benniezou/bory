package com.bory.scm.supplier.outsourcing.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_outsourcing_material_feedback")
public class ScmOutsourcingMaterialFeedback implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String feedbackCode;
    private Long outsourcingOrderId;
    private Long supplierId;
    private Long materialId;
    private String materialCodeSnapshot;
    private String feedbackType;
    private String sourceSystem;
    private String sourceEventId;
    private String sourceDocumentId;
    private String wmsTransactionId;
    private String batchNo;
    private BigDecimal feedbackQuantity;
    private String unitCode;
    private String feedbackStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime occurredAt;
    private String submittedByType;
    private String submittedById;
    private String feedbackSnapshot;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFeedbackCode() { return feedbackCode; }
    public void setFeedbackCode(String feedbackCode) { this.feedbackCode = feedbackCode; }
    public Long getOutsourcingOrderId() { return outsourcingOrderId; }
    public void setOutsourcingOrderId(Long outsourcingOrderId) { this.outsourcingOrderId = outsourcingOrderId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }
    public String getMaterialCodeSnapshot() { return materialCodeSnapshot; }
    public void setMaterialCodeSnapshot(String materialCodeSnapshot) { this.materialCodeSnapshot = materialCodeSnapshot; }
    public String getFeedbackType() { return feedbackType; }
    public void setFeedbackType(String feedbackType) { this.feedbackType = feedbackType; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
    public String getSourceDocumentId() { return sourceDocumentId; }
    public void setSourceDocumentId(String sourceDocumentId) { this.sourceDocumentId = sourceDocumentId; }
    public String getWmsTransactionId() { return wmsTransactionId; }
    public void setWmsTransactionId(String wmsTransactionId) { this.wmsTransactionId = wmsTransactionId; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    public BigDecimal getFeedbackQuantity() { return feedbackQuantity; }
    public void setFeedbackQuantity(BigDecimal feedbackQuantity) { this.feedbackQuantity = feedbackQuantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getFeedbackStatus() { return feedbackStatus; }
    public void setFeedbackStatus(String feedbackStatus) { this.feedbackStatus = feedbackStatus; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime occurredAt) { this.occurredAt = occurredAt; }
    public String getSubmittedByType() { return submittedByType; }
    public void setSubmittedByType(String submittedByType) { this.submittedByType = submittedByType; }
    public String getSubmittedById() { return submittedById; }
    public void setSubmittedById(String submittedById) { this.submittedById = submittedById; }
    public String getFeedbackSnapshot() { return feedbackSnapshot; }
    public void setFeedbackSnapshot(String feedbackSnapshot) { this.feedbackSnapshot = feedbackSnapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
