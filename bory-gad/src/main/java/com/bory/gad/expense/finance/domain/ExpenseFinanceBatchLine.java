package com.bory.gad.expense.finance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** GAD行政费用财务交接批次明细（gad_expense_finance_batch_line）。 */
@TableName("gad_expense_finance_batch_line")
public class ExpenseFinanceBatchLine {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("batch_id")
    private Long batchId;

    @TableField("expense_id")
    private Long expenseId;

    @TableField("expense_no_snapshot")
    private String expenseNoSnapshot;

    @TableField("line_amount")
    private BigDecimal lineAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("external_document_no")
    private String externalDocumentNo;

    @TableField("line_status")
    private String lineStatus;

    @TableField("error_code")
    private String errorCode;

    @TableField("error_message")
    private String errorMessage;

    @TableField("processed_at")
    private LocalDateTime processedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBatchId() { return batchId; }
    public void setBatchId(Long batchId) { this.batchId = batchId; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    public String getExpenseNoSnapshot() { return expenseNoSnapshot; }
    public void setExpenseNoSnapshot(String expenseNoSnapshot) { this.expenseNoSnapshot = expenseNoSnapshot; }
    public BigDecimal getLineAmount() { return lineAmount; }
    public void setLineAmount(BigDecimal lineAmount) { this.lineAmount = lineAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getExternalDocumentNo() { return externalDocumentNo; }
    public void setExternalDocumentNo(String externalDocumentNo) { this.externalDocumentNo = externalDocumentNo; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getProcessedAt() { return processedAt; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
