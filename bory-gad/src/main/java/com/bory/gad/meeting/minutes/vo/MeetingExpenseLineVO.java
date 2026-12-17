package com.bory.gad.meeting.minutes.vo;

/** 会议费用明细视图对象（gad_meeting_expense_line）。 */
public class MeetingExpenseLineVO {

    private String id;

    private String expenseId;

    private Integer lineNo;

    private String expenseItem;

    private String expenseDescription;

    private String quantity;

    private String unitCode;

    private String unitPrice;

    private String amount;

    private String taxAmount;

    private String currencyCode;

    private String sourceServiceLineId;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getExpenseId() { return expenseId; }
    public void setExpenseId(String expenseId) { this.expenseId = expenseId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getExpenseItem() { return expenseItem; }
    public void setExpenseItem(String expenseItem) { this.expenseItem = expenseItem; }
    public String getExpenseDescription() { return expenseDescription; }
    public void setExpenseDescription(String expenseDescription) { this.expenseDescription = expenseDescription; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getUnitPrice() { return unitPrice; }
    public void setUnitPrice(String unitPrice) { this.unitPrice = unitPrice; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getTaxAmount() { return taxAmount; }
    public void setTaxAmount(String taxAmount) { this.taxAmount = taxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getSourceServiceLineId() { return sourceServiceLineId; }
    public void setSourceServiceLineId(String sourceServiceLineId) { this.sourceServiceLineId = sourceServiceLineId; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
