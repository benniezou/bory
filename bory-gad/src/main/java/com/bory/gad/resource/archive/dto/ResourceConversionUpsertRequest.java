package com.bory.gad.resource.archive.dto;

import java.math.BigDecimal;
import java.util.List;

/** 资源形态转换单新增/修改请求（gad_resource_conversion）。 */
public class ResourceConversionUpsertRequest {

    private Long id;

    private Long companyId;

    private Long sourceResourceId;

    /** INDIVIDUAL/BATCH/SHARED */
    private String sourceMode;

    /** INDIVIDUAL/BATCH/SHARED，且不得与来源形态相同 */
    private String targetMode;

    private BigDecimal sourceQty;

    private BigDecimal targetQty;

    private String conversionReason;

    /** 转换明细（可选；修改时非空则整单替换） */
    private List<ResourceConversionLineRequest> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSourceResourceId() { return sourceResourceId; }
    public void setSourceResourceId(Long sourceResourceId) { this.sourceResourceId = sourceResourceId; }
    public String getSourceMode() { return sourceMode; }
    public void setSourceMode(String sourceMode) { this.sourceMode = sourceMode; }
    public String getTargetMode() { return targetMode; }
    public void setTargetMode(String targetMode) { this.targetMode = targetMode; }
    public BigDecimal getSourceQty() { return sourceQty; }
    public void setSourceQty(BigDecimal sourceQty) { this.sourceQty = sourceQty; }
    public BigDecimal getTargetQty() { return targetQty; }
    public void setTargetQty(BigDecimal targetQty) { this.targetQty = targetQty; }
    public String getConversionReason() { return conversionReason; }
    public void setConversionReason(String conversionReason) { this.conversionReason = conversionReason; }
    public List<ResourceConversionLineRequest> getLines() { return lines; }
    public void setLines(List<ResourceConversionLineRequest> lines) { this.lines = lines; }
}
