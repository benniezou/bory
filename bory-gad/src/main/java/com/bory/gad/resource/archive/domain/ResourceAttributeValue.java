package com.bory.gad.resource.archive.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * GAD办公资源动态属性值（gad_resource_attribute_value）。
 */
@TableName("gad_resource_attribute_value")
public class ResourceAttributeValue implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("resource_id")
    private Long resourceId;

    @TableField("field_code")
    private String fieldCode;

    @TableField("field_type")
    private String fieldType;

    @TableField("value_text")
    private String valueText;

    @TableField("value_number")
    private BigDecimal valueNumber;

    @TableField("value_date")
    private LocalDate valueDate;

    @TableField("value_datetime")
    private LocalDateTime valueDatetime;

    @TableField("value_boolean")
    private Integer valueBoolean;

    @TableField("value_json")
    private String valueJson;

    @TableField("definition_snapshot")
    private String definitionSnapshot;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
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
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
