package com.bory.eam.inspection.dto;

import java.math.BigDecimal;
import java.util.List;

/** 巡检标准项次输入（标准内联维护，7 种类型）。 */
public class InspStandardItemInput {

    private Long itemId;
    private String itemName;
    private String itemType;
    private Integer required;
    private Integer requirePhoto;
    private Integer sortNo;
    private Integer maxLength;
    private Integer maxCount;
    private String unit;
    private Integer precision;
    private BigDecimal minValue;
    private BigDecimal maxValue;
    private String trueLabel;
    private String falseLabel;
    private List<InspStandardOptionInput> options;

    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public Integer getRequired() { return required; }
    public void setRequired(Integer required) { this.required = required; }
    public Integer getRequirePhoto() { return requirePhoto; }
    public void setRequirePhoto(Integer requirePhoto) { this.requirePhoto = requirePhoto; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
    public Integer getMaxLength() { return maxLength; }
    public void setMaxLength(Integer maxLength) { this.maxLength = maxLength; }
    public Integer getMaxCount() { return maxCount; }
    public void setMaxCount(Integer maxCount) { this.maxCount = maxCount; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public Integer getPrecision() { return precision; }
    public void setPrecision(Integer precision) { this.precision = precision; }
    public BigDecimal getMinValue() { return minValue; }
    public void setMinValue(BigDecimal minValue) { this.minValue = minValue; }
    public BigDecimal getMaxValue() { return maxValue; }
    public void setMaxValue(BigDecimal maxValue) { this.maxValue = maxValue; }
    public String getTrueLabel() { return trueLabel; }
    public void setTrueLabel(String trueLabel) { this.trueLabel = trueLabel; }
    public String getFalseLabel() { return falseLabel; }
    public void setFalseLabel(String falseLabel) { this.falseLabel = falseLabel; }
    public List<InspStandardOptionInput> getOptions() { return options; }
    public void setOptions(List<InspStandardOptionInput> options) { this.options = options; }
}
