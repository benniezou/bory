package com.bory.gad.purchase.vo;

/** 采购任务明细出参（ID/数量字符串化）。 */
public class PurchaseTaskItemVO {

    private String id;

    private String taskId;

    private String requestLineId;

    private String itemId;

    private String itemCodeSnapshot;

    private String itemNameSnapshot;

    private String specificationSnapshot;

    private String unitCode;

    private String stockUnitCode;

    private String conversionFactor;

    private String requestedQty;

    private String assignedQty;

    /** 已执行数量（CONFIRMED+REVERSED 净额，派生） */
    private String executedQty;

    private String lineStatus;

    private String cancelReason;

    private String remark;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getRequestLineId() { return requestLineId; }
    public void setRequestLineId(String requestLineId) { this.requestLineId = requestLineId; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCodeSnapshot() { return itemCodeSnapshot; }
    public void setItemCodeSnapshot(String itemCodeSnapshot) { this.itemCodeSnapshot = itemCodeSnapshot; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public String getSpecificationSnapshot() { return specificationSnapshot; }
    public void setSpecificationSnapshot(String specificationSnapshot) { this.specificationSnapshot = specificationSnapshot; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getStockUnitCode() { return stockUnitCode; }
    public void setStockUnitCode(String stockUnitCode) { this.stockUnitCode = stockUnitCode; }
    public String getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(String conversionFactor) { this.conversionFactor = conversionFactor; }
    public String getRequestedQty() { return requestedQty; }
    public void setRequestedQty(String requestedQty) { this.requestedQty = requestedQty; }
    public String getAssignedQty() { return assignedQty; }
    public void setAssignedQty(String assignedQty) { this.assignedQty = assignedQty; }
    public String getExecutedQty() { return executedQty; }
    public void setExecutedQty(String executedQty) { this.executedQty = executedQty; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
