package com.bory.gad.dorm.daily.dto;

/** 宿舍业务异常解决请求（PROCESSING → RESOLVED）。 */
public class DormExceptionResolveRequest {

    private String resolution;
    private String reason;

    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
