package com.bory.gad.meeting.minutes.dto;

import java.math.BigDecimal;

/** 会议费用明细请求（gad_meeting_expense_line）。 */
public class MeetingExpenseLineRequest {

    /** 行号（同一费用内唯一；为空时按列表顺序从 1 递增） */
    private Integer lineNo;

    /** 费用项目（必填） */
    private String expenseItem;

    private String expenseDescription;

    /** 数量（>= 0） */
    private BigDecimal quantity;

    private String unitCode;

    /** 单价（>= 0） */
    private BigDecimal unitPrice;

    /** 金额（必填，>= 0） */
    private BigDecimal amount;

    /** 税额（>= 0） */
    private BigDecimal taxAmount;

    private String currencyCode;

    /** 会议服务申请明细 ID（可空；仅引用 5D 明细，不修改 5D 记录） */
    private Long sourceServiceLineId;

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getExpenseItem() { return expenseItem; }
    public void setExpenseItem(String expenseItem) { this.expenseItem = expenseItem; }
    public String getExpenseDescription() { return expenseDescription; }
    public void setExpenseDescription(String expenseDescription) { this.expenseDescription = expenseDescription; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Long getSourceServiceLineId() { return sourceServiceLineId; }
    public void setSourceServiceLineId(Long sourceServiceLineId) { this.sourceServiceLineId = sourceServiceLineId; }
}
