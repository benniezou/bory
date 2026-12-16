package com.bory.gad.purchase.vo;

/** 退库明细视图：申请退回 / 验收合格 / 拒收三段数量分列，字符串小数。 */
public class StockReturnLineVO {

    private String id;

    private String returnId;

    private Integer lineNo;

    private String issueLineId;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String locationId;

    private String lotNo;

    private String unitCode;

    private String returnedQty;

    private String acceptedQty;

    private String rejectedQty;

    private String qualityCondition;

    private String remark;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReturnId() { return returnId; }
    public void setReturnId(String returnId) { this.returnId = returnId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getIssueLineId() { return issueLineId; }
    public void setIssueLineId(String issueLineId) { this.issueLineId = issueLineId; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getReturnedQty() { return returnedQty; }
    public void setReturnedQty(String returnedQty) { this.returnedQty = returnedQty; }
    public String getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(String acceptedQty) { this.acceptedQty = acceptedQty; }
    public String getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(String rejectedQty) { this.rejectedQty = rejectedQty; }
    public String getQualityCondition() { return qualityCondition; }
    public void setQualityCondition(String qualityCondition) { this.qualityCondition = qualityCondition; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
