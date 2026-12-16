package com.bory.gad.visitor.vo;

/** 离厂核对明细出参。 */
public class CheckoutCheckVO {

    private String id;

    private String checkoutId;

    private String checkItemType;

    private String sourceRecordId;

    private String checkResult;

    private String checkDescription;

    private String checkedBy;

    private String checkedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCheckoutId() { return checkoutId; }
    public void setCheckoutId(String checkoutId) { this.checkoutId = checkoutId; }
    public String getCheckItemType() { return checkItemType; }
    public void setCheckItemType(String checkItemType) { this.checkItemType = checkItemType; }
    public String getSourceRecordId() { return sourceRecordId; }
    public void setSourceRecordId(String sourceRecordId) { this.sourceRecordId = sourceRecordId; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public String getCheckDescription() { return checkDescription; }
    public void setCheckDescription(String checkDescription) { this.checkDescription = checkDescription; }
    public String getCheckedBy() { return checkedBy; }
    public void setCheckedBy(String checkedBy) { this.checkedBy = checkedBy; }
    public String getCheckedAt() { return checkedAt; }
    public void setCheckedAt(String checkedAt) { this.checkedAt = checkedAt; }
}
