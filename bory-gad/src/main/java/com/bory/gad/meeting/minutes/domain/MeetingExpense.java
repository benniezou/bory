package com.bory.gad.meeting.minutes.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * GAD 会议费用登记（gad_meeting_expense）。
 *
 * <p>费用由 GAD-04 登记，GAD-10 统一归集，不在本表生成财务凭证或付款；
 * 费用登记编号由编号规则 GAD_MEETING_EXPENSE（GAD-ME）生成，禁止手工录入；
 * 状态机：DRAFT →(submit) SUBMITTED →(confirm/reject) CONFIRMED/REJECTED，
 * DRAFT/SUBMITTED/REJECTED →(cancel) CANCELLED；仅 DRAFT/REJECTED 可编辑主档与明细；
 * gad10_collect_status 为 SYNCED/REVERSED 时禁止编辑与流转。
 */
@TableName("gad_meeting_expense")
public class MeetingExpense implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("expense_no")
    private String expenseNo;

    @TableField("meeting_id")
    private Long meetingId;

    /** VENUE/CATERING/TRANSPORT/EQUIPMENT/SUPPLIES/SERVICE/OTHER */
    @TableField("expense_type")
    private String expenseType;

    @TableField("expense_date")
    private LocalDate expenseDate;

    @TableField("expense_description")
    private String expenseDescription;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("quantity")
    private BigDecimal quantity;

    @TableField("unit_price")
    private BigDecimal unitPrice;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("tax_amount")
    private BigDecimal taxAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("exchange_rate")
    private BigDecimal exchangeRate;

    @TableField("base_currency_amount")
    private BigDecimal baseCurrencyAmount;

    @TableField("cost_center_id")
    private Long costCenterId;

    @TableField("expense_category_id")
    private Long expenseCategoryId;

    /** DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED */
    @TableField("registration_status")
    private String registrationStatus;

    @TableField("registered_by")
    private Long registeredBy;

    @TableField("registered_at")
    private LocalDateTime registeredAt;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    /** PENDING/SYNCED/FAILED/REVERSED */
    @TableField("gad10_collect_status")
    private String gad10CollectStatus;

    @TableField("gad10_expense_id")
    private Long gad10ExpenseId;

    @TableField("gad10_synced_at")
    private LocalDateTime gad10SyncedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public String getRegistrationStatus() { return registrationStatus; }
    public void setRegistrationStatus(String registrationStatus) { this.registrationStatus = registrationStatus; }
    public Long getRegisteredBy() { return registeredBy; }
    public void setRegisteredBy(Long registeredBy) { this.registeredBy = registeredBy; }
    public LocalDateTime getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(LocalDateTime registeredAt) { this.registeredAt = registeredAt; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getGad10CollectStatus() { return gad10CollectStatus; }
    public void setGad10CollectStatus(String gad10CollectStatus) { this.gad10CollectStatus = gad10CollectStatus; }
    public Long getGad10ExpenseId() { return gad10ExpenseId; }
    public void setGad10ExpenseId(Long gad10ExpenseId) { this.gad10ExpenseId = gad10ExpenseId; }
    public LocalDateTime getGad10SyncedAt() { return gad10SyncedAt; }
    public void setGad10SyncedAt(LocalDateTime gad10SyncedAt) { this.gad10SyncedAt = gad10SyncedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
