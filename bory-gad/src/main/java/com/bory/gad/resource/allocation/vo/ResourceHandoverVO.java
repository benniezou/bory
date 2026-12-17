package com.bory.gad.resource.allocation.vo;

import java.util.List;

/** 办公资源交接单视图。 */
public class ResourceHandoverVO {

    private String id;

    private String companyId;

    private String handoverNo;

    private String handoverType;

    private String handoverDate;

    private String fromEmployeeId;

    private String toEmployeeId;

    private String fromDeptId;

    private String toDeptId;

    private String reason;

    private String status;

    private String submittedBy;

    private String submittedAt;

    private String confirmedBy;

    private String confirmedAt;

    private String remark;

    private String createdAt;

    /** 交接明细（仅详情返回） */
    private List<ResourceHandoverLineVO> lines;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getHandoverNo() { return handoverNo; }
    public void setHandoverNo(String handoverNo) { this.handoverNo = handoverNo; }
    public String getHandoverType() { return handoverType; }
    public void setHandoverType(String handoverType) { this.handoverType = handoverType; }
    public String getHandoverDate() { return handoverDate; }
    public void setHandoverDate(String handoverDate) { this.handoverDate = handoverDate; }
    public String getFromEmployeeId() { return fromEmployeeId; }
    public void setFromEmployeeId(String fromEmployeeId) { this.fromEmployeeId = fromEmployeeId; }
    public String getToEmployeeId() { return toEmployeeId; }
    public void setToEmployeeId(String toEmployeeId) { this.toEmployeeId = toEmployeeId; }
    public String getFromDeptId() { return fromDeptId; }
    public void setFromDeptId(String fromDeptId) { this.fromDeptId = fromDeptId; }
    public String getToDeptId() { return toDeptId; }
    public void setToDeptId(String toDeptId) { this.toDeptId = toDeptId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(String submittedBy) { this.submittedBy = submittedBy; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<ResourceHandoverLineVO> getLines() { return lines; }
    public void setLines(List<ResourceHandoverLineVO> lines) { this.lines = lines; }
}
