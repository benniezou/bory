package com.bory.gad.dorm.fee.vo;

import java.util.List;

/** 宿舍费用归集对账结果视图（账单 gad10_collect_status/gad10_expense_id 与交接记录一致性核对）。 */
public class DormExpenseSyncCheckVO {

    private String billId;
    private String billNo;
    private String billCollectStatus;
    private String gad10ExpenseId;
    private String syncLogId;
    private String syncKey;
    private String syncStatus;
    private String targetRecordId;
    private Integer attemptCount;
    /** true 表示账单与交接记录一致 */
    private Boolean consistent;
    /** 不一致差异清单（一致时为空列表） */
    private List<String> differences;
    private String checkedAt;

    public String getBillId() { return billId; }
    public void setBillId(String billId) { this.billId = billId; }
    public String getBillNo() { return billNo; }
    public void setBillNo(String billNo) { this.billNo = billNo; }
    public String getBillCollectStatus() { return billCollectStatus; }
    public void setBillCollectStatus(String billCollectStatus) { this.billCollectStatus = billCollectStatus; }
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
