package com.bory.gad.dorm.fee.dto;

/** 宿舍费用发起归集请求：仅账单 CONFIRMED/ISSUED/PARTIAL_PAID/PAID 且归集状态 PENDING/FAILED 可发起。 */
public class DormExpenseSyncTriggerRequest {

    private Long companyId;
    private Long billId;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBillId() { return billId; }
    public void setBillId(Long billId) { this.billId = billId; }
}
