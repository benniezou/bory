package com.bory.gad.expense.budget.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 预算流水登记请求。
 *
 * <p>transactionNo 由系统按 GAD_EXPENSE_BUDGET_TRANSACTION 规则生成，不允许手工指定；
 * idempotencyKey 必填，(company_id, idempotency_key) 公司内唯一，重复提交时同指纹返回原流水 ID、异指纹拒绝。
 */
public class ExpenseBudgetTransactionCreateRequest {

    private Long companyId;
    private Long budgetId;
    private String transactionNo;
    private String transactionType;
    private String sourceBusinessType;
    private Long sourceBusinessId;
    private Long sourceLineId;
    private BigDecimal transactionAmount;
    private String currencyCode;
    private LocalDateTime transactionDate;
    private String idempotencyKey;
    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBudgetId() { return budgetId; }
    public void setBudgetId(Long budgetId) { this.budgetId = budgetId; }
    public String getTransactionNo() { return transactionNo; }
    public void setTransactionNo(String transactionNo) { this.transactionNo = transactionNo; }
    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }
    public BigDecimal getTransactionAmount() { return transactionAmount; }
    public void setTransactionAmount(BigDecimal transactionAmount) { this.transactionAmount = transactionAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDateTime getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDateTime transactionDate) { this.transactionDate = transactionDate; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
