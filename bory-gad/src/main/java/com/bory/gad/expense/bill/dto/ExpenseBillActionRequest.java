package com.bory.gad.expense.bill.dto;

/** 行政费用单动作请求（提交/审核/驳回/退回/作废/过账/关闭）。 */
public class ExpenseBillActionRequest {

    private Long companyId;
    private String reason;
    private String reviewComment;
    private String financeDocumentNo;
    private String financeStatus;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getFinanceDocumentNo() { return financeDocumentNo; }
    public void setFinanceDocumentNo(String financeDocumentNo) { this.financeDocumentNo = financeDocumentNo; }
    public String getFinanceStatus() { return financeStatus; }
    public void setFinanceStatus(String financeStatus) { this.financeStatus = financeStatus; }
}
