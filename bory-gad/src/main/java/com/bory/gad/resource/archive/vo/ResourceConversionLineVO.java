package com.bory.gad.resource.archive.vo;

/** 资源形态转换明细视图。 */
public class ResourceConversionLineVO {

    private String id;

    private String conversionId;

    private Integer lineNo;

    private String sourceResourceId;

    private String targetResourceId;

    private String convertedQty;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getConversionId() { return conversionId; }
    public void setConversionId(String conversionId) { this.conversionId = conversionId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getSourceResourceId() { return sourceResourceId; }
    public void setSourceResourceId(String sourceResourceId) { this.sourceResourceId = sourceResourceId; }
    public String getTargetResourceId() { return targetResourceId; }
    public void setTargetResourceId(String targetResourceId) { this.targetResourceId = targetResourceId; }
    public String getConvertedQty() { return convertedQty; }
    public void setConvertedQty(String convertedQty) { this.convertedQty = convertedQty; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
