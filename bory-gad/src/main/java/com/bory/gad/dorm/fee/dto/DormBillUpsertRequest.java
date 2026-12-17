package com.bory.gad.dorm.fee.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 宿舍费用账单新增/修改（仅 DRAFT 可修改，allocation_id 创建后不可变）。
 * 员工/楼栋/房间/床位快照以入住分配为准，请求若携带须与分配一致；金额 outstanding 由服务端计算。
 */
public class DormBillUpsertRequest {

    private Long companyId;
    private String billNo;
    private Long allocationId;
    private Long employeeId;
    private String employeeName;
    private Long buildingId;
    private Long roomId;
    private Long bedId;
    private String billingPeriod;
    private LocalDate billingStartDate;
    private LocalDate billingEndDate;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private String currencyCode;
    private String remark;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBillNo() { return billNo; }
    public void setBillNo(String billNo) { this.billNo = billNo; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getBedId() { return bedId; }
    public void setBedId(Long bedId) { this.bedId = bedId; }
    public String getBillingPeriod() { return billingPeriod; }
    public void setBillingPeriod(String billingPeriod) { this.billingPeriod = billingPeriod; }
    public LocalDate getBillingStartDate() { return billingStartDate; }
    public void setBillingStartDate(LocalDate billingStartDate) { this.billingStartDate = billingStartDate; }
    public LocalDate getBillingEndDate() { return billingEndDate; }
    public void setBillingEndDate(LocalDate billingEndDate) { this.billingEndDate = billingEndDate; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
