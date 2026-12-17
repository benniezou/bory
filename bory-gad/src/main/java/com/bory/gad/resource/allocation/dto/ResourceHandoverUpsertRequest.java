package com.bory.gad.resource.allocation.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 办公资源交接单新增/修改请求（gad_resource_handover）。 */
public class ResourceHandoverUpsertRequest {

    private Long companyId;

    /** PERSON_CHANGE/DEPT_CHANGE/RESPONSIBILITY_CHANGE/RETURN */
    private String handoverType;

    private LocalDateTime handoverDate;

    private Long fromEmployeeId;

    private Long toEmployeeId;

    private Long fromDeptId;

    private Long toDeptId;

    private String reason;

    private String remark;

    /** 交接明细（可选；修改时非空则整单替换） */
    private List<ResourceHandoverLineRequest> lines;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getHandoverType() { return handoverType; }
    public void setHandoverType(String handoverType) { this.handoverType = handoverType; }
    public LocalDateTime getHandoverDate() { return handoverDate; }
    public void setHandoverDate(LocalDateTime handoverDate) { this.handoverDate = handoverDate; }
    public Long getFromEmployeeId() { return fromEmployeeId; }
    public void setFromEmployeeId(Long fromEmployeeId) { this.fromEmployeeId = fromEmployeeId; }
    public Long getToEmployeeId() { return toEmployeeId; }
    public void setToEmployeeId(Long toEmployeeId) { this.toEmployeeId = toEmployeeId; }
    public Long getFromDeptId() { return fromDeptId; }
    public void setFromDeptId(Long fromDeptId) { this.fromDeptId = fromDeptId; }
    public Long getToDeptId() { return toDeptId; }
    public void setToDeptId(Long toDeptId) { this.toDeptId = toDeptId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<ResourceHandoverLineRequest> getLines() { return lines; }
    public void setLines(List<ResourceHandoverLineRequest> lines) { this.lines = lines; }
}
