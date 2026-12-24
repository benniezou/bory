package com.bory.qms.noncon.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 手工登记不合格单 */
public class NcrCreateDTO
{
    @NotBlank(message = "来源类型必填")
    private String sourceType;

    @NotNull(message = "物料必填")
    private Long materialId;
    private String materialCodeSnapshot;
    private String materialNameSnapshot;
    private Long supplierId;
    private Long productionOrderId;
    private String batchNo;
    private BigDecimal affectedQty;

    @NotNull(message = "不合格数量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "不合格数量必须大于 0")
    private BigDecimal defectQty;

    private String defectLevel;
    private String defectDescription;
    private String rootCauseCategory;
    private String responsibleType;
    private Long responsibleId;
    private Boolean holdRequired;
    private String holdScope;
    private String inventoryRefType;
    private Long inventoryRefId;
    private Long warehouseId;
    private Long locationId;
    private BigDecimal holdQty;

    public String getSourceType() { return sourceType; }
    public void setSourceType(String v) { this.sourceType = v; }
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
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String v) { this.batchNo = v; }
    public BigDecimal getAffectedQty() { return affectedQty; }
    public void setAffectedQty(BigDecimal v) { this.affectedQty = v; }
    public BigDecimal getDefectQty() { return defectQty; }
    public void setDefectQty(BigDecimal v) { this.defectQty = v; }
    public String getDefectLevel() { return defectLevel; }
    public void setDefectLevel(String v) { this.defectLevel = v; }
    public String getDefectDescription() { return defectDescription; }
    public void setDefectDescription(String v) { this.defectDescription = v; }
    public String getRootCauseCategory() { return rootCauseCategory; }
    public void setRootCauseCategory(String v) { this.rootCauseCategory = v; }
    public String getResponsibleType() { return responsibleType; }
    public void setResponsibleType(String v) { this.responsibleType = v; }
    public Long getResponsibleId() { return responsibleId; }
    public void setResponsibleId(Long v) { this.responsibleId = v; }
    public Boolean getHoldRequired() { return holdRequired; }
    public void setHoldRequired(Boolean v) { this.holdRequired = v; }
    public String getHoldScope() { return holdScope; }
    public void setHoldScope(String v) { this.holdScope = v; }
    public String getInventoryRefType() { return inventoryRefType; }
    public void setInventoryRefType(String v) { this.inventoryRefType = v; }
    public Long getInventoryRefId() { return inventoryRefId; }
    public void setInventoryRefId(Long v) { this.inventoryRefId = v; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long v) { this.warehouseId = v; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long v) { this.locationId = v; }
    public BigDecimal getHoldQty() { return holdQty; }
    public void setHoldQty(BigDecimal v) { this.holdQty = v; }
}
