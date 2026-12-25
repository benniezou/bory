package com.bory.eam.inspection.dto;

import java.math.BigDecimal;

/** 规则判定入参。 */
public class InspRuleInput {

    private String valueJson;
    private String valueText;
    private BigDecimal numericValue;

    public InspRuleInput() {
    }

    public InspRuleInput(String valueJson, String valueText, BigDecimal numericValue) {
        this.valueJson = valueJson;
        this.valueText = valueText;
        this.numericValue = numericValue;
    }

    public String getValueJson() { return valueJson; }
    public void setValueJson(String valueJson) { this.valueJson = valueJson; }
    public String getValueText() { return valueText; }
    public void setValueText(String valueText) { this.valueText = valueText; }
    public BigDecimal getNumericValue() { return numericValue; }
    public void setNumericValue(BigDecimal numericValue) { this.numericValue = numericValue; }
}
