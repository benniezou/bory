package com.bory.gad.affair.service.vo;

/** 行政服务申请明细视图。 */
public class ServiceRequestLineVO {

    private String id;

    private String requestId;

    private Integer lineNo;

    private String requirementId;

    private String lineName;

    private String lineDescription;

    private String requestedQuantity;

    private String unitCode;

    private String lineStatus;

    private String resultDescription;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getRequirementId() { return requirementId; }
    public void setRequirementId(String requirementId) { this.requirementId = requirementId; }
    public String getLineName() { return lineName; }
    public void setLineName(String lineName) { this.lineName = lineName; }
    public String getLineDescription() { return lineDescription; }
    public void setLineDescription(String lineDescription) { this.lineDescription = lineDescription; }
    public String getRequestedQuantity() { return requestedQuantity; }
    public void setRequestedQuantity(String requestedQuantity) { this.requestedQuantity = requestedQuantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getResultDescription() { return resultDescription; }
    public void setResultDescription(String resultDescription) { this.resultDescription = resultDescription; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
