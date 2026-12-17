package com.bory.gad.meeting.minutes.dto;

/** 会议费用发起归集请求：仅 CONFIRMED 且未归集/未冲销的费用可发起，交接键 {@code GAD-MEETING-EXPENSE-{expenseId}} 幂等。 */
public class MeetingExpenseSyncTriggerRequest {

    private Long companyId;

    private Long expenseId;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
}
