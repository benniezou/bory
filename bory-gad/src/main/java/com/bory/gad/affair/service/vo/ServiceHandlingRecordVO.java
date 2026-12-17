package com.bory.gad.affair.service.vo;

/** 行政服务处理记录视图。 */
public class ServiceHandlingRecordVO {

    private String id;

    private String companyId;

    private String requestId;

    private String handlingNo;

    private String handlingType;

    private String handlerId;

    private String handlerName;

    private String handlingDepartmentId;

    private String previousHandlerId;

    private String nextHandlerId;

    private String handlingResult;

    private String handlingRemark;

    private String handledAt;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getHandlingNo() { return handlingNo; }
    public void setHandlingNo(String handlingNo) { this.handlingNo = handlingNo; }
    public String getHandlingType() { return handlingType; }
    public void setHandlingType(String handlingType) { this.handlingType = handlingType; }
    public String getHandlerId() { return handlerId; }
    public void setHandlerId(String handlerId) { this.handlerId = handlerId; }
    public String getHandlerName() { return handlerName; }
    public void setHandlerName(String handlerName) { this.handlerName = handlerName; }
    public String getHandlingDepartmentId() { return handlingDepartmentId; }
    public void setHandlingDepartmentId(String handlingDepartmentId) { this.handlingDepartmentId = handlingDepartmentId; }
    public String getPreviousHandlerId() { return previousHandlerId; }
    public void setPreviousHandlerId(String previousHandlerId) { this.previousHandlerId = previousHandlerId; }
    public String getNextHandlerId() { return nextHandlerId; }
    public void setNextHandlerId(String nextHandlerId) { this.nextHandlerId = nextHandlerId; }
    public String getHandlingResult() { return handlingResult; }
    public void setHandlingResult(String handlingResult) { this.handlingResult = handlingResult; }
    public String getHandlingRemark() { return handlingRemark; }
    public void setHandlingRemark(String handlingRemark) { this.handlingRemark = handlingRemark; }
    public String getHandledAt() { return handledAt; }
    public void setHandledAt(String handledAt) { this.handledAt = handledAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
