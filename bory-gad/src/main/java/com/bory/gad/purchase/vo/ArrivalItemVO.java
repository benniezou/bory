package com.bory.gad.purchase.vo;

/**
 * 到货明细出参（GAD-02.1.6 §7）。
 *
 * <p>ID 与数量一律字符串化，避免 JS 精度丢失；{@code uninspectedQty} 为服务端派生的未验量，
 * 前端据此限制验收录入上限，不再自行做减法。
 */
public class ArrivalItemVO {

    private String id;

    private String arrivalId;

    private Integer arrivalLineNo;

    private String executionItemId;

    private String requestLineId;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String unitCode;

    private String arrivedQty;

    private String acceptedQty;

    private String unacceptedQty;

    /** 未验量 = 到货量 − 已验收合格 − 已验收不合格 */
    private String uninspectedQty;

    private String lotNo;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getArrivalId() { return arrivalId; }
    public void setArrivalId(String arrivalId) { this.arrivalId = arrivalId; }
    public Integer getArrivalLineNo() { return arrivalLineNo; }
    public void setArrivalLineNo(Integer arrivalLineNo) { this.arrivalLineNo = arrivalLineNo; }
    public String getExecutionItemId() { return executionItemId; }
    public void setExecutionItemId(String executionItemId) { this.executionItemId = executionItemId; }
    public String getRequestLineId() { return requestLineId; }
    public void setRequestLineId(String requestLineId) { this.requestLineId = requestLineId; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getArrivedQty() { return arrivedQty; }
    public void setArrivedQty(String arrivedQty) { this.arrivedQty = arrivedQty; }
    public String getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(String acceptedQty) { this.acceptedQty = acceptedQty; }
    public String getUnacceptedQty() { return unacceptedQty; }
    public void setUnacceptedQty(String unacceptedQty) { this.unacceptedQty = unacceptedQty; }
    public String getUninspectedQty() { return uninspectedQty; }
    public void setUninspectedQty(String uninspectedQty) { this.uninspectedQty = uninspectedQty; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
