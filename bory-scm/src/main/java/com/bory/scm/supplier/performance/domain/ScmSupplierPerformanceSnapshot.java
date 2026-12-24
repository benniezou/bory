package com.bory.scm.supplier.performance.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_supplier_performance_snapshot")
public class ScmSupplierPerformanceSnapshot
{
    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long assessmentId;
    private String collectionBatchId;
    private String metricCode;
    private String sourceSystem;
    private String sourceReferenceType;
    private String sourceReferenceId;
    private String sourceVersion;
    private String sourceEventId;
    private Integer includedFlag;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String exclusionReason;
    private BigDecimal rawValue;
    private BigDecimal normalizedValue;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String snapshotData;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime collectedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAssessmentId() { return assessmentId; }
    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }
    public String getCollectionBatchId() { return collectionBatchId; }
    public void setCollectionBatchId(String collectionBatchId) { this.collectionBatchId = collectionBatchId; }
    public String getMetricCode() { return metricCode; }
    public void setMetricCode(String metricCode) { this.metricCode = metricCode; }
    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public String getSourceReferenceType() { return sourceReferenceType; }
    public void setSourceReferenceType(String sourceReferenceType) { this.sourceReferenceType = sourceReferenceType; }
    public String getSourceReferenceId() { return sourceReferenceId; }
    public void setSourceReferenceId(String sourceReferenceId) { this.sourceReferenceId = sourceReferenceId; }
    public String getSourceVersion() { return sourceVersion; }
    public void setSourceVersion(String sourceVersion) { this.sourceVersion = sourceVersion; }
    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
    public Integer getIncludedFlag() { return includedFlag; }
    public void setIncludedFlag(Integer includedFlag) { this.includedFlag = includedFlag; }
    public String getExclusionReason() { return exclusionReason; }
    public void setExclusionReason(String exclusionReason) { this.exclusionReason = exclusionReason; }
    public BigDecimal getRawValue() { return rawValue; }
    public void setRawValue(BigDecimal rawValue) { this.rawValue = rawValue; }
    public BigDecimal getNormalizedValue() { return normalizedValue; }
    public void setNormalizedValue(BigDecimal normalizedValue) { this.normalizedValue = normalizedValue; }
    public String getSnapshotData() { return snapshotData; }
    public void setSnapshotData(String snapshotData) { this.snapshotData = snapshotData; }
    public LocalDateTime getCollectedAt() { return collectedAt; }
    public void setCollectedAt(LocalDateTime collectedAt) { this.collectedAt = collectedAt; }
}
