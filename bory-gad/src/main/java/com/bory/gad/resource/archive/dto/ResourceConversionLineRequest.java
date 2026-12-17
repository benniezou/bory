package com.bory.gad.resource.archive.dto;

import java.math.BigDecimal;

/** 资源形态转换明细请求（gad_resource_conversion_line）。 */
public class ResourceConversionLineRequest {

    private Integer lineNo;

    private Long sourceResourceId;

    private BigDecimal convertedQty;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getSourceResourceId() { return sourceResourceId; }
    public void setSourceResourceId(Long sourceResourceId) { this.sourceResourceId = sourceResourceId; }
    public BigDecimal getConvertedQty() { return convertedQty; }
    public void setConvertedQty(BigDecimal convertedQty) { this.convertedQty = convertedQty; }
}
