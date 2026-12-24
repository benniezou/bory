package com.bory.dataproc.domain.dto;

import java.util.Map;

/**
 * 字段规则DTO
 *
 * @author bory
 */
public class FieldRuleDTO
{
    /** 源字段名 */
    private String sourceField;

    /** 目标字段名 */
    private String targetField;

    /** 操作类型(NONE/TRANSFORM/FORMULA/MAPPING/FUNCTION) */
    private String operationType;

    /** 转换规则(UPPERCASE/LOWERCASE/TRIM/REPLACE等) */
    private String transformRule;

    /** 字段处理函数ID(dat_field_function.id)，operationType=FUNCTION 时用 */
    private Long functionId;

    /** 是否主键 */
    private Boolean isPrimaryKey;

    /** 映射配置(用于MAPPING类型，JSON格式) */
    private Map<String, String> mappingConfig;

    public String getSourceField() { return sourceField; }
    public void setSourceField(String sourceField) { this.sourceField = sourceField; }
    public String getTargetField() { return targetField; }
    public void setTargetField(String targetField) { this.targetField = targetField; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public String getTransformRule() { return transformRule; }
    public void setTransformRule(String transformRule) { this.transformRule = transformRule; }
    public Long getFunctionId() { return functionId; }
    public void setFunctionId(Long functionId) { this.functionId = functionId; }
    public Boolean getIsPrimaryKey() { return isPrimaryKey; }
    public void setIsPrimaryKey(Boolean isPrimaryKey) { this.isPrimaryKey = isPrimaryKey; }
    public Map<String, String> getMappingConfig() { return mappingConfig; }
    public void setMappingConfig(Map<String, String> mappingConfig) { this.mappingConfig = mappingConfig; }
}
