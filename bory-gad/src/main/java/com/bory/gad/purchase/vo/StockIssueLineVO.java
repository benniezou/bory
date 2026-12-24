package com.bory.gad.purchase.vo;

/** 领用明细视图（数量字符串小数）。 */
public class StockIssueLineVO {

    private String id;

    private String issueId;

    private Integer lineNo;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String locationId;

    private String lotNo;

    private String unitCode;

    private String requestedQty;

    private String approvedQty;

    private String issuedQty;

    private String returnedQty;

    private String unitCost;

    private String lineStatus;

    private String remark;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getIssueId() { return issueId; }
    public void setIssueId(String issueId) { this.issueId = issueId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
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
    public String getRequestedQty() { return requestedQty; }
    public void setRequestedQty(String requestedQty) { this.requestedQty = requestedQty; }
    public String getApprovedQty() { return approvedQty; }
    public void setApprovedQty(String approvedQty) { this.approvedQty = approvedQty; }
    public String getIssuedQty() { return issuedQty; }
    public void setIssuedQty(String issuedQty) { this.issuedQty = issuedQty; }
    public String getReturnedQty() { return returnedQty; }
    public void setReturnedQty(String returnedQty) { this.returnedQty = returnedQty; }
    public String getUnitCost() { return unitCost; }
    public void setUnitCost(String unitCost) { this.unitCost = unitCost; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
