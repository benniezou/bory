package com.bory.gad.base.sequence.vo;

/** 业务编码生成结果视图：code = codePrefix + currentValue（十进制拼接，不补零、不回收）。 */
public class CodeSequenceNextVO {

    private String sequenceKey;

    private String sequenceScope;

    private String companyId;

    private String codePrefix;

    private Long currentValue;

    private Integer stepValue;

    private Integer versionNo;

    private String code;

    private String updatedAt;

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
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
