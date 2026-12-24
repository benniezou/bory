package com.bory.gad.expense.finance.vo;

/** 财务交接批次明细出参。 */
public class ExpenseFinanceBatchLineVO {

    private String id;
    private String batchId;
    private String expenseId;
    private String expenseNoSnapshot;
    private String lineAmount;
    private String currencyCode;
    private String externalDocumentNo;
    private String lineStatus;
    private String errorCode;
    private String errorMessage;
    private String processedAt;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }
    public String getExpenseId() { return expenseId; }
    public void setExpenseId(String expenseId) { this.expenseId = expenseId; }
    public String getExpenseNoSnapshot() { return expenseNoSnapshot; }
    public void setExpenseNoSnapshot(String expenseNoSnapshot) { this.expenseNoSnapshot = expenseNoSnapshot; }
    public String getLineAmount() { return lineAmount; }
    public void setLineAmount(String lineAmount) { this.lineAmount = lineAmount; }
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
    public String getProcessedAt() { return processedAt; }
    public void setProcessedAt(String processedAt) { this.processedAt = processedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
