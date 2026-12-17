package com.bory.gad.dorm.fee.dto;

import java.util.List;

/** 宿舍费用账单明细整体替换请求（仅 DRAFT 账单允许）。 */
public class DormBillLineReplaceRequest {

    private Long companyId;
    private Long billId;
    private List<DormBillLineRequest> items;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBillId() { return billId; }
    public void setBillId(Long billId) { this.billId = billId; }
    public List<DormBillLineRequest> getItems() { return items; }
    public void setItems(List<DormBillLineRequest> items) { this.items = items; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
