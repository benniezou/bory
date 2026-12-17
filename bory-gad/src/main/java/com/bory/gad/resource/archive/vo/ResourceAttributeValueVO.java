package com.bory.gad.resource.archive.vo;

/** 资源动态属性值视图。 */
public class ResourceAttributeValueVO {

    private String id;

    private String resourceId;

    private String fieldCode;

    private String fieldType;

    private String valueText;

    private String valueNumber;

    private String valueDate;

    private String valueDatetime;

    private Integer valueBoolean;

    private String valueJson;

    private String definitionSnapshot;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getFieldCode() { return fieldCode; }
    public void setFieldCode(String fieldCode) { this.fieldCode = fieldCode; }
    public String getFieldType() { return fieldType; }
    public void setFieldType(String fieldType) { this.fieldType = fieldType; }
    public String getValueText() { return valueText; }
    public void setValueText(String valueText) { this.valueText = valueText; }
    public String getValueNumber() { return valueNumber; }
    public void setValueNumber(String valueNumber) { this.valueNumber = valueNumber; }
    public String getValueDate() { return valueDate; }
    public void setValueDate(String valueDate) { this.valueDate = valueDate; }
    public String getValueDatetime() { return valueDatetime; }
    public void setValueDatetime(String valueDatetime) { this.valueDatetime = valueDatetime; }
    public Integer getValueBoolean() { return valueBoolean; }
    public void setValueBoolean(Integer valueBoolean) { this.valueBoolean = valueBoolean; }
    public String getValueJson() { return valueJson; }
    public void setValueJson(String valueJson) { this.valueJson = valueJson; }
    public String getDefinitionSnapshot() { return definitionSnapshot; }
    public void setDefinitionSnapshot(String definitionSnapshot) { this.definitionSnapshot = definitionSnapshot; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
