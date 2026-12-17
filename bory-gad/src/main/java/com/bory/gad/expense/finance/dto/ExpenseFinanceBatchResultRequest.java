package com.bory.gad.expense.finance.dto;

/** 财务交接批次结果回写请求。 */
public class ExpenseFinanceBatchResultRequest {

    private Long companyId;
    private String batchStatus;
    private String externalBatchId;
    private String externalResult;
    private String errorMessage;
    private String completedAt;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBatchStatus() { return batchStatus; }
    public void setBatchStatus(String batchStatus) { this.batchStatus = batchStatus; }
    public String getExternalBatchId() { return externalBatchId; }
    public void setExternalBatchId(String externalBatchId) { this.externalBatchId = externalBatchId; }
    public String getExternalResult() { return externalResult; }
    public void setExternalResult(String externalResult) { this.externalResult = externalResult; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
