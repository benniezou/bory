package com.bory.gad.base.sequence.vo;

/** 编码流水视图。 */
public class CodeSequenceVO {

    private String id;

    private String sequenceKey;

    private String sequenceScope;

    private String companyId;

    private String codePrefix;

    private Long currentValue;

    private Integer stepValue;

    private Integer versionNo;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSequenceKey() { return sequenceKey; }
    public void setSequenceKey(String sequenceKey) { this.sequenceKey = sequenceKey; }
    public String getSequenceScope() { return sequenceScope; }
    public void setSequenceScope(String sequenceScope) { this.sequenceScope = sequenceScope; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCodePrefix() { return codePrefix; }
    public void setCodePrefix(String codePrefix) { this.codePrefix = codePrefix; }
    public Long getCurrentValue() { return currentValue; }
    public void setCurrentValue(Long currentValue) { this.currentValue = currentValue; }
    public Integer getStepValue() { return stepValue; }
    public void setStepValue(Integer stepValue) { this.stepValue = stepValue; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
