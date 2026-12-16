package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 验收明细（表 gad_receipt_line）。
 *
 * <p>数量等式（用户口径 2，服务端强校验）：{@code qualified_qty + unqualified_qty = received_qty}，
 * 不等即拒绝；{@code excess_qty} 单列且<b>不计入 purchased</b>（02.1.6 §11.3 A2）。
 *
 * <p>{@code return_type} 区分两种退货：验收不合格走 {@code ACCEPTANCE_RETURN}（不动库存），
 * 已入库后退供应商是 {@code STOCK_RETURN}，属库存退库切片，<b>本切片写入一律拒绝</b>（02.1.7 §11.2 K7）。
 *
 * <p>表无 company_id / del_flag：租户隔离必须经主表 gad_receipt 关联，
 * 逻辑删除只发生在单头（02.5.3.7 历史保留）。
 */
@TableName("gad_receipt_line")
public class AcceptanceLine implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String RETURN_NONE = "NONE";

    public static final String RETURN_ACCEPTANCE = "ACCEPTANCE_RETURN";

    public static final String RETURN_STOCK = "STOCK_RETURN";

    public static final String LINE_PENDING = "PENDING";

    public static final String LINE_ACCEPTED = "ACCEPTED";

    public static final String LINE_REJECTED = "REJECTED";

    public static final String LINE_PARTIAL = "PARTIAL";

    public static final String LINE_CANCELLED = "CANCELLED";

    public static final String DISPOSITION_WAREHOUSE = "WAREHOUSE";

    public static final String DISPOSITION_DIRECT = "DIRECT_DELIVERY";

    public static final String DISPOSITION_REJECTED = "REJECTED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("receipt_id")
    private Long receiptId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("request_line_id")
    private Long requestLineId;

    @TableField("arrival_item_id")
    private Long arrivalItemId;

    @TableField("execution_item_id")
    private Long executionItemId;

    @TableField("task_id")
    private Long taskId;

    @TableField("purchase_order_line_id")
    private Long purchaseOrderLineId;

    @TableField("item_id")
    private Long itemId;

    @TableField("item_code_snapshot")
    private String itemCodeSnapshot;

    @TableField("item_name_snapshot")
    private String itemNameSnapshot;

    @TableField("unit_code")
    private String unitCode;

    @TableField("ordered_qty")
    private BigDecimal orderedQty;

    @TableField("received_qty")
    private BigDecimal receivedQty;

    @TableField("accepted_qty")
    private BigDecimal acceptedQty;

    @TableField("rejected_qty")
    private BigDecimal rejectedQty;

    @TableField("qualified_qty")
    private BigDecimal qualifiedQty;

    @TableField("unqualified_qty")
    private BigDecimal unqualifiedQty;

    @TableField("excess_qty")
    private BigDecimal excessQty;

    @TableField("return_type")
    private String returnType;

    @TableField("line_status")
    private String lineStatus;

    @TableField("inventory_qty")
    private BigDecimal inventoryQty;

    @TableField("direct_delivery_qty")
    private BigDecimal directDeliveryQty;

    @TableField("unit_price")
    private BigDecimal unitPrice;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("lot_no")
    private String lotNo;

    @TableField("quality_result")
    private String qualityResult;

    @TableField("disposition")
    private String disposition;

    @TableField("target_location_id")
    private Long targetLocationId;

    @TableField("delivery_employee_id")
    private Long deliveryEmployeeId;

    @TableField("delivery_dept_id")
    private Long deliveryDeptId;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getReceiptId() { return receiptId; }
    public void setReceiptId(Long receiptId) { this.receiptId = receiptId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getRequestLineId() { return requestLineId; }
    public void setRequestLineId(Long requestLineId) { this.requestLineId = requestLineId; }
    public Long getArrivalItemId() { return arrivalItemId; }
    public void setArrivalItemId(Long arrivalItemId) { this.arrivalItemId = arrivalItemId; }
    public Long getExecutionItemId() { return executionItemId; }
    public void setExecutionItemId(Long executionItemId) { this.executionItemId = executionItemId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getPurchaseOrderLineId() { return purchaseOrderLineId; }
    public void setPurchaseOrderLineId(Long purchaseOrderLineId) { this.purchaseOrderLineId = purchaseOrderLineId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getItemCodeSnapshot() { return itemCodeSnapshot; }
    public void setItemCodeSnapshot(String itemCodeSnapshot) { this.itemCodeSnapshot = itemCodeSnapshot; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getOrderedQty() { return orderedQty; }
    public void setOrderedQty(BigDecimal orderedQty) { this.orderedQty = orderedQty; }
    public BigDecimal getReceivedQty() { return receivedQty; }
    public void setReceivedQty(BigDecimal receivedQty) { this.receivedQty = receivedQty; }
    public BigDecimal getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(BigDecimal acceptedQty) { this.acceptedQty = acceptedQty; }
    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal rejectedQty) { this.rejectedQty = rejectedQty; }
    public BigDecimal getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(BigDecimal qualifiedQty) { this.qualifiedQty = qualifiedQty; }
    public BigDecimal getUnqualifiedQty() { return unqualifiedQty; }
    public void setUnqualifiedQty(BigDecimal unqualifiedQty) { this.unqualifiedQty = unqualifiedQty; }
    public BigDecimal getExcessQty() { return excessQty; }
    public void setExcessQty(BigDecimal excessQty) { this.excessQty = excessQty; }
    public String getReturnType() { return returnType; }
    public void setReturnType(String returnType) { this.returnType = returnType; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public BigDecimal getInventoryQty() { return inventoryQty; }
    public void setInventoryQty(BigDecimal inventoryQty) { this.inventoryQty = inventoryQty; }
    public BigDecimal getDirectDeliveryQty() { return directDeliveryQty; }
    public void setDirectDeliveryQty(BigDecimal directDeliveryQty) { this.directDeliveryQty = directDeliveryQty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getQualityResult() { return qualityResult; }
    public void setQualityResult(String qualityResult) { this.qualityResult = qualityResult; }
    public String getDisposition() { return disposition; }
    public void setDisposition(String disposition) { this.disposition = disposition; }
    public Long getTargetLocationId() { return targetLocationId; }
    public void setTargetLocationId(Long targetLocationId) { this.targetLocationId = targetLocationId; }
    public Long getDeliveryEmployeeId() { return deliveryEmployeeId; }
    public void setDeliveryEmployeeId(Long deliveryEmployeeId) { this.deliveryEmployeeId = deliveryEmployeeId; }
    public Long getDeliveryDeptId() { return deliveryDeptId; }
    public void setDeliveryDeptId(Long deliveryDeptId) { this.deliveryDeptId = deliveryDeptId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
