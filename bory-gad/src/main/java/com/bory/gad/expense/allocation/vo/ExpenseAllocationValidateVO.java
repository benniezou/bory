package com.bory.gad.expense.allocation.vo;

/** 费用分摊单校验出参（明细合计与总额 6 位精度比对）。 */
public class ExpenseAllocationValidateVO {

    private String allocationId;
    private String allocationNo;
    private String allocationStatus;
    private String currencyCode;
    private String totalAmount;
    private int lineCount;
    private String linesTotal;
    private String remainingAmount;
    private boolean balanced;
    private boolean valid;
    private String message;

    public String getAllocationId() { return allocationId; }
    public void setAllocationId(String allocationId) { this.allocationId = allocationId; }
    public String getAllocationNo() { return allocationNo; }
    public void setAllocationNo(String allocationNo) { this.allocationNo = allocationNo; }
    public String getAllocationStatus() { return allocationStatus; }
    public void setAllocationStatus(String allocationStatus) { this.allocationStatus = allocationStatus; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getTotalAmount() { return totalAmount; }
    public void setTotalAmount(String totalAmount) { this.totalAmount = totalAmount; }
    public int getLineCount() { return lineCount; }
    public void setLineCount(int lineCount) { this.lineCount = lineCount; }
    public String getLinesTotal() { return linesTotal; }
    public void setLinesTotal(String linesTotal) { this.linesTotal = linesTotal; }
    public String getRemainingAmount() { return remainingAmount; }
    public void setRemainingAmount(String remainingAmount) { this.remainingAmount = remainingAmount; }
    public boolean isBalanced() { return balanced; }
    public void setBalanced(boolean balanced) { this.balanced = balanced; }
    public boolean isValid() { return valid; }
    public void setValid(boolean valid) { this.valid = valid; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
