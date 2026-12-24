package com.bory.gad.visitor.vo;

/** 携带物品出入核对记录出参。 */
public class BelongingEventVO {

    private String id;

    private String belongingId;

    private String eventType;

    private String eventAt;

    private String quantity;

    private String checkedBy;

    private String checkResult;

    private String differenceNote;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBelongingId() { return belongingId; }
    public void setBelongingId(String belongingId) { this.belongingId = belongingId; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getEventAt() { return eventAt; }
    public void setEventAt(String eventAt) { this.eventAt = eventAt; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getCheckedBy() { return checkedBy; }
    public void setCheckedBy(String checkedBy) { this.checkedBy = checkedBy; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public String getDifferenceNote() { return differenceNote; }
    public void setDifferenceNote(String differenceNote) { this.differenceNote = differenceNote; }
}
