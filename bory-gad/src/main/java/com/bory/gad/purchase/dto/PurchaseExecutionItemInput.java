package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 采购执行明细行输入：金额=数量×单价由服务端计算，快照字段服务端回填。 */
public class PurchaseExecutionItemInput {

    /** 任务明细ID（必填追溯锚点） */
    private Long taskItemId;

    /** 采购数量（采购单位，&gt;0；红冲单由服务端取负） */
    private BigDecimal purchasedQty;

    /** 成交单价（含税，采购单位口径） */
    private BigDecimal unitPrice;

    /** 供应商物品编码 */
    private String supplierItemCode;

    /** STOCK/DELIVERY/NON_STOCK，缺省沿用任务行物品口径 */
    private String lineType;

    private String remark;

    public Long getTaskItemId() { return taskItemId; }
    public void setTaskItemId(Long taskItemId) { this.taskItemId = taskItemId; }
    public BigDecimal getPurchasedQty() { return purchasedQty; }
    public void setPurchasedQty(BigDecimal purchasedQty) { this.purchasedQty = purchasedQty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getSupplierItemCode() { return supplierItemCode; }
    public void setSupplierItemCode(String supplierItemCode) { this.supplierItemCode = supplierItemCode; }
    public String getLineType() { return lineType; }
    public void setLineType(String lineType) { this.lineType = lineType; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
