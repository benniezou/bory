package com.bory.gad.meeting.minutes.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 会议费用登记新增/编辑请求（gad_meeting_expense + gad_meeting_expense_line 整单替换）。 */
public class MeetingExpenseUpsertRequest {

    private Long companyId;

    /** 费用登记编号由系统自动发号（GAD_MEETING_EXPENSE），手工传入将被拒绝 */
    private String expenseNo;

    private Long meetingId;

    /** VENUE/CATERING/TRANSPORT/EQUIPMENT/SUPPLIES/SERVICE/OTHER */
    private String expenseType;

    private LocalDate expenseDate;

    private String expenseDescription;

    private Long supplierId;

    /** 数量（>= 0） */
    private BigDecimal quantity;

    /** 单价（>= 0） */
    private BigDecimal unitPrice;

    /** 费用金额（必填，>= 0；允许 0 元） */
    private BigDecimal amount;

    /** 税额（>= 0） */
    private BigDecimal taxAmount;

    private String currencyCode;

    /** 汇率快照（>= 0） */
    private BigDecimal exchangeRate;

    /** 本位币金额快照（>= 0） */
    private BigDecimal baseCurrencyAmount;

    private Long costCenterId;

    private Long expenseCategoryId;

    private String remark;

    /** 费用明细（整单替换：新增与编辑均以本次提交列表为准，null 视为空列表；仅 DRAFT/REJECTED 可编辑） */
    private List<MeetingExpenseLineRequest> lines;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExpenseNo() { return expenseNo; }
    public void setExpenseNo(String expenseNo) { this.expenseNo = expenseNo; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getExpenseType() { return expenseType; }
    public void setExpenseType(String expenseType) { this.expenseType = expenseType; }
    public LocalDate getExpenseDate() { return expenseDate; }
    public void setExpenseDate(LocalDate expenseDate) { this.expenseDate = expenseDate; }
    public String getExpenseDescription() { return expenseDescription; }
    public void setExpenseDescription(String expenseDescription) { this.expenseDescription = expenseDescription; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
    public BigDecimal getBaseCurrencyAmount() { return baseCurrencyAmount; }
    public void setBaseCurrencyAmount(BigDecimal baseCurrencyAmount) { this.baseCurrencyAmount = baseCurrencyAmount; }
    public Long getCostCenterId() { return costCenterId; }
    public void setCostCenterId(Long costCenterId) { this.costCenterId = costCenterId; }
    public Long getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(Long expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<MeetingExpenseLineRequest> getLines() { return lines; }
    public void setLines(List<MeetingExpenseLineRequest> lines) { this.lines = lines; }
}
