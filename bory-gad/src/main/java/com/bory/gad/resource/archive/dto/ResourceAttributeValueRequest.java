package com.bory.gad.resource.archive.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 资源动态属性值请求（gad_resource_attribute_value）。 */
public class ResourceAttributeValueRequest {

    private String fieldCode;

    private String fieldType;

    private String valueText;

    private BigDecimal valueNumber;

    private LocalDate valueDate;

    private LocalDateTime valueDatetime;

    private Integer valueBoolean;

    private String valueJson;

    private String definitionSnapshot;

    public String getFieldCode() { return fieldCode; }
    public void setFieldCode(String fieldCode) { this.fieldCode = fieldCode; }
    public String getFieldType() { return fieldType; }
    public void setFieldType(String fieldType) { this.fieldType = fieldType; }
    public String getValueText() { return valueText; }
    public void setValueText(String valueText) { this.valueText = valueText; }
    public BigDecimal getValueNumber() { return valueNumber; }
    public void setValueNumber(BigDecimal valueNumber) { this.valueNumber = valueNumber; }
    public LocalDate getValueDate() { return valueDate; }
    public void setValueDate(LocalDate valueDate) { this.valueDate = valueDate; }
    public LocalDateTime getValueDatetime() { return valueDatetime; }
    public void setValueDatetime(LocalDateTime valueDatetime) { this.valueDatetime = valueDatetime; }
    public Integer getValueBoolean() { return valueBoolean; }
    public void setValueBoolean(Integer valueBoolean) { this.valueBoolean = valueBoolean; }
    public String getValueJson() { return valueJson; }
    public void setValueJson(String valueJson) { this.valueJson = valueJson; }
    public String getDefinitionSnapshot() { return definitionSnapshot; }
    public void setDefinitionSnapshot(String definitionSnapshot) { this.definitionSnapshot = definitionSnapshot; }
}
