package com.bory.gad.purchase.vo;

/** 验收明细出参（GAD-02.1.6 §6.3）。 */
public class AcceptanceLineVO {

    private String id;

    private String receiptId;

    private Integer lineNo;

    private String requestLineId;

    private String arrivalItemId;

    private String executionItemId;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String unitCode;

    private String orderedQty;

    /** 实收数量（= 合格 + 不合格，服务端校验） */
    private String receivedQty;

    private String qualifiedQty;

    private String unqualifiedQty;

    /** 超收数量，不计入已采购 */
    private String excessQty;

    /** NONE/ACCEPTANCE_RETURN/STOCK_RETURN */
    private String returnType;

    private String lineStatus;

    /** 已入库数量 */
    private String inventoryQty;

    /** 可入库余量 = 合格量 − 已入库量 */
    private String inboundableQty;

    private String directDeliveryQty;

    private String unitPrice;

    private String amount;

    private String lotNo;

    private String qualityResult;

    private String disposition;

    private String targetLocationId;

    private String remark;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReceiptId() { return receiptId; }
    public void setReceiptId(String receiptId) { this.receiptId = receiptId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getRequestLineId() { return requestLineId; }
    public void setRequestLineId(String requestLineId) { this.requestLineId = requestLineId; }
    public String getArrivalItemId() { return arrivalItemId; }
    public void setArrivalItemId(String arrivalItemId) { this.arrivalItemId = arrivalItemId; }
    public String getExecutionItemId() { return executionItemId; }
    public void setExecutionItemId(String executionItemId) { this.executionItemId = executionItemId; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getOrderedQty() { return orderedQty; }
    public void setOrderedQty(String orderedQty) { this.orderedQty = orderedQty; }
    public String getReceivedQty() { return receivedQty; }
    public void setReceivedQty(String receivedQty) { this.receivedQty = receivedQty; }
    public String getQualifiedQty() { return qualifiedQty; }
    public void setQualifiedQty(String qualifiedQty) { this.qualifiedQty = qualifiedQty; }
    public String getUnqualifiedQty() { return unqualifiedQty; }
    public void setUnqualifiedQty(String unqualifiedQty) { this.unqualifiedQty = unqualifiedQty; }
    public String getExcessQty() { return excessQty; }
    public void setExcessQty(String excessQty) { this.excessQty = excessQty; }
    public String getReturnType() { return returnType; }
    public void setReturnType(String returnType) { this.returnType = returnType; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getInventoryQty() { return inventoryQty; }
    public void setInventoryQty(String inventoryQty) { this.inventoryQty = inventoryQty; }
    public String getInboundableQty() { return inboundableQty; }
    public void setInboundableQty(String inboundableQty) { this.inboundableQty = inboundableQty; }
    public String getDirectDeliveryQty() { return directDeliveryQty; }
    public void setDirectDeliveryQty(String directDeliveryQty) { this.directDeliveryQty = directDeliveryQty; }
    public String getUnitPrice() { return unitPrice; }
    public void setUnitPrice(String unitPrice) { this.unitPrice = unitPrice; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getQualityResult() { return qualityResult; }
    public void setQualityResult(String qualityResult) { this.qualityResult = qualityResult; }
    public String getDisposition() { return disposition; }
    public void setDisposition(String disposition) { this.disposition = disposition; }
    public String getTargetLocationId() { return targetLocationId; }
    public void setTargetLocationId(String targetLocationId) { this.targetLocationId = targetLocationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
