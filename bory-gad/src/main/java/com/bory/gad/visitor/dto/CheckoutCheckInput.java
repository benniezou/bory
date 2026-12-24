package com.bory.gad.visitor.dto;

/** 离厂核对明细入参。 */
public class CheckoutCheckInput {

    /** PASS/BELONGING/VEHICLE/OTHER */
    private String checkItemType;

    private Long sourceRecordId;

    /** MATCHED/MISSING/DIFFERENT/EXEMPTED */
    private String checkResult;

    private String checkDescription;

    public String getCheckItemType() { return checkItemType; }
    public void setCheckItemType(String checkItemType) { this.checkItemType = checkItemType; }
    public Long getSourceRecordId() { return sourceRecordId; }
    public void setSourceRecordId(Long sourceRecordId) { this.sourceRecordId = sourceRecordId; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public String getCheckDescription() { return checkDescription; }
    public void setCheckDescription(String checkDescription) { this.checkDescription = checkDescription; }
}
