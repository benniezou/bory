package com.bory.gad.base.sequence.dto;

/** 编码流水修改请求：仅允许调整编码前缀与递增步长，流水键/范围/公司/当前值不可改。 */
public class CodeSequenceUpdateRequest {

    private String codePrefix;

    private Integer stepValue;

    private Integer versionNo;

    public String getCodePrefix() { return codePrefix; }
    public void setCodePrefix(String codePrefix) { this.codePrefix = codePrefix; }
    public Integer getStepValue() { return stepValue; }
    public void setStepValue(Integer stepValue) { this.stepValue = stepValue; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
}
