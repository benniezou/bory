package com.bory.qms.hold.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 质量冻结创建 */
public class HoldCreateDTO
{
    private Long ncrId;

    @NotBlank(message = "冻结范围必填")
    @Pattern(regexp = "LOT|DEFECT_QTY|SELECTED_QTY", message = "冻结范围非法")
    private String holdScope;

    @NotBlank(message = "库存对象类型必填")
    @Pattern(regexp = "RECEIPT_LINE|INVENTORY_LOT|WIP_LOT|FINISHED_LOT|OTHER", message = "库存对象类型非法")
    private String inventoryRefType;
    private Long inventoryRefId;
    private Long materialId;
    private String batchNo;
    private Long warehouseId;
    private Long locationId;

    @NotNull(message = "冻结数量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "冻结数量必须大于 0")
    private BigDecimal holdQty;

    private String holdReason;

    public Long getNcrId() { return ncrId; }
    public void setNcrId(Long v) { this.ncrId = v; }
    public String getHoldScope() { return holdScope; }
    public void setHoldScope(String v) { this.holdScope = v; }
    public String getInventoryRefType() { return inventoryRefType; }
    public void setInventoryRefType(String v) { this.inventoryRefType = v; }
    public Long getInventoryRefId() { return inventoryRefId; }
    public void setInventoryRefId(Long v) { this.inventoryRefId = v; }
    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long v) { this.materialId = v; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String v) { this.batchNo = v; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long v) { this.warehouseId = v; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long v) { this.locationId = v; }
    public BigDecimal getHoldQty() { return holdQty; }
    public void setHoldQty(BigDecimal v) { this.holdQty = v; }
    public String getHoldReason() { return holdReason; }
    public void setHoldReason(String v) { this.holdReason = v; }
}
