package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 行政采购申请明细（表 gad_purchase_request_line，GAD-02.1.3 §2.2）。
 *
 * <p>数量链按明细行（detail_id）追踪，不按物品汇总（F3）：
 * requested / approved / assigned / purchased / stocked / received / ordered / delivered / cancelled 各自独立。
 * 请购切片只写 requested 与 cancelled；assigned/purchased/stocked/received/ordered/delivered
 * 由任务、执行、入库等后续单据经 Mapper 裸 SQL 回写（WHERE 必带 company_id）。
 *
 * <p>物品快照列（item_code/name/specification/category/item_type/inventory/quality_control）
 * 建立行时从物品档案带入并冻结；物品停用后历史单据仍显示原快照（F5）。
 *
 * <p>本表没有 company_id / version_no / del_flag：归属公司经 request_id 关联主单判定，
 * 行随主单草稿整删整建，因此实体不加 @Version / @TableLogic。
 */
@TableName("gad_purchase_request_line")
public class RequisitionLine implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("request_id")
    private Long requestId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("item_id")
    private Long itemId;

    @TableField("item_code_snapshot")
    private String itemCodeSnapshot;

    @TableField("item_name_snapshot")
    private String itemNameSnapshot;

    @TableField("category_id")
    private Long categoryId;

    @TableField("category_name_snapshot")
    private String categoryNameSnapshot;

    @TableField("item_type_snapshot")
    private String itemTypeSnapshot;

    @TableField("inventory_control_snapshot")
    private Integer inventoryControlSnapshot;

    @TableField("quality_control_snapshot")
    private Integer qualityControlSnapshot;

    @TableField("need_review")
    private String needReview;

    /** STOCK/DELIVERY/NON_STOCK */
    @TableField("line_type")
    private String lineType;

    @TableField("stock_unit_code")
    private String stockUnitCode;

    @TableField("conversion_factor")
    private BigDecimal conversionFactor;

    @TableField("specification_snapshot")
    private String specificationSnapshot;

    @TableField("unit_code")
    private String unitCode;

    @TableField("requested_qty")
    private BigDecimal requestedQty;

    @TableField("approved_qty")
    private BigDecimal approvedQty;

    @TableField("assigned_qty")
    private BigDecimal assignedQty;

    @TableField("purchased_qty")
    private BigDecimal purchasedQty;

    @TableField("estimated_price")
    private BigDecimal estimatedPrice;

    @TableField("estimated_amount")
    private BigDecimal estimatedAmount;

    @TableField("preferred_supplier_id")
    private Long preferredSupplierId;

    /** 本行交付地点（02.1.3 G1：必填由提交闸门裁决，默认取主单值带出） */
    @TableField("delivery_location_id")
    private Long deliveryLocationId;

    /** 明细需求日期（D05：默认取主单 required_date，可逐行覆盖） */
    @TableField("required_date")
    private LocalDate requiredDate;

    @TableField("purchase_order_ref")
    private String purchaseOrderRef;

    @TableField("purchase_order_id")
    private Long purchaseOrderId;

    @TableField("ordered_qty")
    private BigDecimal orderedQty;

    @TableField("received_qty")
    private BigDecimal receivedQty;

    @TableField("stocked_qty")
    private BigDecimal stockedQty;

    @TableField("cancelled_qty")
    private BigDecimal cancelledQty;

    @TableField("tax_rate")
    private BigDecimal taxRate;

    @TableField("delivered_qty")
    private BigDecimal deliveredQty;

    /** PENDING/ORDERED/PARTIAL/COMPLETED/CANCELLED */
    @TableField("line_status")
    private String lineStatus;

    /** 派生进度：NONE/PARTIAL/FULL */
    @TableField("delivery_progress")
    private String deliveryProgress;

    @TableField("remark")
    private String remark;

    /** 明细附件引用（D06/G9：fileId 列表 JSON 字符串，随快照保留） */
    @TableField("attachment_ids")
    private String attachmentIds;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getItemCodeSnapshot() { return itemCodeSnapshot; }
    public void setItemCodeSnapshot(String itemCodeSnapshot) { this.itemCodeSnapshot = itemCodeSnapshot; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getCategoryNameSnapshot() { return categoryNameSnapshot; }
    public void setCategoryNameSnapshot(String categoryNameSnapshot) { this.categoryNameSnapshot = categoryNameSnapshot; }
    public String getItemTypeSnapshot() { return itemTypeSnapshot; }
    public void setItemTypeSnapshot(String itemTypeSnapshot) { this.itemTypeSnapshot = itemTypeSnapshot; }
    public Integer getInventoryControlSnapshot() { return inventoryControlSnapshot; }
    public void setInventoryControlSnapshot(Integer inventoryControlSnapshot) { this.inventoryControlSnapshot = inventoryControlSnapshot; }
    public Integer getQualityControlSnapshot() { return qualityControlSnapshot; }
    public void setQualityControlSnapshot(Integer qualityControlSnapshot) { this.qualityControlSnapshot = qualityControlSnapshot; }
    public String getNeedReview() { return needReview; }
    public void setNeedReview(String needReview) { this.needReview = needReview; }
    public String getLineType() { return lineType; }
    public void setLineType(String lineType) { this.lineType = lineType; }
    public String getStockUnitCode() { return stockUnitCode; }
    public void setStockUnitCode(String stockUnitCode) { this.stockUnitCode = stockUnitCode; }
    public BigDecimal getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(BigDecimal conversionFactor) { this.conversionFactor = conversionFactor; }
    public String getSpecificationSnapshot() { return specificationSnapshot; }
    public void setSpecificationSnapshot(String specificationSnapshot) { this.specificationSnapshot = specificationSnapshot; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getRequestedQty() { return requestedQty; }
    public void setRequestedQty(BigDecimal requestedQty) { this.requestedQty = requestedQty; }
    public BigDecimal getApprovedQty() { return approvedQty; }
    public void setApprovedQty(BigDecimal approvedQty) { this.approvedQty = approvedQty; }
    public BigDecimal getAssignedQty() { return assignedQty; }
    public void setAssignedQty(BigDecimal assignedQty) { this.assignedQty = assignedQty; }
    public BigDecimal getPurchasedQty() { return purchasedQty; }
    public void setPurchasedQty(BigDecimal purchasedQty) { this.purchasedQty = purchasedQty; }
    public BigDecimal getEstimatedPrice() { return estimatedPrice; }
    public void setEstimatedPrice(BigDecimal estimatedPrice) { this.estimatedPrice = estimatedPrice; }
    public BigDecimal getEstimatedAmount() { return estimatedAmount; }
    public void setEstimatedAmount(BigDecimal estimatedAmount) { this.estimatedAmount = estimatedAmount; }
    public Long getPreferredSupplierId() { return preferredSupplierId; }
    public void setPreferredSupplierId(Long preferredSupplierId) { this.preferredSupplierId = preferredSupplierId; }
    public Long getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(Long deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public LocalDate getRequiredDate() { return requiredDate; }
    public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }
    public String getPurchaseOrderRef() { return purchaseOrderRef; }
    public void setPurchaseOrderRef(String purchaseOrderRef) { this.purchaseOrderRef = purchaseOrderRef; }
    public Long getPurchaseOrderId() { return purchaseOrderId; }
    public void setPurchaseOrderId(Long purchaseOrderId) { this.purchaseOrderId = purchaseOrderId; }
    public BigDecimal getOrderedQty() { return orderedQty; }
    public void setOrderedQty(BigDecimal orderedQty) { this.orderedQty = orderedQty; }
    public BigDecimal getReceivedQty() { return receivedQty; }
    public void setReceivedQty(BigDecimal receivedQty) { this.receivedQty = receivedQty; }
    public BigDecimal getStockedQty() { return stockedQty; }
    public void setStockedQty(BigDecimal stockedQty) { this.stockedQty = stockedQty; }
    public BigDecimal getCancelledQty() { return cancelledQty; }
    public void setCancelledQty(BigDecimal cancelledQty) { this.cancelledQty = cancelledQty; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public BigDecimal getDeliveredQty() { return deliveredQty; }
    public void setDeliveredQty(BigDecimal deliveredQty) { this.deliveredQty = deliveredQty; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getDeliveryProgress() { return deliveryProgress; }
    public void setDeliveryProgress(String deliveryProgress) { this.deliveryProgress = deliveryProgress; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getAttachmentIds() { return attachmentIds; }
    public void setAttachmentIds(String attachmentIds) { this.attachmentIds = attachmentIds; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
