package com.bory.gad.meeting.minutes.vo;

import java.util.List;

/** 会议费用登记视图对象（gad_meeting_expense；明细仅详情接口填充）。 */
public class MeetingExpenseVO {

    private String id;

    private String companyId;

    private String expenseNo;

    private String meetingId;

    private String expenseType;

    private String expenseDate;

    private String expenseDescription;

    private String supplierId;

    private String quantity;

    private String unitPrice;

    private String amount;

    private String taxAmount;

    private String currencyCode;

    private String exchangeRate;

    private String baseCurrencyAmount;

    private String costCenterId;

    private String expenseCategoryId;

    private String registrationStatus;

    private String registeredBy;

    private String registeredAt;

    private String confirmedBy;

    private String confirmedAt;

    private String gad10CollectStatus;

    private String gad10ExpenseId;

    private String gad10SyncedAt;

    private String remark;

    private String createdAt;

    private String updatedAt;

    private List<MeetingExpenseLineVO> lines;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getExpenseNo() { return expenseNo; }
    public void setExpenseNo(String expenseNo) { this.expenseNo = expenseNo; }
    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }
    public String getExpenseType() { return expenseType; }
    public void setExpenseType(String expenseType) { this.expenseType = expenseType; }
    public String getExpenseDate() { return expenseDate; }
    public void setExpenseDate(String expenseDate) { this.expenseDate = expenseDate; }
    public String getExpenseDescription() { return expenseDescription; }
    public void setExpenseDescription(String expenseDescription) { this.expenseDescription = expenseDescription; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitPrice() { return unitPrice; }
    public void setUnitPrice(String unitPrice) { this.unitPrice = unitPrice; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getTaxAmount() { return taxAmount; }
    public void setTaxAmount(String taxAmount) { this.taxAmount = taxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(String exchangeRate) { this.exchangeRate = exchangeRate; }
    public String getBaseCurrencyAmount() { return baseCurrencyAmount; }
    public void setBaseCurrencyAmount(String baseCurrencyAmount) { this.baseCurrencyAmount = baseCurrencyAmount; }
    public String getCostCenterId() { return costCenterId; }
    public void setCostCenterId(String costCenterId) { this.costCenterId = costCenterId; }
    public String getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(String expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
    public String getRegistrationStatus() { return registrationStatus; }
    public void setRegistrationStatus(String registrationStatus) { this.registrationStatus = registrationStatus; }
    public String getRegisteredBy() { return registeredBy; }
    public void setRegisteredBy(String registeredBy) { this.registeredBy = registeredBy; }
    public String getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(String registeredAt) { this.registeredAt = registeredAt; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getGad10CollectStatus() { return gad10CollectStatus; }
    public void setGad10CollectStatus(String gad10CollectStatus) { this.gad10CollectStatus = gad10CollectStatus; }
    public String getGad10ExpenseId() { return gad10ExpenseId; }
    public void setGad10ExpenseId(String gad10ExpenseId) { this.gad10ExpenseId = gad10ExpenseId; }
    public String getGad10SyncedAt() { return gad10SyncedAt; }
    public void setGad10SyncedAt(String gad10SyncedAt) { this.gad10SyncedAt = gad10SyncedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<MeetingExpenseLineVO> getLines() { return lines; }
    public void setLines(List<MeetingExpenseLineVO> lines) { this.lines = lines; }
}
