package com.bory.gad.canteen.finance.vo;

/** 餐厅日常费用视图（ID/金额/数量/日期时间统一按字符串输出，避免 JS 精度损失）。 */
public class CanteenExpenseVO {

    private String id;
    private String companyId;
    private String expenseNo;
    private String canteenId;
    private String expenseType;
    private String expenseDate;
    private String expenseDescription;
    private String supplierId;
    private String quantity;
    private String unitPrice;
    private String expenseAmount;
    private String currencyCode;
    private String status;
    private String confirmedBy;
    private String confirmedAt;
    private String gad10CollectStatus;
    private String gad10ExpenseId;
    private String gad10SyncedAt;
    private String remark;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getExpenseNo() { return expenseNo; }
    public void setExpenseNo(String expenseNo) { this.expenseNo = expenseNo; }
    public String getCanteenId() { return canteenId; }
    public void setCanteenId(String canteenId) { this.canteenId = canteenId; }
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
    public String getExpenseAmount() { return expenseAmount; }
    public void setExpenseAmount(String expenseAmount) { this.expenseAmount = expenseAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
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
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
