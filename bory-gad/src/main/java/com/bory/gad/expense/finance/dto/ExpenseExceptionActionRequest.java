package com.bory.gad.expense.finance.dto;

/** 行政费用异常记录处理/关闭请求。 */
public class ExpenseExceptionActionRequest {

    private Long assignedEmployeeId;
    private String reason;

    public Long getAssignedEmployeeId() { return assignedEmployeeId; }
    public void setAssignedEmployeeId(Long assignedEmployeeId) { this.assignedEmployeeId = assignedEmployeeId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
