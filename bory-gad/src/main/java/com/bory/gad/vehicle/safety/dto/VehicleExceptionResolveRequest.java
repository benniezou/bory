package com.bory.gad.vehicle.safety.dto;

/** 车辆异常解决请求（处理结果必填）。 */
public class VehicleExceptionResolveRequest {

    private String resolution;

    private String reason;

    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
