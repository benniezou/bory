package com.bory.gad.meeting.minutes.dto;

/** 会议费用归集交接记录分页查询条件（gad_meeting_expense_sync_log）。 */
public class MeetingExpenseSyncLogQuery {

    private Long companyId;

    /** 按费用ID过滤（单费用的交接记录列表） */
    private Long expenseId;

    /** PENDING/SUCCESS/FAILED/REVERSED */
    private String syncStatus;

    /** 匹配幂等交接键/处理结果 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
