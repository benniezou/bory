package com.bory.gad.affair.catalog.dto;

/** 行政服务分类/项目启停或状态动作请求。 */
public class ServiceCatalogActionRequest {

    private String reason;

    private String comment;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
