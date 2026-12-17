package com.bory.gad.dorm.daily.dto;

import java.time.LocalDateTime;

/** 宿舍访客到达登记请求（CONFIRMED → ARRIVED）。 */
public class DormVisitorArriveRequest {

    private Long companyId;
    private LocalDateTime actualArrivalAt;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getActualArrivalAt() { return actualArrivalAt; }
    public void setActualArrivalAt(LocalDateTime actualArrivalAt) { this.actualArrivalAt = actualArrivalAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
