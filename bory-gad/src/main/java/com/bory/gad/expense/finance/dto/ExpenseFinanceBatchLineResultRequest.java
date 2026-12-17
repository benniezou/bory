package com.bory.gad.expense.finance.dto;

/** 财务交接批次明细结果回写请求。 */
public class ExpenseFinanceBatchLineResultRequest {

    private Long companyId;
    private String lineStatus;
    private String externalDocumentNo;
    private String errorCode;
    private String errorMessage;
    private String processedAt;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getExternalDocumentNo() { return externalDocumentNo; }
    public void setExternalDocumentNo(String externalDocumentNo) { this.externalDocumentNo = externalDocumentNo; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getProcessedAt() { return processedAt; }
    public void setProcessedAt(String processedAt) { this.processedAt = processedAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
