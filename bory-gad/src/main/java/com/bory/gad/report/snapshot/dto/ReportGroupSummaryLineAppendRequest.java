package com.bory.gad.report.snapshot.dto;

import java.util.List;

/** 集团汇总明细批量追加请求（仅 GENERATING 汇总批次可追加，追加后不可修改/删除）。 */
public class ReportGroupSummaryLineAppendRequest {

    private Long summaryBatchId;
    private String reason;
    private List<ReportGroupSummaryLineItemRequest> items;

    public Long getSummaryBatchId() {
        return summaryBatchId;
    }

    public void setSummaryBatchId(Long summaryBatchId) {
        this.summaryBatchId = summaryBatchId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public List<ReportGroupSummaryLineItemRequest> getItems() {
        return items;
    }

    public void setItems(List<ReportGroupSummaryLineItemRequest> items) {
        this.items = items;
    }
}
