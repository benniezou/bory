package com.bory.gad.dorm.maintenance.dto;

import java.util.List;

/** 宿舍维修费用明细整体替换请求。 */
public class DormMaintenanceLineReplaceRequest {

    private Long companyId;
    private Long maintenanceId;
    private List<DormMaintenanceLineRequest> items;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMaintenanceId() { return maintenanceId; }
    public void setMaintenanceId(Long maintenanceId) { this.maintenanceId = maintenanceId; }
    public List<DormMaintenanceLineRequest> getItems() { return items; }
    public void setItems(List<DormMaintenanceLineRequest> items) { this.items = items; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
