package com.bory.gad.dorm.fee.dto;

import java.math.BigDecimal;

/** 宿舍费用账单收款登记请求（仅 ISSUED/PARTIAL_PAID 可收款，PAID 为终态）。 */
public class DormBillPaymentRequest {

    private Long companyId;
    private BigDecimal paymentAmount;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public BigDecimal getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
