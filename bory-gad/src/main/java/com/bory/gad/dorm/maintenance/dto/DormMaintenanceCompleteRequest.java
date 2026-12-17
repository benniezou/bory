package com.bory.gad.dorm.maintenance.dto;

import java.math.BigDecimal;

/** 宿舍维修单完成维修请求（IN_PROGRESS → COMPLETED）。 */
public class DormMaintenanceCompleteRequest {

    private Long companyId;
    private String maintenanceResult;
    private BigDecimal actualCost;
    private String currencyCode;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMaintenanceResult() { return maintenanceResult; }
    public void setMaintenanceResult(String maintenanceResult) { this.maintenanceResult = maintenanceResult; }
    public BigDecimal getActualCost() { return actualCost; }
    public void setActualCost(BigDecimal actualCost) { this.actualCost = actualCost; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
