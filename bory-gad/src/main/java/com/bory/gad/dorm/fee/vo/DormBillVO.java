package com.bory.gad.dorm.fee.vo;

/** 宿舍费用账单视图（ID/金额/时间统一按字符串输出）。 */
public class DormBillVO {

    private String id;
    private String companyId;
    private String billNo;
    private String employeeId;
    private String employeeName;
    private String allocationId;
    private String buildingId;
    private String roomId;
    private String bedId;
    private String billingPeriod;
    private String billingStartDate;
    private String billingEndDate;
    private String totalAmount;
    private String paidAmount;
    private String outstandingAmount;
    private String currencyCode;
    private String billStatus;
    private String issuedAt;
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
    public String getBillNo() { return billNo; }
    public void setBillNo(String billNo) { this.billNo = billNo; }
    public String getEmployeeId() { return employeeId; }
    public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getAllocationId() { return allocationId; }
    public void setAllocationId(String allocationId) { this.allocationId = allocationId; }
    public String getBuildingId() { return buildingId; }
    public void setBuildingId(String buildingId) { this.buildingId = buildingId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getBedId() { return bedId; }
    public void setBedId(String bedId) { this.bedId = bedId; }
    public String getBillingPeriod() { return billingPeriod; }
    public void setBillingPeriod(String billingPeriod) { this.billingPeriod = billingPeriod; }
    public String getBillingStartDate() { return billingStartDate; }
    public void setBillingStartDate(String billingStartDate) { this.billingStartDate = billingStartDate; }
    public String getBillingEndDate() { return billingEndDate; }
    public void setBillingEndDate(String billingEndDate) { this.billingEndDate = billingEndDate; }
    public String getTotalAmount() { return totalAmount; }
    public void setTotalAmount(String totalAmount) { this.totalAmount = totalAmount; }
    public String getPaidAmount() { return paidAmount; }
    public void setPaidAmount(String paidAmount) { this.paidAmount = paidAmount; }
    public String getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(String outstandingAmount) { this.outstandingAmount = outstandingAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getBillStatus() { return billStatus; }
    public void setBillStatus(String billStatus) { this.billStatus = billStatus; }
    public String getIssuedAt() { return issuedAt; }
    public void setIssuedAt(String issuedAt) { this.issuedAt = issuedAt; }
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
