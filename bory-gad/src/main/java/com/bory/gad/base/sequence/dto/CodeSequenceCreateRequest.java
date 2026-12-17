package com.bory.gad.base.sequence.dto;

/** 编码流水新增请求。 */
public class CodeSequenceCreateRequest {

    private String sequenceKey;

    private String sequenceScope;

    private Long companyId;

    private String codePrefix;

    private Integer stepValue;

    private Long currentValue;

    public String getSequenceKey() { return sequenceKey; }
    public void setSequenceKey(String sequenceKey) { this.sequenceKey = sequenceKey; }
    public String getSequenceScope() { return sequenceScope; }
    public void setSequenceScope(String sequenceScope) { this.sequenceScope = sequenceScope; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCodePrefix() { return codePrefix; }
    public void setCodePrefix(String codePrefix) { this.codePrefix = codePrefix; }
    public Integer getStepValue() { return stepValue; }
    public void setStepValue(Integer stepValue) { this.stepValue = stepValue; }
    public Long getCurrentValue() { return currentValue; }
    public void setCurrentValue(Long currentValue) { this.currentValue = currentValue; }
}
