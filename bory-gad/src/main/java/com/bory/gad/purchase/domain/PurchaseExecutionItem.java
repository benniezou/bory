package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 采购执行明细（表 gad_purchase_execution_item）。
 *
 * <p>红冲单明细以负数落库（purchased_qty / amount 同取负），参与净额汇总；
 * 请购明细强制锚定（request_line_id NOT NULL），库存单位数量按换算系数派生。
 */
@TableName("gad_purchase_execution_item")
public class PurchaseExecutionItem implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String LINE_STOCK = "STOCK";

    public static final String LINE_DELIVERY = "DELIVERY";

    public static final String LINE_NON_STOCK = "NON_STOCK";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("execution_id")
    private Long executionId;

    @TableField("task_item_id")
    private Long taskItemId;

    @TableField("request_line_id")
    private Long requestLineId;

    @TableField("item_id")
    private Long itemId;

    @TableField("item_code_snapshot")
    private String itemCodeSnapshot;

    @TableField("item_name_snapshot")
    private String itemNameSnapshot;

    @TableField("specification_snapshot")
    private String specificationSnapshot;

    @TableField("unit_code")
    private String unitCode;

    @TableField("stock_unit_code")
    private String stockUnitCode;

    @TableField("conversion_factor")
    private BigDecimal conversionFactor;

    @TableField("purchased_qty")
    private BigDecimal purchasedQty;

    @TableField("stock_qty")
    private BigDecimal stockQty;

    @TableField("unit_price")
    private BigDecimal unitPrice;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("supplier_item_code")
    private String supplierItemCode;

    @TableField("line_type")
    private String lineType;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getExecutionId() { return executionId; }
    public void setExecutionId(Long executionId) { this.executionId = executionId; }
    public Long getTaskItemId() { return taskItemId; }
    public void setTaskItemId(Long taskItemId) { this.taskItemId = taskItemId; }
    public Long getRequestLineId() { return requestLineId; }
    public void setRequestLineId(Long requestLineId) { this.requestLineId = requestLineId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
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
    public BigDecimal getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(BigDecimal conversionFactor) { this.conversionFactor = conversionFactor; }
    public BigDecimal getPurchasedQty() { return purchasedQty; }
    public void setPurchasedQty(BigDecimal purchasedQty) { this.purchasedQty = purchasedQty; }
    public BigDecimal getStockQty() { return stockQty; }
    public void setStockQty(BigDecimal stockQty) { this.stockQty = stockQty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getSupplierItemCode() { return supplierItemCode; }
    public void setSupplierItemCode(String supplierItemCode) { this.supplierItemCode = supplierItemCode; }
    public String getLineType() { return lineType; }
    public void setLineType(String lineType) { this.lineType = lineType; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
