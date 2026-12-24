package com.bory.gad.vehicle.safety.dto;

/** 车辆异常开始处理请求（责任人缺省取当前操作人）。 */
public class VehicleExceptionProcessRequest {

    private Long responsibleId;

    private String reason;

    public Long getResponsibleId() { return responsibleId; }
    public void setResponsibleId(Long responsibleId) { this.responsibleId = responsibleId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
