package com.bory.gad.purchase.vo;

import java.util.List;

/** 库存预警视图。 */
public class StockWarningVO {

    private String id;

    private String companyId;

    private String warningNo;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String locationId;

    private String warningType;

    private String warningLevel;

    private String currentQty;

    private String thresholdQty;

    private String suggestedQty;

    private String status;

    private String triggeredAt;

    private String acknowledgedBy;

    private String acknowledgedAt;

    private String handledBy;

    private String handledAt;

    private String handlingResult;

    private String relatedRequestId;

    private String closedAt;

    private String createdAt;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getWarningNo() { return warningNo; }
    public void setWarningNo(String warningNo) { this.warningNo = warningNo; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getWarningType() { return warningType; }
    public void setWarningType(String warningType) { this.warningType = warningType; }
    public String getWarningLevel() { return warningLevel; }
    public void setWarningLevel(String warningLevel) { this.warningLevel = warningLevel; }
    public String getCurrentQty() { return currentQty; }
    public void setCurrentQty(String currentQty) { this.currentQty = currentQty; }
    public String getThresholdQty() { return thresholdQty; }
    public void setThresholdQty(String thresholdQty) { this.thresholdQty = thresholdQty; }
    public String getSuggestedQty() { return suggestedQty; }
    public void setSuggestedQty(String suggestedQty) { this.suggestedQty = suggestedQty; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getTriggeredAt() { return triggeredAt; }
    public void setTriggeredAt(String triggeredAt) { this.triggeredAt = triggeredAt; }
    public String getAcknowledgedBy() { return acknowledgedBy; }
    public void setAcknowledgedBy(String acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }
    public String getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(String acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    public String getHandledBy() { return handledBy; }
    public void setHandledBy(String handledBy) { this.handledBy = handledBy; }
    public String getHandledAt() { return handledAt; }
    public void setHandledAt(String handledAt) { this.handledAt = handledAt; }
    public String getHandlingResult() { return handlingResult; }
    public void setHandlingResult(String handlingResult) { this.handlingResult = handlingResult; }
    public String getRelatedRequestId() { return relatedRequestId; }
    public void setRelatedRequestId(String relatedRequestId) { this.relatedRequestId = relatedRequestId; }
    public String getClosedAt() { return closedAt; }
    public void setClosedAt(String closedAt) { this.closedAt = closedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
