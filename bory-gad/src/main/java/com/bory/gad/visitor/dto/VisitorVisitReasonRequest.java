package com.bory.gad.visitor.dto;

/** 统一来访管理：带原因/备注的通用动作请求（拒绝入厂、异常、通行证撤销/挂失）。 */
public class VisitorVisitReasonRequest {

    private Integer version;

    private String reason;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
