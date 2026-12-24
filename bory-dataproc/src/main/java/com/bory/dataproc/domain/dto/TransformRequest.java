package com.bory.dataproc.domain.dto;

import java.util.List;
import java.util.Map;

/**
 * 转换请求DTO
 *
 * @author bory
 */
public class TransformRequest
{
    /** 字段映射配置ID */
    private Long mappingId;

    /** 采样数量(预览时使用) */
    private Integer sampleSize;

    /** 源数据(用于测试转换) */
    private Map<String, Object> sourceData;

    /** 向导未保存时直接传入的字段规则(临时预览) */
    private List<FieldRuleDTO> rules;

    public Long getMappingId() { return mappingId; }
    public void setMappingId(Long mappingId) { this.mappingId = mappingId; }
    public Integer getSampleSize() { return sampleSize; }
    public void setSampleSize(Integer sampleSize) { this.sampleSize = sampleSize; }
    public Map<String, Object> getSourceData() { return sourceData; }
    public void setSourceData(Map<String, Object> sourceData) { this.sourceData = sourceData; }
    public List<FieldRuleDTO> getRules() { return rules; }
    public void setRules(List<FieldRuleDTO> rules) { this.rules = rules; }
}
