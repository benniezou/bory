package com.bory.gad.report.snapshot.dto;

import java.util.List;

/** 统计快照明细批量追加请求（仅 GENERATING 批次可追加，追加后不可修改/删除）。 */
public class ReportSnapshotDataAppendRequest {

    private Long snapshotBatchId;
    private String reason;
    private List<ReportSnapshotDataItemRequest> items;

    public Long getSnapshotBatchId() {
        return snapshotBatchId;
    }

    public void setSnapshotBatchId(Long snapshotBatchId) {
        this.snapshotBatchId = snapshotBatchId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public List<ReportSnapshotDataItemRequest> getItems() {
        return items;
    }

    public void setItems(List<ReportSnapshotDataItemRequest> items) {
        this.items = items;
    }
}
