package com.bory.eam.inspection.dto;

/** 巡检标准单选型项次的选项输入。 */
public class InspStandardOptionInput {

    private String optionLabel;
    private String optionValue;
    private Integer isAbnormal;
    private Integer isDefault;
    private Integer sortNo;

    public String getOptionLabel() { return optionLabel; }
    public void setOptionLabel(String optionLabel) { this.optionLabel = optionLabel; }
    public String getOptionValue() { return optionValue; }
    public void setOptionValue(String optionValue) { this.optionValue = optionValue; }
    public Integer getIsAbnormal() { return isAbnormal; }
    public void setIsAbnormal(Integer isAbnormal) { this.isAbnormal = isAbnormal; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
}
