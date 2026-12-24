package com.bory.gad.canteen.finance.vo;

import java.util.List;

/** 餐厅费用归集对账结果视图（费用 gad10_collect_status/gad10_expense_id 与交接记录一致性核对）。 */
public class CanteenExpenseSyncCheckVO {

    private String expenseId;
    private String expenseNo;
    private String expenseStatus;
    private String expenseCollectStatus;
    private String gad10ExpenseId;
    private String syncLogId;
    private String syncKey;
    private String syncStatus;
    private String targetRecordId;
    private Integer attemptCount;
    /** true 表示费用与交接记录一致 */
    private Boolean consistent;
    /** 不一致差异清单（一致时为空列表） */
    private List<String> differences;
    private String checkedAt;

    public String getExpenseId() { return expenseId; }
    public void setExpenseId(String expenseId) { this.expenseId = expenseId; }
    public String getExpenseNo() { return expenseNo; }
    public void setExpenseNo(String expenseNo) { this.expenseNo = expenseNo; }
    public String getExpenseStatus() { return expenseStatus; }
    public void setExpenseStatus(String expenseStatus) { this.expenseStatus = expenseStatus; }
    public String getExpenseCollectStatus() { return expenseCollectStatus; }
    public void setExpenseCollectStatus(String expenseCollectStatus) { this.expenseCollectStatus = expenseCollectStatus; }
    public String getGad10ExpenseId() { return gad10ExpenseId; }
    public void setGad10ExpenseId(String gad10ExpenseId) { this.gad10ExpenseId = gad10ExpenseId; }
    public String getSyncLogId() { return syncLogId; }
    public void setSyncLogId(String syncLogId) { this.syncLogId = syncLogId; }
    public String getSyncKey() { return syncKey; }
    public void setSyncKey(String syncKey) { this.syncKey = syncKey; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public String getTargetRecordId() { return targetRecordId; }
    public void setTargetRecordId(String targetRecordId) { this.targetRecordId = targetRecordId; }
    public Integer getAttemptCount() { return attemptCount; }
    public void setAttemptCount(Integer attemptCount) { this.attemptCount = attemptCount; }
    public Boolean getConsistent() { return consistent; }
    public void setConsistent(Boolean consistent) { this.consistent = consistent; }
    public List<String> getDifferences() { return differences; }
    public void setDifferences(List<String> differences) { this.differences = differences; }
    public String getCheckedAt() { return checkedAt; }
    public void setCheckedAt(String checkedAt) { this.checkedAt = checkedAt; }
}
