package com.bory.qms.inspection.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** 缺陷登记 */
public class DefectEntryDTO
{
    @NotNull(message = "执行单ID必填")
    private Long orderId;

    private Long taskItemId;
    private Long inspectionResultId;

    @NotNull(message = "缺陷代码必填")
    private Long defectCodeId;

    @NotNull(message = "缺陷数量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "缺陷数量必须大于 0")
    private BigDecimal defectQty;

    private String description;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long v) { this.orderId = v; }
    public Long getTaskItemId() { return taskItemId; }
    public void setTaskItemId(Long v) { this.taskItemId = v; }
    public Long getInspectionResultId() { return inspectionResultId; }
    public void setInspectionResultId(Long v) { this.inspectionResultId = v; }
    public Long getDefectCodeId() { return defectCodeId; }
    public void setDefectCodeId(Long v) { this.defectCodeId = v; }
    public BigDecimal getDefectQty() { return defectQty; }
    public void setDefectQty(BigDecimal v) { this.defectQty = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { this.description = v; }
}
