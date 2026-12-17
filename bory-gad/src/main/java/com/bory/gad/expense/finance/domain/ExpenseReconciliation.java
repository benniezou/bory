package com.bory.gad.expense.finance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** GAD行政费用财务对账记录（gad_expense_reconciliation）。 */
@TableName("gad_expense_reconciliation")
public class ExpenseReconciliation {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("reconciliation_no")
    private String reconciliationNo;

    @TableField("reconciliation_type")
    private String reconciliationType;

    @TableField("batch_id")
    private Long batchId;

    @TableField("accounting_period")
    private String accountingPeriod;

    @TableField("internal_amount")
    private BigDecimal internalAmount;

    @TableField("external_amount")
    private BigDecimal externalAmount;

    @TableField("difference_amount")
    private BigDecimal differenceAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("reconciliation_result")
    private String reconciliationResult;

    @TableField("reconciliation_status")
    private String reconciliationStatus;

    @TableField("difference_reason")
    private String differenceReason;

    @TableField("handled_by")
    private Long handledBy;

    @TableField("handled_at")
    private LocalDateTime handledAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReconciliationNo() { return reconciliationNo; }
    public void setReconciliationNo(String reconciliationNo) { this.reconciliationNo = reconciliationNo; }
    public String getReconciliationType() { return reconciliationType; }
    public void setReconciliationType(String reconciliationType) { this.reconciliationType = reconciliationType; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public String getAccountingPeriod() { return accountingPeriod; }
    public void setAccountingPeriod(String accountingPeriod) { this.accountingPeriod = accountingPeriod; }
    public BigDecimal getInternalAmount() { return internalAmount; }
    public void setInternalAmount(BigDecimal internalAmount) { this.internalAmount = internalAmount; }
    public BigDecimal getExternalAmount() { return externalAmount; }
    public void setExternalAmount(BigDecimal externalAmount) { this.externalAmount = externalAmount; }
    public BigDecimal getDifferenceAmount() { return differenceAmount; }
    public void setDifferenceAmount(BigDecimal differenceAmount) { this.differenceAmount = differenceAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getReconciliationResult() { return reconciliationResult; }
    public void setReconciliationResult(String reconciliationResult) { this.reconciliationResult = reconciliationResult; }
    public String getReconciliationStatus() { return reconciliationStatus; }
    public void setReconciliationStatus(String reconciliationStatus) { this.reconciliationStatus = reconciliationStatus; }
    public String getDifferenceReason() { return differenceReason; }
    public void setDifferenceReason(String differenceReason) { this.differenceReason = differenceReason; }
    public Long getHandledBy() { return handledBy; }
    public void setHandledBy(Long handledBy) { this.handledBy = handledBy; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime handledAt) { this.handledAt = handledAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
