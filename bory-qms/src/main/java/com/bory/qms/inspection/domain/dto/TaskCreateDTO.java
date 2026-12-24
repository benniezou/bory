package com.bory.qms.inspection.domain.dto;

import java.math.BigDecimal;
import java.util.Date;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 检验任务创建 */
public class TaskCreateDTO
{
    @NotBlank(message = "检验类型必填")
    @Pattern(regexp = "IQC|FAI|IPQC|OPQC|FQC|OQC", message = "检验类型非法")
    private String inspectionType;

    @NotBlank(message = "来源类型必填")
    private String sourceType;
    private Long sourceId;
    private Long sourceLineId;
    private String sourceNoSnapshot;
    private Long companyId;
    private Long siteId;
    private Long materialId;
    private String materialCodeSnapshot;
    private String materialNameSnapshot;
    private Long supplierId;
    private Long productionOrderId;
    private Long productionOperationId;
    private Long equipmentId;
    private Long warehouseId;
    private Long locationId;
    private String batchNo;

    @NotNull(message = "待检批量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "待检批量必须大于 0")
    private BigDecimal lotQty;

    private Long planId;
    private String priority;
    private Date plannedAt;
    private Date dueAt;
    private Long assignedTo;
    private Boolean autoHoldOnFail;

    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String v) { this.inspectionType = v; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String v) { this.sourceType = v; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long v) { this.sourceId = v; }
    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long v) { this.sourceLineId = v; }
    public String getSourceNoSnapshot() { return sourceNoSnapshot; }
    public void setSourceNoSnapshot(String v) { this.sourceNoSnapshot = v; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long v) { this.companyId = v; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long v) { this.siteId = v; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long v) { this.materialId = v; }
    public String getMaterialCodeSnapshot() { return materialCodeSnapshot; }
    public void setMaterialCodeSnapshot(String v) { this.materialCodeSnapshot = v; }
    public String getMaterialNameSnapshot() { return materialNameSnapshot; }
    public void setMaterialNameSnapshot(String v) { this.materialNameSnapshot = v; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long v) { this.supplierId = v; }
    public Long getProductionOrderId() { return productionOrderId; }
    public void setProductionOrderId(Long v) { this.productionOrderId = v; }
    public Long getProductionOperationId() { return productionOperationId; }
    public void setProductionOperationId(Long v) { this.productionOperationId = v; }
    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long v) { this.equipmentId = v; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long v) { this.warehouseId = v; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long v) { this.locationId = v; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String v) { this.batchNo = v; }
    public BigDecimal getLotQty() { return lotQty; }
    public void setLotQty(BigDecimal v) { this.lotQty = v; }
    public Long getPlanId() { return planId; }
    public void setPlanId(Long v) { this.planId = v; }
    public String getPriority() { return priority; }
    public void setPriority(String v) { this.priority = v; }
    public Date getPlannedAt() { return plannedAt; }
    public void setPlannedAt(Date v) { this.plannedAt = v; }
    public Date getDueAt() { return dueAt; }
    public void setDueAt(Date v) { this.dueAt = v; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long v) { this.assignedTo = v; }
    public Boolean getAutoHoldOnFail() { return autoHoldOnFail; }
    public void setAutoHoldOnFail(Boolean v) { this.autoHoldOnFail = v; }
}
